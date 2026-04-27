package densowave.com.DensoScannerSDK_demo;

import android.os.Bundle;
import android.os.Handler;
import android.text.InputFilter;
import android.text.InputType;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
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

/**
 * Write Tag flow:
 *   1. READING: inventory open — pull trigger to scan a tag
 *   2. EDITING: inventory closed — edit the ID, then pull trigger to write
 *      - If field was NOT edited, trigger re-opens inventory (re-read)
 *      - If field WAS edited, trigger fires writeOneTag directly (RF from held trigger)
 *   3. WRITING: write in progress
 *      - On complete: re-opens inventory so next trigger pull verifies
 */
public class WriteTagActivity extends BaseActivity implements RFIDDataDelegate, ScannerKeyStatusListener {

    private static final String TAG = "WriteTagActivity";

    private enum State {
        READING,   // Inventory open, reads go to display
        EDITING,   // Inventory closed, user can edit. Trigger → write or re-read
        WRITING    // Write in progress
    }

    private TextView textCurrentEpc;
    private EditText editNewEpc;
    private TextView textStatus;

    private Handler handler = new Handler();
    private boolean scannerConnectedOnCreate = false;
    private boolean disposeFlg = true;

    private volatile State currentState = State.READING;
    private String originalEpc = null;
    private byte[] originalUII = null;
    private volatile boolean isWriting = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_write_tag);

        textCurrentEpc = findViewById(R.id.text_current_epc);
        editNewEpc = findViewById(R.id.edit_new_epc);
        textStatus = findViewById(R.id.text_status);

        editNewEpc.setFilters(new InputFilter[]{new HexInputFilter()});
        editNewEpc.setInputType(InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);

        scannerConnectedOnCreate = super.isCommScanner();

        if (scannerConnectedOnCreate) {
            try {
                super.getCommScanner().getRFIDScanner().setDataDelegate(this);
            } catch (Exception e) {
                Log.e(TAG, "setDataDelegate FAIL", e);
            }

            try {
                super.getCommScanner().addKeyStatusListener(this);
            } catch (Exception e) {
                Log.e(TAG, "addKeyStatusListener FAIL", e);
            }

            // Open inventory so first trigger pull reads a tag (same as Inventory screen)
            try {
                super.getCommScanner().getRFIDScanner().openInventory();
            } catch (Exception e) {
                Log.e(TAG, "openInventory FAIL", e);
            }
        } else {
            super.showMessage(getString(R.string.E_MSG_NO_CONNECTION));
        }

        currentState = State.READING;
        updateStatus("Pull trigger to scan a tag", R.color.status_ready);
        super.startService();
    }

    @Override
    protected void onDestroy() {
        if (scannerConnectedOnCreate && disposeFlg) {
            super.disconnectCommScanner();
        }
        super.onDestroy();
    }

    @Override
    protected void onRestart() {
        disposeFlg = true;
        super.onRestart();
    }

    @Override
    public void onUserLeaveHint() {
        // Home button: stop reading, clean up, but don't disconnect
        if (scannerConnectedOnCreate) {
            try { super.getCommScanner().getRFIDScanner().close(); } catch (Exception e) { }
            disposeFlg = false;
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            navigateBack();
            return true;
        }
        return false;
    }

    public void onClick(View view) {
        if (view.getId() == R.id.button_back) {
            navigateBack();
        }
    }

    private void navigateBack() {
        if (scannerConnectedOnCreate) {
            // Close RFID session (NOT the scanner connection)
            try { super.getCommScanner().getRFIDScanner().close(); } catch (Exception e) { }
            super.getCommScanner().getRFIDScanner().setDataDelegate(null);
            try { super.getCommScanner().removeKeyStatusListener(this); } catch (Exception e) { }
        }
        disposeFlg = false;
        finish();
    }

    // ========================================================================
    // ScannerKeyStatusListener — trigger in EDITING state
    //
    // Inventory is CLOSED in EDITING state, so trigger press comes here
    // (not to onRFIDDataReceived). If the user edited the field, we write
    // immediately while the trigger is held (RF field active). If not edited,
    // we re-open inventory so the trigger reads another tag.
    // ========================================================================

    @Override
    public void onScannerKeyStatusChanged(CommScanner scanner, CommKeyStatusChangedEvent keyEvent) {
        if (keyEvent.getKeyName() != CommConst.ScannerKeyName.TRIGGER) return;
        if (keyEvent.getKeyStatus() != CommConst.ScannerKeyStatus.PRESS) return;
        if (currentState != State.EDITING || isWriting) return;

        // Post to UI thread to safely read EditText value
        handler.post(new Runnable() {
            @Override
            public void run() {
                if (currentState != State.EDITING || isWriting) return;

                String newText = editNewEpc.getText().toString().trim().toUpperCase();
                boolean edited = !newText.equals(originalEpc);

                if (edited) {
                    // Validate before writing
                    String error = validateHexInput(newText);
                    if (error != null) {
                        updateStatus(error, R.color.status_error);
                        Toast.makeText(WriteTagActivity.this, error, Toast.LENGTH_LONG).show();
                        return;
                    }
                    // Write — trigger is still held, RF field is active
                    performWrite(newText);
                } else {
                    // Not edited — re-open inventory so this trigger pull reads a tag
                    try {
                        getCommScanner().getRFIDScanner().openInventory();
                        currentState = State.READING;
                        updateStatus("Pull trigger to scan a tag", R.color.status_ready);
                    } catch (Exception e) {
                        Log.e(TAG, "openInventory FAIL", e);
                        updateStatus("Scanner error. Go back and retry.", R.color.status_error);
                    }
                }
            }
        });
    }

    // ========================================================================
    // RFIDDataDelegate — tag reads (inventory must be open)
    //
    // Mirrors the reliable read path from InventoryActivity. Inventory is
    // open in READING state; trigger pull reads tag; we display it and
    // close inventory to transition to EDITING.
    // ========================================================================

    @Override
    public void onRFIDDataReceived(CommScanner scanner, final RFIDDataReceivedEvent event) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                if (event.getRFIDData() == null || event.getRFIDData().size() == 0) return;
                if (currentState != State.READING) return;

                byte[] uii = event.getRFIDData().get(0).getUII();
                String scannedEpc = bytesToHex(uii);

                // Close inventory — clean state for potential write on next trigger
                try { getCommScanner().getRFIDScanner().close(); } catch (Exception e) { }

                originalEpc = scannedEpc;
                originalUII = uii;
                textCurrentEpc.setText(scannedEpc);
                editNewEpc.setText(scannedEpc);
                editNewEpc.setEnabled(true);
                editNewEpc.setSelection(scannedEpc.length());
                currentState = State.EDITING;
                updateStatus("Tag: " + scannedEpc + "\nEdit the ID below, then pull trigger to write.",
                        R.color.status_scanned);
            }
        });
    }

    // ========================================================================
    // Write
    // ========================================================================

    private void performWrite(final String newEpcStr) {
        currentState = State.WRITING;
        isWriting = true;
        updateStatus("Writing... hold trigger near tag", R.color.status_writing);

        final byte[] newEPC = hexStringToByteArray(newEpcStr);
        final byte[] currentUII = originalUII;

        // If EPC length changed, we must also update the PC word so the tag
        // reports the correct EPC length on future reads.
        final boolean lengthChanged = (newEPC.length != currentUII.length);
        final byte[] writeData;
        final short startPos;

        if (lengthChanged) {
            // Write PC word (2 bytes) + new EPC, starting at byte offset 2 (after CRC)
            int newEpcWords = newEPC.length / 2;
            int pcValue = (newEpcWords & 0x1F) << 11;
            writeData = new byte[2 + newEPC.length];
            writeData[0] = (byte) ((pcValue >> 8) & 0xFF);
            writeData[1] = (byte) (pcValue & 0xFF);
            System.arraycopy(newEPC, 0, writeData, 2, newEPC.length);
            startPos = 2;
        } else {
            // Same length — just write EPC at byte offset 4 (after CRC + PC)
            writeData = newEPC;
            startPos = 4;
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                final byte[] accessPwd = new byte[]{0x00, 0x00, 0x00, 0x00};
                final short dataLen = (short) writeData.length;
                boolean success = false;
                String errorMsg = null;

                try {
                    RFIDScanner rfidScanner = getCommScanner().getRFIDScanner();
                    rfidScanner.writeOneTag(
                            RFIDScannerSettings.RFIDBank.UII,
                            startPos,
                            dataLen,
                            accessPwd,
                            writeData,
                            currentUII,
                            8000L
                    );
                    success = true;
                } catch (RFIDException e) {
                    Log.e(TAG, "writeOneTag RFIDException", e);
                    String ec = "unknown";
                    try {
                        if (e.getErrorCode() != null) ec = e.getErrorCode().toString();
                    } catch (Exception x) { }
                    errorMsg = "Write failed (" + ec + ")";
                } catch (Exception e) {
                    Log.e(TAG, "writeOneTag Exception", e);
                    errorMsg = "Write failed: " +
                            (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
                }

                final boolean fSuccess = success;
                final String fError = errorMsg;

                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        isWriting = false;

                        if (fSuccess) {
                            originalEpc = newEpcStr;
                            originalUII = newEPC;
                            textCurrentEpc.setText(newEpcStr);
                            editNewEpc.setText(newEpcStr);
                            editNewEpc.setSelection(newEpcStr.length());
                            updateStatus("Tag written successfully!\nPull trigger to verify.",
                                    R.color.status_success);
                            Toast.makeText(WriteTagActivity.this,
                                    "Tag written successfully!", Toast.LENGTH_LONG).show();
                        } else {
                            updateStatus(fError + "\nPull trigger to retry or re-read.",
                                    R.color.status_error);
                            Toast.makeText(WriteTagActivity.this, fError, Toast.LENGTH_LONG).show();
                        }

                        // Re-open inventory for verify read (or retry)
                        try {
                            getCommScanner().getRFIDScanner().openInventory();
                            currentState = State.READING;
                        } catch (Exception e) {
                            Log.e(TAG, "Reopen inventory failed", e);
                            currentState = State.EDITING;
                        }
                    }
                });
            }
        }).start();
    }

    // ========================================================================
    // Validation
    // ========================================================================

    private String validateHexInput(String input) {
        if (input.isEmpty()) {
            return "Tag ID cannot be empty";
        }
        if (!input.matches("[0-9A-F]+")) {
            return "Only hex characters allowed (0-9, A-F)";
        }
        if (input.length() % 4 != 0) {
            return "Tag ID must be in groups of 4 characters\n(e.g. C101 or C101A2B3)";
        }
        return null;
    }

    // ========================================================================
    // UI helpers
    // ========================================================================

    private void updateStatus(String message, int colorResId) {
        if (textStatus != null) {
            textStatus.setText(message);
            textStatus.setBackgroundColor(getColor(colorResId));
        }
    }

    // ========================================================================
    // Hex helpers
    // ========================================================================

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
            data[i / 2] = (byte) ((Character.digit(s.charAt(i), 16) << 4)
                    + Character.digit(s.charAt(i + 1), 16));
        return data;
    }
}
