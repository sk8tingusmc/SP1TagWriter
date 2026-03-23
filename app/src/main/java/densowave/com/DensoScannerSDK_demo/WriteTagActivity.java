package densowave.com.DensoScannerSDK_demo;

import android.os.Bundle;
import android.os.Handler;
import android.text.InputFilter;
import android.text.InputType;
import android.text.method.ScrollingMovementMethod;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.densowave.scannersdk.Const.CommConst;
import com.densowave.scannersdk.Common.CommKeyStatusChangedEvent;
import com.densowave.scannersdk.Common.CommScanner;
import com.densowave.scannersdk.Dto.RFIDScannerSettings;
import com.densowave.scannersdk.Listener.RFIDDataDelegate;
import com.densowave.scannersdk.Listener.ScannerKeyStatusListener;
import com.densowave.scannersdk.RFID.RFIDDataReceivedEvent;
import com.densowave.scannersdk.RFID.RFIDException;
import com.densowave.scannersdk.RFID.RFIDScanner;

import java.util.ArrayList;

public class WriteTagActivity extends BaseActivity implements RFIDDataDelegate, ScannerKeyStatusListener {

    private static final String TAG = "WriteTagActivity";

    private TextView textTargetEpc;
    private TextView textStatus;
    private TextView textDebugLog;
    private LinearLayout layoutEpcChunks;

    private Handler handler = new Handler();
    private boolean scannerConnectedOnCreate = false;
    private byte[] targetUII = null;
    private ArrayList<EditText> chunkInputs = new ArrayList<>();
    private StringBuilder debugLog = new StringBuilder();

    private volatile boolean isWriteArmed = false;
    private volatile boolean isWriting = false;
    private byte[] pendingWriteData = null;

