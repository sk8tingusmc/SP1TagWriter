package densowave.com.DensoScannerSDK_demo;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import android.os.Build;
import android.content.pm.PackageManager;
import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.densowave.scannersdk.Common.CommException;
import com.densowave.scannersdk.Common.CommManager;
import com.densowave.scannersdk.Common.CommScanner;
import com.densowave.scannersdk.Listener.ScannerAcceptStatusListener;

/**
 * Main Activity that opens when starting
 * It corresponds to the Home screen
 */
public class MainActivity extends BaseActivity implements ScannerAcceptStatusListener {
    
    private static final String TAG = "DEMO_SP1";
    // The key value to exchange data with Service
    public static final String serviceKey = "serviceParam";
    private static final int REQUEST_CODE_BLUETOOTH_PERMISSIONS = 1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    
        Log.d(TAG, "onCreate ");
        // Set the TOP-Activity
        setTopActivity(true);

        setContentView(R.layout.activity_main);

        // Set the application program version
        TextView appVersionTextView = (TextView) findViewById(R.id.app_version);
        appVersionTextView.setText(getString(R.string.app_version_format, BuildConfig.VERSION_NAME));

        // Request permissions
        checkAndRequestBluetoothPermissions();

        // Service is started in the back ground.
        super.startService();

        // Setup takes time, so set up AudioTrack at the timing of application startup
        // Memory is not subject to much pressure, always keep AudioTrack during application execution
        BeepAudioTracks.setupAudioTracks(getResources());
    }

    @Override
    protected void onResume(){
        super.onResume();
        Log.d(TAG, "onResume ");
        // Connect it not connected when displaying the screen
        TextView connectionStatusTextView = (TextView) findViewById(R.id.connection_status);
        if (!super.isCommScanner()) {
            CommManager.addAcceptStatusListener(this);
            CommManager.startAccept();
            // Draw connection status if not connected
            connectionStatusTextView.setText(getString(R.string.waiting_for_connection));
        } else {
            if (commScanner != null) {
                connectionStatusTextView.setText(commScanner.getBTLocalName());
            } else {
                connectionStatusTextView.setText("");
            }
        }
    }
    
    @Override
    protected void onPause() {
        Log.d(TAG, "onPause ");

        // Abort the connection request
        CommManager.endAccept();
        CommManager.removeAcceptStatusListener(this);
        super.onPause();
    }

    @Override
    protected void onDestroy() {

        // Release without forgetting AudioTrack
        BeepAudioTracks.releaseAudioTracks();

        if (super.isCommScanner()) {
            super.disconnectCommScanner();
        }
        // Abort the connection request
        CommManager.endAccept();

        super.onDestroy();
    }
   
    /**
     * When Home button is pressed
     */
    @Override
    public void onUserLeaveHint() {
    }

    /**
     * Key event
     * @param keyCode
     * @param event
     * @return
     */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch(keyCode){
            // When the Return button is pressed
            case KeyEvent.KEYCODE_BACK:
                CommManager.endAccept();
                CommManager.removeAcceptStatusListener(MainActivity.this);
                finish();
                return true;
        }
        return false;
    }
    
    /**
     * Processing when clicking
     * All the touch events in Activity are controlled by this
     * @param view Clicked View
     */
    public void onClick(View view) {
        Intent intent;
        if (view.getId() == R.id.button_write_tag) {
            intent = new Intent(getApplication(), WriteTagActivity.class);
        }
        else if(view.getId() == R.id.button_inventory) {
            intent = new Intent(getApplication(), InventoryActivity.class);
        }
        else if(view.getId() == R.id.button_settings) {
            intent = new Intent(getApplication(), SettingsActivity.class);
        }
        else {
            return;
        }
        CommManager.endAccept();
        CommManager.removeAcceptStatusListener(MainActivity.this);
        startActivity(intent);
    }

    /**
     * SP1 connection event
     * @param mCommScanner comm scanner
     */
    @Override
    public void OnScannerAppeared(CommScanner mCommScanner) {
        boolean successFlag = false;
        try {
            mCommScanner.claim();
            // Abort the connection request
            CommManager.endAccept();
            CommManager.removeAcceptStatusListener(MainActivity.this);
            successFlag = true;
        } catch (CommException e) {
            e.printStackTrace();
        }

        try {
            super.setConnectedCommScanner(mCommScanner);
            commScanner = getCommScanner();
            //commScanner = getCommScanner();
            // Displey BTLocalName of the connected scanner in the screen
            // Run on UI Thread using runOnUIThread
            final boolean finalSuccessFlag = successFlag;
            final String btLocalName = commScanner.getBTLocalName();
            this.runOnUiThread(new Runnable() {
                @Override
                public void run () {
                    TextView connectionStatusTextView = (TextView) findViewById(R.id.connection_status);
                    if (finalSuccessFlag) {
                        connectionStatusTextView.setText(btLocalName);
                    } else {
                        connectionStatusTextView.setText(getString(R.string.connection_error));
                    }
                }
            });
            // (STR) ADD CODE SHOW TOAST VERSION SP1 20181129
            if (commScanner.getVersion().contains("Ver. ")) {
                final String verSP1 = commScanner.getVersion().replaceAll("Ver. ","");
                Thread thread = new Thread(new Runnable() {
                    @Override
                    public void run () {
                        final String text = String.format(getString(R.string.E_MSG_VERSION_SP1), verSP1);
                        if ("1.02".compareTo(verSP1) >= 0) {
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run () {
                                    MainActivity.super.showMessage(text);
                                }
                            });
                        }
                    }
                });
                thread.start();
            }
            // (END) ADD CODE SHOW TOAST VERSION SP1 20181129
        } catch (Exception e) {
            Log.d(TAG, "Exception " + e.getMessage());
        }
   }

    /**
     * Checks if the required Bluetooth permissions are granted, and if not, requests them.
     * @return true if the permissions are requested, false if the permissions are already granted.
     */
    private boolean checkAndRequestBluetoothPermissions() {
        String[] permissions;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Permissions for API level 31 and above
            permissions = new String[]{
                    android.Manifest.permission.BLUETOOTH_CONNECT,     // Required for connecting to Bluetooth devices
            };
        } else {
            // Permissions for API level 30 and below
            permissions = new String[]{
                    android.Manifest.permission.BLUETOOTH,              // Required for Bluetooth access
                    android.Manifest.permission.BLUETOOTH_ADMIN,        // Required for Bluetooth management
            };
        }

        // Check if the permission is not granted
        boolean allPermissionsGranted = true;
        for (String permission : permissions) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                allPermissionsGranted = false;
                break;
            }
        }

        if (allPermissionsGranted) {
            // All permissions are already granted
            return false;
        } else {
            // Request the necessary permissions
            ActivityCompat.requestPermissions(this, permissions, REQUEST_CODE_BLUETOOTH_PERMISSIONS);
            return true;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CODE_BLUETOOTH_PERMISSIONS) {
            boolean allPermissionsGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allPermissionsGranted = false;
                    break;
                }
            }
            if (!allPermissionsGranted) {
                // Some permissions are denied, show a toast message and exit the app
                String message = "Required permissions were not granted. Exiting the app.";
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                finishAffinity(); // Close all activities and exit the app
            }
        }
    }
}