    private volatile boolean captureNextRead = false;
    private volatile boolean isVerifying = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_write_tag);

        textTargetEpc = findViewById(R.id.text_target_epc);
        textStatus = findViewById(R.id.text_status);
        textDebugLog = findViewById(R.id.text_debug_log);
        layoutEpcChunks = findViewById(R.id.layout_epc_chunks);

        if (textDebugLog != null) {
            textDebugLog.setMovementMethod(new ScrollingMovementMethod());
        }

        scannerConnectedOnCreate = super.isCommScanner();

        if (scannerConnectedOnCreate) {
            try {
                super.getCommScanner().getRFIDScanner().setDataDelegate(this);
                logDebug("setDataDelegate OK");
            } catch (Exception e) {
                logDebug("setDataDelegate FAIL: " + e.getMessage());
            }

            // Register key status listener once — kept for entire lifecycle
            try {
                super.getCommScanner().addKeyStatusListener(this);
                logDebug("addKeyStatusListener OK");
            } catch (Exception e) {
                logDebug("addKeyStatusListener FAIL: " + e.getMessage());
            }

            // NO openInventory() here — read will open/close as needed,
            // write path must have NO inventory session active.
        } else {
            super.showMessage(getString(R.string.E_MSG_NO_CONNECTION));
            logDebug("No scanner connected");
        }

        updateStatus("Ready");
        super.startService();
    }

    @Override
    protected void onDestroy() {
        if (scannerConnectedOnCreate) {
            try { super.getCommScanner().removeKeyStatusListener(this); } catch (Exception e) { }
            try { super.getCommScanner().getRFIDScanner().close(); } catch (Exception e) { }
            try { super.getCommScanner().getRFIDScanner().setDataDelegate(null); } catch (Exception e) { }
            super.disconnectCommScanner();
        }
        super.onDestroy();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (scannerConnectedOnCreate) {
                try { super.getCommScanner().removeKeyStatusListener(this); } catch (Exception e) { }
                try { super.getCommScanner().getRFIDScanner().close(); } catch (Exception e) { }
                try { super.getCommScanner().getRFIDScanner().setDataDelegate(null); } catch (Exception e) { }
            }
            finish();
            return true;
        }
        return false;
    }

    public void onClick(View view) {
        if (view.getId() == R.id.button_read_target) {
            armRead();
        } else if (view.getId() == R.id.button_write_epc) {
            armWrite();
        } else if (view.getId() == R.id.button_verify) {
            armVerify();
        } else if (view.getId() == R.id.button_add_chunk) {
            addEmptyChunk();
        } else if (view.getId() == R.id.button_remove_chunk) {
            removeLastChunk();
        } else if (view.getId() == R.id.button_clear_chunks) {
            clearAllChunks();
        }
    }

    // ====== READ: uses openInventory/close (standard inventory flow) ======
    private void armRead() {
        if (!scannerConnectedOnCreate) { super.showMessage(getString(R.string.E_MSG_NO_CONNECTION)); return; }
        if (isWriting) { Toast.makeText(this, "Write in progress", Toast.LENGTH_SHORT).show(); return; }
        isWriteArmed = false;
        isVerifying = false;
        captureNextRead = true;
        try {
            super.getCommScanner().getRFIDScanner().openInventory();
            logDebug("READ armed — openInventory OK");
            updateStatus("Pull trigger to read...");
        } catch (Exception e) {
            captureNextRead = false;
            logDebug("openInventory FAIL: " + e.getMessage());
            updateStatus("Ready");
        }
    }

    // ====== WRITE: NO openInventory, NO close, NO pressSoftwareTrigger ======
    // Just arm — key listener detects trigger press → writeOneTag directly
    private void armWrite() {
        if (!scannerConnectedOnCreate) { super.showMessage(getString(R.string.E_MSG_NO_CONNECTION)); return; }
        if (targetUII == null) { Toast.makeText(this, "Read a target tag first", Toast.LENGTH_SHORT).show(); return; }
        if (isWriting) { Toast.makeText(this, "Write in progress", Toast.LENGTH_SHORT).show(); return; }
        if (chunkInputs.isEmpty()) { Toast.makeText(this, "Add at least one chunk to write", Toast.LENGTH_SHORT).show(); return; }

        StringBuilder newEpcStr = new StringBuilder();
        for (EditText et : chunkInputs) {
            String text = et.getText().toString().trim().toUpperCase();
            if (text.length() != 4 || !text.matches("[0-9A-F]{4}")) {
                Toast.makeText(this, "Each chunk must be exactly 4 hex chars (0-9, A-F)", Toast.LENGTH_SHORT).show();
                et.requestFocus();
                return;
            }
            newEpcStr.append(text);
        }

        pendingWriteData = hexStringToByteArray(newEpcStr.toString());
        captureNextRead = false;
        isVerifying = false;
        isWriteArmed = true;

        logDebug("WRITE armed — target=" + bytesToHex(targetUII) + " new=" + bytesToHex(pendingWriteData)
                + " (" + chunkInputs.size() + " words)");
        updateStatus("Double-pull trigger near tag to write...");
        Toast.makeText(this, "Double-pull trigger near the tag to write", Toast.LENGTH_LONG).show();
    }

    // ====== VERIFY: uses openInventory/close ======
    private void armVerify() {
        if (!scannerConnectedOnCreate) { super.showMessage(getString(R.string.E_MSG_NO_CONNECTION)); return; }
        if (isWriting) { Toast.makeText(this, "Write in progress", Toast.LENGTH_SHORT).show(); return; }
        isWriteArmed = false;
        captureNextRead = false;
        isVerifying = true;
        try {
            super.getCommScanner().getRFIDScanner().openInventory();
            logDebug("VERIFY armed — openInventory OK");
            updateStatus("Pull trigger to verify...");
        } catch (Exception e) {
            isVerifying = false;
            logDebug("openInventory FAIL: " + e.getMessage());
            updateStatus("Ready");
        }
    }

    // ====== ScannerKeyStatusListener — WRITE on trigger press ======
    // Mirrors NavigationTag 100%: on physical trigger PRESS, call writeOneTag.
    // NO openInventory, NO close, NO pressSoftwareTrigger anywhere near this.
    // The physical trigger energizes the RF field. Hold it the entire time.

    @Override
    public void onScannerKeyStatusChanged(CommScanner scanner, CommKeyStatusChangedEvent keyEvent) {
        String kn = "?", ks = "?";
        try { kn = String.valueOf(keyEvent.getKeyName()); } catch (Exception e) { }
        try { ks = String.valueOf(keyEvent.getKeyStatus()); } catch (Exception e) { }
        final String logMsg = "Key: " + kn + "=" + ks + " armed=" + isWriteArmed;
        Log.d(TAG, logMsg);
        handler.post(new Runnable() { @Override public void run() { logDebug(logMsg); } });

        if (!isWriteArmed || isWriting) return;
        if (keyEvent.getKeyName() != CommConst.ScannerKeyName.TRIGGER) return;
        if (keyEvent.getKeyStatus() != CommConst.ScannerKeyStatus.PRESS) return;

        // Trigger pressed while write armed — fire write
        isWriteArmed = false;
        isWriting = true;

        handler.post(new Runnable() { @Override public void run() {
            updateStatus("Writing... pull trigger again if needed");
            logDebug("Trigger PRESS — performing write");
        }});

        final RFIDScanner rfidScanner;
        try {
            rfidScanner = scanner.getRFIDScanner();
        } catch (Exception e) {
            isWriting = false;
            handler.post(new Runnable() { @Override public void run() {
                logDebug("getRFIDScanner FAIL: " + e.getMessage());
                updateStatus("Error");
            }});
            return;
        }

        final byte[] newEPC = pendingWriteData;
        final byte[] currentUII = targetUII;

        new Thread(new Runnable() {
            @Override
            public void run() {
                // CORRECT PARAMETER MAPPING (from UR-series docs + smali):
                // Command format: RFUWU,<bank>,<startPos>,<password>,<data>,<UII>
                //   p1 = bank
                //   p2 = start position (BYTE address: CRC=0, PC=2, EPC=4)
                //   p3 = data length in bytes (controls how many bytes of p5 to write)
                //   p4 = access password (4 bytes, ALL encoded in command)
                //   p5 = data buffer (first p3 bytes encoded in command)
                //   p6 = UII selector (ALL encoded; presence selects RFUWU vs RFUW)
                //
                // UR-series docs: RFUWU,bank,startPos,password,data,UII
                // Command: RFUWU,01,0004,00000000,<newEPC_hex>,<currentUII_hex>

                final byte[] accessPwd = new byte[]{0x00, 0x00, 0x00, 0x00};
                final short dataLen = (short) newEPC.length;
                final short startPos = (short) 4;  // byte address: CRC=0, PC=2, EPC=4

                final String callDesc = "writeOneTag(UII, startPos=" + startPos
                        + ", dataLen=" + dataLen
                        + ", pwd=00000000"
                        + ", data[" + newEPC.length + "]=" + bytesToHex(newEPC)
                        + ", uii[" + currentUII.length + "]=" + bytesToHex(currentUII)
                        + ", timeout=8000)";
                Log.d(TAG, "CALL: " + callDesc);
                handler.post(new Runnable() { @Override public void run() { logDebug("CALL: " + callDesc); }});

                String errorDetail = null;
                try {
                    rfidScanner.writeOneTag(
                            RFIDScannerSettings.RFIDBank.UII,   // p1: bank 1
                            startPos,                            // p2: 0004 (byte offset to EPC)
                            dataLen,                             // p3: data length in bytes (12)
                            accessPwd,                           // p4: access password (00000000)
                            newEPC,                              // p5: EPC bytes to write
                            currentUII,                          // p6: target tag UII
                            8000L                                // p7: timeout
                    );
                } catch (RFIDException e) {
                    Log.e(TAG, "writeOneTag RFIDException", e);
                    String ec = "null";
                    try { if (e.getErrorCode() != null) ec = e.getErrorCode().toString(); } catch (Exception x) { }
                    // SCANNER_WRITE_LOCK_KILL_TIMEOUT means the write command was sent
                    // but confirmation timed out — the write likely succeeded
                    if (ec.contains("WRITE_LOCK_KILL_TIMEOUT") || ec.contains("TIMEOUT")) {
                        errorDetail = "TIMEOUT_BUT_LIKELY_WRITTEN";
                    } else {
                        errorDetail = "RFIDException[code=" + ec + "] " + e.getMessage();
                        if (e.getCause() != null) {
                            errorDetail += " cause=" + e.getCause().getClass().getSimpleName() + ":" + e.getCause().getMessage();
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "writeOneTag Exception", e);
                    String msg = e.getMessage() != null ? e.getMessage() : "";
                    if (msg.toLowerCase().contains("timeout")) {
                        errorDetail = "TIMEOUT_BUT_LIKELY_WRITTEN";
                    } else {
                        errorDetail = e.getClass().getName() + ": " + msg;
                    }
                }

                final String fErr = errorDetail;
                final byte[] writtenEPC = newEPC;
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (fErr == null) {
                            // Clean success
                            targetUII = writtenEPC;
                            textTargetEpc.setText(bytesToHex(writtenEPC));
                            buildEpcInputs(writtenEPC);
                            updateStatus("WRITE SUCCESS!");
                            logDebug("WRITE SUCCESS!");
                            Toast.makeText(WriteTagActivity.this, "EPC WRITE SUCCESS!", Toast.LENGTH_LONG).show();
                        } else if ("TIMEOUT_BUT_LIKELY_WRITTEN".equals(fErr)) {
                            // Timeout but write likely went through — update UI, prompt verify
                            targetUII = writtenEPC;
                            textTargetEpc.setText(bytesToHex(writtenEPC));
                            buildEpcInputs(writtenEPC);
                            updateStatus("Write sent (timeout on confirm) — use Verify!");
                            logDebug("WRITE TIMEOUT — likely written, verify to confirm");
                            Toast.makeText(WriteTagActivity.this, "Write sent! Use Verify to confirm.", Toast.LENGTH_LONG).show();
                        } else {
                            updateStatus("FAIL: " + fErr);
                            logDebug("WRITE FAIL: " + fErr);
                            Toast.makeText(WriteTagActivity.this, fErr, Toast.LENGTH_LONG).show();
                        }
                        pendingWriteData = null;
                        isWriting = false;
                    }
                });
            }
        }).start();
    }

    // ====== RFIDDataDelegate — inventory reads for read/verify only ======

    @Override
    public void onRFIDDataReceived(CommScanner scanner, final RFIDDataReceivedEvent event) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                if (event.getRFIDData() == null || event.getRFIDData().size() == 0) return;

                byte[] uii = event.getRFIDData().get(0).getUII();
                String epcStr = bytesToHex(uii);

                if (captureNextRead) {
                    captureNextRead = false;
                    // Close inventory after read — clean state for write path
                    try { scanner.getRFIDScanner().close(); } catch (Exception e) { }
                    targetUII = uii;
                    textTargetEpc.setText(epcStr);
                    buildEpcInputs(uii);
                    updateStatus("Tag read: " + epcStr);
                    logDebug("READ: " + epcStr + " (" + uii.length + " bytes)");
                    Toast.makeText(WriteTagActivity.this, "Read: " + epcStr, Toast.LENGTH_SHORT).show();
                } else if (isVerifying) {
                    isVerifying = false;
                    try { scanner.getRFIDScanner().close(); } catch (Exception e) { }
                    String expected = (targetUII != null) ? bytesToHex(targetUII) : "null";
                    boolean match = epcStr.equalsIgnoreCase(expected);
                    updateStatus(match ? "Verified OK!" : "MISMATCH! " + epcStr);
                    logDebug(match ? "VERIFY OK: " + epcStr : "MISMATCH: expected=" + expected + " got=" + epcStr);
                    Toast.makeText(WriteTagActivity.this, match ? "Match!" : "MISMATCH!", Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    // ====== Helpers ======

    private void updateStatus(String s) { if (textStatus != null) textStatus.setText(s); }

    private void logDebug(String msg) {
        Log.d(TAG, msg);
        debugLog.append(msg).append("\n");
        if (textDebugLog != null) {
            textDebugLog.setText(debugLog.toString());
            int sa = textDebugLog.getLayout() != null
                    ? textDebugLog.getLayout().getLineTop(textDebugLog.getLineCount()) - textDebugLog.getHeight() : 0;
            if (sa > 0) textDebugLog.scrollTo(0, sa);
        }
    }

    private void buildEpcInputs(byte[] uii) {
        layoutEpcChunks.removeAllViews();
        chunkInputs.clear();
        String epcStr = bytesToHex(uii);
        for (int i = 0; i < epcStr.length(); i += 4) {
            int end = Math.min(i + 4, epcStr.length());
            addChunkView(epcStr.substring(i, end));
        }
        updateChunkCount();
    }

    private void addChunkView(String initialText) {
        EditText et = new EditText(this);
        et.setText(initialText);
        et.setHint("0000");
        et.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4), new HexInputFilter()});
        et.setInputType(InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        et.setTextSize(16);
        layoutEpcChunks.addView(et);
        chunkInputs.add(et);
    }

    private void addEmptyChunk() {
        addChunkView("0000");
        updateChunkCount();
        chunkInputs.get(chunkInputs.size() - 1).requestFocus();
        chunkInputs.get(chunkInputs.size() - 1).selectAll();
    }

    private void removeLastChunk() {
        if (chunkInputs.isEmpty()) return;
        EditText last = chunkInputs.remove(chunkInputs.size() - 1);
        layoutEpcChunks.removeView(last);
        updateChunkCount();
    }

    private void clearAllChunks() {
        layoutEpcChunks.removeAllViews();
        chunkInputs.clear();
        addEmptyChunk();
    }

    private void updateChunkCount() {
        TextView tv = findViewById(R.id.text_chunk_count);
        if (tv != null) {
            int words = chunkInputs.size();
            tv.setText(words + " word" + (words != 1 ? "s" : "") + " (" + (words * 2) + " bytes)");
        }
    }

    // Input filter that only allows hex characters
    private static class HexInputFilter implements InputFilter {
        @Override
        public CharSequence filter(CharSequence source, int start, int end,
                                   android.text.Spanned dest, int dstart, int dend) {
            StringBuilder filtered = new StringBuilder();
            for (int i = start; i < end; i++) {
                char c = Character.toUpperCase(source.charAt(i));
                if ((c >= '0' && c <= '9') || (c >= 'A' && c <= 'F')) {
                    filtered.append(c);
                }
            }
            if (source instanceof android.text.Spanned) {
                return filtered;
            }
            return filtered.toString();
        }
    }

    private String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02X", b));
        return sb.toString();
    }

    private byte[] hexStringToByteArray(String s) {
        int len = s.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2)
            data[i / 2] = (byte) ((Character.digit(s.charAt(i), 16) << 4) + Character.digit(s.charAt(i + 1), 16));
        return data;
    }
}
