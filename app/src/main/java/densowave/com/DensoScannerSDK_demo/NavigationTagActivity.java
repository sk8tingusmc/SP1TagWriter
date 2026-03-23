package densowave.com.DensoScannerSDK_demo;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.text.Html;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.densowave.scannersdk.Barcode.BarcodeData;
import com.densowave.scannersdk.Barcode.BarcodeDataReceivedEvent;
import com.densowave.scannersdk.Barcode.BarcodeException;
import com.densowave.scannersdk.Barcode.BarcodeScanner;
import com.densowave.scannersdk.Common.CommException;
import com.densowave.scannersdk.Common.CommScanner;
import com.densowave.scannersdk.Dto.BarcodeScannerSettings;
import com.densowave.scannersdk.Dto.CommScannerBtSettings;
import com.densowave.scannersdk.Dto.CommScannerParams;
import com.densowave.scannersdk.Dto.RFIDScannerSettings;
import com.densowave.scannersdk.Listener.BarcodeDataDelegate;
import com.densowave.scannersdk.RFID.RFIDException;
import com.densowave.scannersdk.RFID.RFIDScanner;

import java.io.File;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.List;

public class NavigationTagActivity extends BaseActivity implements BarcodeDataDelegate {

    String uii = "";
    private String workserialNo = "";
    public ArrayList<String> serialArray = new ArrayList<>();
    private int light_mode = 0;

    // Whether it is connected to the scanner during generating time
    // Even when the connection is lost while on this screen, if it was connected to scanner during generating time, display the communication error
    private boolean scannerConnectedOnCreate = false;

    // Return value
    public static final int LIGHT_ON = 1;
    public static final int LIGHT_OFF = 0;
    // Information TAG database
    private static final int DB_TAG_BATTERY_SHORT = 1;
    private static final int DB_TAG_BATTERY_FULL = 0;
    private static final int DB_TAG_LIGHT_ON = 1;
    private static final int DB_TAG_LIGHT_OFF = 0;
    private static final int DB_TAG_LIGHT_ON_SECONDS = 10;
    private static final int DB_TAG_LIGHT_ON_EXPIRE = 0;
    private static final int DB_TAG_USED = 1;
    // Position of each item obtained from database
    private static final int DB_SERIALNO =0;
    private static final int DB_LIGHT_ON_TIMER =5;
    // Timer control
    private static final int TIMER_LIGHT_CONTROL_INTERVAL = 10;

    private Handler handlerKey = new Handler();
    private Handler handlerBarcode = new Handler();
    private Handler handlerBluetooth = new Handler();
    private Handler handlerSearch = new Handler();

    //*****************************************************
    // Variable definitions commonly used in screen display
    //*****************************************************
    private TextView textviewOperationMessage;
    private EditText edittextTagQRcodeOrID;
    private Button buttonLightOn;
    private Button buttonLightOff;
    private Button buttonRegisterTAG;
    private Button buttonDisplayAllTAG;
    private Button buttonHideLightOn;
    private Button buttonHideLightOff;
    private Button buttonHideRegisterTAG;
    private Button buttonHideDisplayAllTAG;
    private Button buttonModeButton;
    private Button buttonModeTrigger;
    private Button buttonNanavigateUp;
    private TextView textviewRegisteredTAG;
    private TextView textviewDummyFocus;
    private boolean bdummyfocus;

    //************************************
    // Record of operation status
    //************************************
    private boolean bBarcodeOpen;               // Barcode open status
    private boolean bRFIDOpen;                  // RFID open status
    private boolean bBarcodeSetDataDelegate;    // Barcode Delegate is being set
    private boolean bRFIDSetDataDelegate;       // RFID Delegate is being set
    private boolean pauseMainActivity;          // Life cycle state setting (record the state when onResume is executed)

    //***********************************************
    // Variable definition commonly used in Activity
    //***********************************************
    public static RFIDScannerSettings mRFIDScannerSettings;
    public static BarcodeScannerSettings mBarcodeScannerSettings;
    public static CommScannerBtSettings mCommScannerBtSettings;
    public static CommScannerParams mCommScannerParams;
    public static RFIDScanner mRFIDScanner;
    public static BarcodeScanner mBarcodeScanner;
    public static CommScanner mScanner;
    private SimpleDatabaseHelper helper = null;

    // Countdown relationship
    public final long endtime = 5000;
    // Interval msec
    public final long interval = 1000;

    private boolean disposeFlg = true;

    // Information save all settings
    private RFIDScannerSettings saveRFIDSetting;
    private BarcodeScannerSettings saveBarcodeSetting;
    private CommScannerBtSettings saveBtSetting;
    private CommScannerParams saveParamsSetting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_navigation_tag);

        // Setting Barcode, RFID status
        bBarcodeOpen = false;
        bRFIDOpen = false;
        bBarcodeSetDataDelegate = false;
        bRFIDSetDataDelegate = false;

        scannerConnectedOnCreate = super.isCommScanner();

        if (scannerConnectedOnCreate) {
            try {
                mScanner = super.getCommScanner();
                try {
                    commScanner.claim();
                } catch (CommException e) {
                    e.printStackTrace();
                    Log.d("LightTag","Error5");
                }

                //** Barcode and RF tag reading settings by SP1 (but not yet claimed)
                mBarcodeScanner = mScanner.getBarcodeScanner();
                mBarcodeScanner.setDataDelegate(this);
                bBarcodeSetDataDelegate = true;
                mRFIDScanner = commScanner.getRFIDScanner();
                bRFIDSetDataDelegate = true;
                getallsettings();
                // Allow barcode reading
                openbarcode();
                // Update prompt message
                handlerBarcode.post(new Runnable() {
                    @Override
                    public void run() {
                        textviewOperationMessage.setText(getString(R.string.Please_scan_QR_code_on_TAG_or_input_ID_manually));
                        setButtonVisibleAfterConnect();
                    }
                });
            } catch (Exception e) {
                // Failed to register data listener.
                super.showMessage(getString(R.string.E_MSG_COMMUNICATION));
            }
        } else {
            // When SP1 is not found, display the error message.
            super.showMessage(getString(R.string.E_MSG_NO_CONNECTION));
        }

        // Service is started in the back ground.
        super.startService();

        // Process database
        helper = new SimpleDatabaseHelper(this);
        try (SQLiteDatabase db = helper.getWritableDatabase()) {

        }

        // Display relations
        textviewOperationMessage = (TextView) findViewById(R.id.OperationMessage_txt);
        edittextTagQRcodeOrID = (EditText) findViewById(R.id.TagQRcodeOrID);
        textviewOperationMessage.setText(getString(R.string.E_MSG_NO_CONNECTION));
        buttonLightOn = (Button) findViewById(R.id.LightOn_button);
        buttonLightOff = (Button) findViewById(R.id.LightOff_button);
        buttonRegisterTAG = (Button) findViewById(R.id.RegisterTAG);
        buttonDisplayAllTAG = (Button) findViewById(R.id.DisplayAllTAG);
        buttonHideLightOn = (Button) findViewById(R.id.LightOnHide_button);
        buttonHideLightOff = (Button) findViewById(R.id.LightOffHide_button);
        buttonHideRegisterTAG = (Button) findViewById(R.id.RegisterTAG_Hide);
        buttonHideDisplayAllTAG = (Button) findViewById(R.id.DisplayAllTAG_Hide);
        buttonModeButton = (Button) findViewById(R.id.mode_button);
        buttonModeTrigger = (Button) findViewById(R.id.mode_trigger);
        textviewRegisteredTAG = (TextView) findViewById(R.id.RegisteredTAG);
        textviewDummyFocus = (TextView) findViewById(R.id.dummyfocus);
        buttonNanavigateUp = (Button) findViewById(R.id.button_navigate_up);

        buttonNanavigateUp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                navigateUp();
            }
        });

        edittextTagQRcodeOrID.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(v.getWindowToken(), 0);
                focusleave(v);
                return false;
            }
        });

        edittextTagQRcodeOrID.setOnFocusChangeListener(new android.view.View.OnFocusChangeListener(){
            @Override
            public void onFocusChange(android.view.View view, boolean hasFocus) {
                // Processing when ID is keyed
                // Processing when the focus is [entered] or [exited] in the edit view of [TAG No] or [ID] input
                if(hasFocus) {
                    if(mBarcodeScanner!=null) {
                        openbarcode();
                    }
                    // When the focus is on. [Display IME and wait for input]
                    InputMethodManager inputMethodMgr = (InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
                    inputMethodMgr.showSoftInput(view,0);
                    bdummyfocus = false;
                }else{
                    focusleave(view);
                }
            }
        });


        // After onCreate, [onResume] is executed
        pauseMainActivity = false;

        // Creating a folder for definition files
        getAppStorageDirPath(getApplicationContext());

        // Button mode selection
        light_mode = 0;
        buttonModeButton.setTextColor(getColor(R.color.colorblue));
        buttonModeTrigger.setTextColor(getColor(R.color.colorwhite));
    }

    private void navigateUp() {
        onPause();

        // Transition the screen after the listener is released for registration.

        if (scannerConnectedOnCreate) {
            super.getCommScanner().getRFIDScanner().setDataDelegate(null);
        }
        // Backup data
        try {
            commScanner.setBtSettings(saveBtSetting);
            commScanner.setParams(saveParamsSetting);
        } catch (CommException ex) {
            ex.printStackTrace();
            Log.d("navigateUp","Error when backup params and bt setting ");
        }
        try {
            commScanner.getRFIDScanner().setSettings(saveRFIDSetting);
        } catch (RFIDException ex) {
            ex.printStackTrace();
            Log.d("navigateUp","Error when backup rfid setting ");
        }
        try {
            if (bBarcodeOpen) {
                mBarcodeScanner.closeReader();
            }
           commScanner.getBarcodeScanner().setSettings(saveBarcodeSetting);
        } catch (BarcodeException ex) {
            ex.printStackTrace();
            Log.d("navigateUp","Error when backup barcode setting ");
        }

        disposeFlg = false;

        // Although there is such embedded navigation function "Up Button" in Android,
        // since it doesn't meet the requirement due to the restriction on UI, transition the the screen using button events.
        Intent intent = new Intent(getApplication(), MainActivity.class);
        startActivity(intent);

        // Stop the Activity because it becomes unnecessary since the parent Activity is returned to.
        finish();
    }

    public void focusleave(View view){
        // When focus is off. [Erase IME and confirm input]
        InputMethodManager inputMethodMgr = (InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
        inputMethodMgr.hideSoftInputFromWindow(view.getWindowToken(), InputMethodManager.HIDE_NOT_ALWAYS);

        if(bdummyfocus == true){
            bdummyfocus = false;
            return;
        }

        // Check ID and search for serial no TAG corresponding to ID
        int itype;
        if ((edittextTagQRcodeOrID.getText().length()> 0) && (edittextTagQRcodeOrID.getText().length() <=5)) {
            // For ID input, search database by ID and set [TAG serial number] corresponding to ID in [serialArray].
            if (setSerialNoFromID(edittextTagQRcodeOrID.getText().toString()) == 0) {
                // If there is no serial no corresponding to ID
                itype = 5;
            } else {
                // If serial no corresponding to the ID
                itype = 2;
            }
        } else {
            // ID is not exist
            itype = 3;
        }
        // Display ID check result
        handlerKey.post(new Runnable() {
                    int imessage_type;

                    Runnable setData(int _ibarcodetype) {
                        imessage_type = _ibarcodetype;
                        return this;
                    }

                    @Override
                    public void run() {
                        switch (imessage_type) {
                            // 2:ID
                            case 2:
                                textviewOperationMessage.setText(getString(R.string.Searching_for_TAG));
                                break;

                            // 3:Invalid (不正)
                            case 3:
                                textviewOperationMessage.setText(getString(R.string.The_number_of_digit_is_over));
                                textviewRegisteredTAG.setText("");
                                break;

                            // 5:Not registered(ID)
                            case 5:
                                textviewOperationMessage.setText(getString(R.string.This_ID_is_not_registered));
                                textviewRegisteredTAG.setText("");
                                break;
                        }
                    }
                }.setData(itype)
        );

        // If the ID is correct, search for the serialno TAG corresponding to the ID.
        if (itype == 2) {
            setButtonVisibleAfterTagNumberEntry();
            closebarcode();
            searchRFID(serialArray);
        }
    }

    // Event when you touch the screen
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        bdummyfocus = true;
        textviewDummyFocus.requestFocus();
        return super.onTouchEvent(event);
    }

    // Started by [create (pauseMainActivity == false)] or [move from other activity (pauseMainActivity == true)]
    @Override
    protected void onResume() {
        super.onResume();

        if(pauseMainActivity==true) {
            if(mBarcodeScanner!=null) {
                // Initial setting of SP1 (open barcode)
                openbarcode();
                mBarcodeScanner.setDataDelegate(this);

                // Display-related initialization
                textviewOperationMessage.setText(getString(R.string.Please_scan_QR_code_on_TAG_or_input_ID_manually));
                edittextTagQRcodeOrID.setText("");
                textviewRegisteredTAG.setText("");
                setButtonVisibleAfterConnect();
                textviewDummyFocus.requestFocus();
            }
        }
    }
    @Override
    protected void onPause() {
        super.onPause();

        closebarcode();
        closerfid();
        if (bBarcodeSetDataDelegate == true) {
            mBarcodeScanner.setDataDelegate(null);
            bBarcodeSetDataDelegate = false;
        }
        if (bRFIDSetDataDelegate == true) {
            mRFIDScanner.setDataDelegate(null);
            bRFIDSetDataDelegate = false;
        }
        //handlerTimer.removeCallbacks(updateTimer);
        pauseMainActivity = true;
    }

    @Override
    protected void onRestart() {
        disposeFlg = true;
        super.onRestart();
    }

    @Override
    protected void onDestroy() {
        if (scannerConnectedOnCreate && disposeFlg) {
            super.disconnectCommScanner();
        }
        super.onDestroy();
    }

    @Override
    public void onUserLeaveHint() {
        // Stop reading in the background
        if (scannerConnectedOnCreate) {
            disposeFlg = false;
        }
    }

    public void onclick_ButtonMode(View view) throws RFIDException {
        // Button mode selection
        if(light_mode!=0) {
            mRFIDScanner.navigationTag.stopLightOnByTrigger();
            light_mode = 0;
            buttonModeButton.setTextColor(getColor(R.color.colorblue));
            buttonModeTrigger.setTextColor(getColor(R.color.colorwhite));
            buttonHideLightOn.setVisibility(View.INVISIBLE);
            buttonHideLightOff.setVisibility(View.INVISIBLE);
        }
    }
    public void onclick_TriggerMode(View view){
        // Trigger mode selection
        if(light_mode!=1) {
            light_mode = 1;
            buttonModeButton.setTextColor(getColor(R.color.colorwhite));
            buttonModeTrigger.setTextColor(getColor(R.color.colorblue));
            buttonHideLightOn.setVisibility(View.VISIBLE);
            buttonHideLightOff.setVisibility(View.VISIBLE);
            LightOnTriggerButton_onclick(view);
        }
    }
    public void onclick_RegisterTAG(View view){
        Intent i = new Intent(this,densowave.com.DensoScannerSDK_demo.TagRegister.class);
        startActivity(i);
    }

    public void onclick_DisplayTAG(View view) {
        Intent i = new Intent(this,densowave.com.DensoScannerSDK_demo.TagDisplay.class);
        startActivity(i);
    }

    public void LightOnButton_onclick(View view) {
        // Temporarily suspend the process of closing the barcode and turning off the TAG LIGHT
        closebarcode();
        // Light the specified TAG Light and update the database
        for(int i = 0; i < serialArray.size(); i++){
            // Lighting process
            writeTagWithLightOnOff(serialArray.get(i),LIGHT_ON);
        }
        // Message update
        textviewOperationMessage.setText(getString(R.string.Please_scan_QR_code_on_TAG_or_input_ID_manually));
    }

    public void LightOnTriggerButton_onclick(View view) {
        // Temporarily suspend the process of closing the barcode and turning off the TAG LIGHT
        closebarcode();
        // Turn on Light TAG and update the database
        if(workserialNo.length()>0){
            writeTagWithLightOnOff(workserialNo,LIGHT_ON);
        }
        // Message update
        textviewOperationMessage.setText(getString(R.string.Please_scan_QR_code_on_TAG_or_input_ID_manually));
    }

    public void LightOffButton_onclick(View view) {
        // Temporarily suspend the process of closing the barcode and turning off the TAG LIGHT
        closebarcode();
        // Turn off Light TAG and update the database
        for(int i = 0; i < serialArray.size(); i++){
            // Turn on/off process
            writeTagWithLightOnOff(serialArray.get(i),LIGHT_OFF);
        }
        // Message update
        textviewOperationMessage.setText(getString(R.string.Please_scan_QR_code_on_TAG_or_input_ID_manually));
    }

    // Processing when a QR code is received from SP1
    @Override
    public void onBarcodeDataReceived(CommScanner commScanner, BarcodeDataReceivedEvent barcodeEvent) {
        // Initial value setting
        int ibarcodetype = 0;       // Set "1: serial no, 2: ID, 3: invalid, 4: unregistered (serial no), 5: unregistered (ID)"
        String barcodetext = null;
        String serialno = "";
        String sID="00000";

        List<BarcodeData> barcodeDataList = barcodeEvent.getBarcodeData();

        // Get the information of the received QR code
        BarcodeData barcodeData = barcodeDataList.get(0);
        try {
            barcodetext = new String(barcodeData.getData(), "Shift-JIS");
        } catch (UnsupportedEncodingException e) {
            e.printStackTrace();
            Log.d("LightTag","Error7");
        }

        // Set [1:serial no,2:ID,3:invalid,4:unregistered(serial no),5:unregistered(ID)] to entered value
        ibarcodetype = check_serialno_ID(barcodetext);
        if(ibarcodetype == 1){
            serialno = barcodetext.substring(4, 16);
        }
        if(ibarcodetype == 2){
            sID = barcodetext;
        }else {
            if (barcodetext.length() > 24) {
                sID = barcodetext.substring(0, barcodetext.length());
            }else {
                sID = barcodetext;
            }
        }

        // Update prompt message and search for TAG if serial no, ID
        handlerBarcode.post(new Runnable() {
                    int imessage_type;
                    String sworkserialno;
                    String sworkID;

                    Runnable setData(int _ibarcodetype, String _sworkserialno,String _sworkID) {
                        imessage_type = _ibarcodetype;
                        sworkserialno = _sworkserialno;
                        sworkID = _sworkID;
                        return this;
                    }

                    @Override
                    public void run() {
                        // Update prompt message
                        updatePromptMessageA(imessage_type,sworkserialno,sworkID);
                        textviewDummyFocus.requestFocus();
                        // If serial no or ID, search TAG (if not found for 5 seconds or more, make an error)
                        if ((imessage_type == 1) || (imessage_type == 2)) {
                            setButtonVisibleAfterTagNumberEntry();
                            closebarcode();
                            searchRFID(serialArray);
                        }
                    }
                }.setData(ibarcodetype, serialno, sID)
        );
    }

    // Check the entered value
    int check_serialno_ID(String snumber){
        int itype;
        if (snumber.length() == 24) {
            // In the case of TAG QR code (24 digits, in the case of "3C00xxxxxxxxxxxx1DD60000")
            int ireturn = setSerialNoFromUII(snumber);
            if (ireturn == -1) {
                itype = 3;
            }else if(ireturn == 0){
                itype = 4;
            }else {
                itype = 1;
            }
        } else {
            if ((snumber.length() > 0)&& (snumber.length() <= 5)) {
                // For ID (5 digits or less for ID)
                if (setSerialNoFromID(snumber) == 0) {
                    // If no serial no corresponding to the ID
                    itype = 5;
                } else {
                    // If serial no corresponding to the ID
                    itype = 2;
                }
            } else {
                itype = 3;
            }
        }
        return itype;
    }

    // Update prompt message according to display type
    private void updatePromptMessageA(int imessage_type,String sworkserialno,String sworkID) {
        textviewRegisteredTAG.setText("");
        switch (imessage_type) {
            // 1:serial no
            case 1:
                textviewOperationMessage.setText(getString(R.string.Searching_for_TAG));
                edittextTagQRcodeOrID.setText(sworkserialno);
                textviewRegisteredTAG.setText("");
                break;

            // 2:ID
            case 2:
                textviewOperationMessage.setText(getString(R.string.Searching_for_TAG));
                edittextTagQRcodeOrID.setText(sworkID);
                textviewRegisteredTAG.setText("");
                break;

            // 3:Invalid(不正)
            case 3:
                textviewOperationMessage.setText(getString(R.string.QR_code_is_invalid_Please_scan_it_again));
                break;

            // 4:Serial-no not registered
            case 4:
                textviewOperationMessage.setText(getString(R.string.This_Tag_is_not_registered));
                textviewRegisteredTAG.setText("");
                edittextTagQRcodeOrID.setText(sworkserialno);
                break;

            // 5:ID not registered
            case 5:
                textviewOperationMessage.setText(getString(R.string.This_ID_is_not_registered));
                textviewRegisteredTAG.setText("");
                edittextTagQRcodeOrID.setText(sworkID);
                break;
            default:
                break;
        }
    }

    // Turns on / off the LED of the specified serialno TAG
    private int writeTagWithLightOnOff(String serialno,int onoff) {
        String sUII = "3C00" + serialno + "1DD60000";
        try {
            if (onoff == LIGHT_ON) {
                switch (light_mode){
                    case 0:
                        // Button mode
                        mRFIDScanner.navigationTag.lightOn(stringToByte(sUII));
                        mRFIDScanner.navigationTag.stopLightOnByTrigger();
                        // インスタンス生成
                        // Instance generation
                        final CountDown countDown = new CountDown(endtime, interval);
                        // 開始
                        // Start countdown
                        countDown.start();
                        break;
                    case 1:
                        // Trigger mode
                        mRFIDScanner.navigationTag.startLightOnByTrigger(stringToByte(sUII));
                        break;
                }
            } else {
                mRFIDScanner.navigationTag.lightOff(stringToByte(sUII));
            }
            return 1;
        } catch (RFIDException e) {
            e.printStackTrace();
            Log.d("LightTag","Error22");
            return 0;
        }
    }

    private byte[] stringToByte(String hex) {
        byte[] bytes = new byte[hex.length() / 2];
        for (int index = 0; index < bytes.length; index++) {
            bytes[index] = (byte) Integer.parseInt(hex.substring(index * 2, (index + 1) * 2), 16);
        }
        return bytes;
    }

    private String byteToString(byte[] bytes) {
        StringBuilder stringBuilder = new StringBuilder();
        for (byte b : bytes) {
            stringBuilder.append(String.format("%02X", b));
        }
        return stringBuilder.toString();
    }

    // Set the initial parameters of SP1
    public void getallsettings() {
        try {
            mCommScannerParams = mScanner.getParams();
            // Data to backup commScannerParams
            saveParamsSetting = mScanner.getParams();
            setSettingsParams();
            mScanner.setParams(mCommScannerParams);
        } catch (CommException e) {
            e.printStackTrace();
            Log.d("LightTag","Error18");
        }

        try {
            mCommScannerBtSettings = mScanner.getBtSettings();
            // Data to backup commScannerBt
            saveBtSetting = mScanner.getBtSettings();
            setSettingsBT();
            mScanner.setBtSettings(mCommScannerBtSettings);
        } catch (CommException e) {
            e.printStackTrace();
            Log.d("LightTag","Error19");
        }
        try {
            mBarcodeScannerSettings = mBarcodeScanner.getSettings();
            // Data to backup barcode scanner setting
            saveBarcodeSetting = mBarcodeScanner.getSettings();
            setSettingsBarcodeScanner();
            mBarcodeScanner.setSettings(mBarcodeScannerSettings);
        } catch (BarcodeException e) {
            e.printStackTrace();
            Log.d("LightTag","Error20");
        }

        try {
            mRFIDScannerSettings = mRFIDScanner.getSettings();
            // Data to backup rfid setting
            saveRFIDSetting = mRFIDScanner.getSettings();
            setSettingsRFIDScanner();
            mRFIDScanner.setSettings(mRFIDScannerSettings);
        } catch (RFIDException e) {
            e.printStackTrace();
            Log.d("LightTag","Error21");
        }
    }

    private void setSettingsParams() {
        mCommScannerParams.btbutton.reConnect = CommScannerParams.Btbutton.ReConnect.ANY;
        mCommScannerParams.buzzerVolume = CommScannerParams.BuzzerVolume.LOW;
    }

    public void setSettingsBT() {
        mCommScannerBtSettings.master.tryingTime = CommScannerBtSettings.Master.TryingTime.NONE;
    }

    public void setSettingsBarcodeScanner() {
        mBarcodeScannerSettings.scan.triggerMode = BarcodeScannerSettings.Scan.TriggerMode.AUTO_OFF;
        mBarcodeScannerSettings.scan.lightMode = BarcodeScannerSettings.Scan.LightMode.AUTO;
        mBarcodeScannerSettings.scan.markerMode = BarcodeScannerSettings.Scan.MarkerMode.NORMAL;
        mBarcodeScannerSettings.scan.sideLightMode = BarcodeScannerSettings.Scan.SideLightMode.OFF;

        mBarcodeScannerSettings.decode.symbologies.ean13upcA.enabled = false;               // EAN-13 UPC-A
        mBarcodeScannerSettings.decode.symbologies.ean8.enabled = false;                    // EAN-8
        mBarcodeScannerSettings.decode.symbologies.upcE.enabled = false;                    // UPC-E
        mBarcodeScannerSettings.decode.symbologies.itf.enabled = false;                     // ITF
        mBarcodeScannerSettings.decode.symbologies.stf.enabled = false;                     // STF
        mBarcodeScannerSettings.decode.symbologies.codabar.enabled = false;                 // Codabar
        mBarcodeScannerSettings.decode.symbologies.code39.enabled = false;                  // Code39
        mBarcodeScannerSettings.decode.symbologies.code93.enabled = false;                  // Code93
        mBarcodeScannerSettings.decode.symbologies.code128.enabled = false;                 // Code128
        mBarcodeScannerSettings.decode.symbologies.msi.enabled = false;                     // MSI
        mBarcodeScannerSettings.decode.symbologies.gs1DataBar.enabled = false;              // GS1 Databar
        mBarcodeScannerSettings.decode.symbologies.gs1DataBarLimited.enabled = false;       // GS1 Databar Limited
        mBarcodeScannerSettings.decode.symbologies.gs1DataBarExpanded.enabled = false;      // GS1 Databar Expanded

        mBarcodeScannerSettings.decode.symbologies.qrCode.enabled = true;                   // QR Code
        mBarcodeScannerSettings.decode.symbologies.qrCode.model1.enabled = true;            // QR Code.Model1
        mBarcodeScannerSettings.decode.symbologies.qrCode.model2.enabled = true;            // QR Code.Model2
        mBarcodeScannerSettings.decode.symbologies.microQr.enabled = false;                 // QR Code.Micro QR
        mBarcodeScannerSettings.decode.symbologies.iqrCode.enabled = false;                 // iQR Code
        mBarcodeScannerSettings.decode.symbologies.iqrCode.square.enabled = false;          // iQR Code.Square
        mBarcodeScannerSettings.decode.symbologies.iqrCode.rectangle.enabled = false;       // iQR Code.Rectangle
        mBarcodeScannerSettings.decode.symbologies.dataMatrix.enabled = false;              // Data Matrix
        mBarcodeScannerSettings.decode.symbologies.dataMatrix.square.enabled = false;       // Data Matrix.Square
        mBarcodeScannerSettings.decode.symbologies.dataMatrix.rectangle.enabled = false;    // Data Matrix.Rectangle
        mBarcodeScannerSettings.decode.symbologies.pdf417.enabled = false;                  // PDF417
        mBarcodeScannerSettings.decode.symbologies.microPdf417.enabled = false;             // Micro PDF417
        mBarcodeScannerSettings.decode.symbologies.maxiCode.enabled = false;                // Maxi Code
        mBarcodeScannerSettings.decode.symbologies.gs1Composite.enabled = false;            // GS1 Composite
        mBarcodeScannerSettings.decode.symbologies.plessey.enabled = false;                 // Plessey
        mBarcodeScannerSettings.decode.symbologies.aztec.enabled = false;                   // Aztec

    }

    public void setSettingsRFIDScanner() {
        mRFIDScannerSettings.scan.triggerMode = RFIDScannerSettings.Scan.TriggerMode.CONTINUOUS2;
        mRFIDScannerSettings.scan.powerLevelRead = 30;
        mRFIDScannerSettings.scan.powerLevelWrite = 30;
        mRFIDScannerSettings.scan.qParam = 4;
        mRFIDScannerSettings.scan.sessionFlag = RFIDScannerSettings.Scan.SessionFlag.S0;
        mRFIDScannerSettings.scan.sessionInit = false;
        mRFIDScannerSettings.scan.polarization = RFIDScannerSettings.Scan.Polarization.Both;
        mRFIDScannerSettings.scan.doubleReading = RFIDScannerSettings.Scan.DoubleReading.Free;
        mRFIDScannerSettings.scan.linkProfile = 4;
        mRFIDScannerSettings.scan.powerSaveExt = RFIDScannerSettings.Scan.PowerSaveExt.DISABLE;
    }

    //====================================================
    // Set TAG serial number corresponding to ID in [serialArray]
    // Returns number set in [serialArray]
    //====================================================
    int setSerialNoFromID(String sworkID) {
        // Get a 5-digit ID
        String sID = "00000";
        sID = sID.concat(sworkID);
        sID = sID.substring(sworkID.length(), sworkID.length() + 5);

        // Set serial no corresponding to the 5-digit ID in "serialArray"
        String selparams= "IDno=?";
        String[] params = {sID};

        int icount = setSelecteItems(selparams,params);
        return icount;
    }

    //====================================================
    // Set TAG serial number corresponding to uii in [serialArray]
    // Returns number set in [serialArray]
    //====================================================
    int setSerialNoFromUII(String sworkUII) {
        if ((sworkUII.substring(0, 4).equals("3C00"))) {
            if ((sworkUII.substring(16, 24).equals("1DD60000"))) {
                // Check if there is a 12 digit serial no in the database
                // Set serial no to [serialArray] if there is one
                String selparams = "serialno=?";
                String[] params = {sworkUII.substring(4, 16)};
                int icount = setSelecteItems(selparams, params);
                return icount;
            } else {
                return -1;
            }
        }else{
            return -1;
        }
    }

    //==================================================================================================
    // The record of the specified condition is searched from the database,
    // and if it hits, the serial number of the TAG corresponding to [serialArray] is set.
    //==================================================================================================
    int setSelecteItems(String selparams,String[] params) {

        int icount;

        String[] cols = {"serialno", "IDno"};
        try (SQLiteDatabase db = helper.getReadableDatabase();
             Cursor cs = db.query("TAGForLight2", cols, selparams, params, null, null, null, null)) {
            icount =  cs.getCount();

            serialtagclear();
            if (icount != 0) {
                // If the ID is in the database, set "serialArray" to the "TAG serial number" corresponding to the ID
                cs.moveToFirst();
                for (int i = 0; i < cs.getCount(); i++) {
                    serialtagadd(cs.getString(0));
                    cs.moveToNext();
                }
            }
        }
        return icount;
    }
    //=============================
    // CLear [serialArray]
    //=============================
    private void serialtagclear() {
        serialArray.clear();
    }

    //=============================
    // Add tag for [serialArray]
    //=============================
    private void serialtagadd(String sserialno) {
        serialArray.add(sserialno);
    }

    //=============================
    // Setting button
    //=============================
    // Immediately after startup (waiting for connection with SP1)
    private void setButtonVisibleInit() {
        buttonRegisterTAG.setVisibility(View.INVISIBLE);
        buttonDisplayAllTAG.setVisibility(View.INVISIBLE);
        buttonLightOn.setVisibility(View.INVISIBLE);
        buttonLightOff.setVisibility(View.INVISIBLE);

        buttonHideRegisterTAG.setVisibility(View.VISIBLE);
        buttonHideDisplayAllTAG.setVisibility(View.VISIBLE);
        buttonHideLightOn.setVisibility(View.VISIBLE);
        buttonHideLightOff.setVisibility(View.VISIBLE);
        buttonModeTrigger.setEnabled(false);
        buttonModeButton.setEnabled(false);
    }

    // Immediately after startup (immediately after the connection with SP1 is completed)
    private void setButtonVisibleAfterConnect() {
        buttonRegisterTAG.setVisibility(View.VISIBLE);
        buttonDisplayAllTAG.setVisibility(View.VISIBLE);
        buttonLightOn.setVisibility(View.INVISIBLE);
        buttonLightOff.setVisibility(View.INVISIBLE);

        buttonHideRegisterTAG.setVisibility(View.INVISIBLE);
        buttonHideDisplayAllTAG.setVisibility(View.INVISIBLE);
        buttonHideLightOn.setVisibility(View.VISIBLE);
        buttonHideLightOff.setVisibility(View.VISIBLE);
        buttonModeTrigger.setEnabled(false);
        buttonModeButton.setEnabled(false);
    }

    private void setButtonVisibleAfterTagNumberEntry() {
        buttonRegisterTAG.setVisibility(View.VISIBLE);
        buttonDisplayAllTAG.setVisibility(View.VISIBLE);
        buttonLightOn.setVisibility(View.VISIBLE);
        buttonLightOff.setVisibility(View.VISIBLE);

        buttonHideRegisterTAG.setVisibility(View.INVISIBLE);
        buttonHideDisplayAllTAG.setVisibility(View.INVISIBLE);
        buttonHideLightOn.setVisibility(View.INVISIBLE);
        buttonHideLightOff.setVisibility(View.INVISIBLE);
        buttonModeTrigger.setEnabled(true);
        buttonModeButton.setEnabled(true);
    }

    // Update the database specification serialno information (Light on / off, battery status)
    private void dbupdatebattery(String serialNo, int battery, int light) {
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            ContentValues cv = new ContentValues();
            cv.put("battery_status", String.valueOf(battery));
            cv.put("onoff_status",String.valueOf(light));
            String[] params = {serialNo};
            db.update("TAGForLight2", cv, "serialno=?", params);
        }
    }

    // Update the database specification serialno information (Light on / off)
    // (Supplement: Update when the Light on / off button is pressed)
    private void dbupdatelight(String serialNo, int light) {
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            ContentValues cv = new ContentValues();
            if (light == LIGHT_ON) {
                cv.put("onoff_status", String.valueOf(DB_TAG_LIGHT_ON));
                cv.put("lighton_timer",String.valueOf(DB_TAG_LIGHT_ON_SECONDS));
            }else {
                cv.put("onoff_status", String.valueOf(DB_TAG_LIGHT_OFF));
                cv.put("lighton_timer",String.valueOf(DB_TAG_LIGHT_ON_EXPIRE));
            }
            String[] params = {serialNo};
            db.update("TAGForLight2", cv, "serialno=?", params);
        }
    }

    // Get the specified serialno information (Light on / off) from the database and update the display
    private String setdisplayline(String serialno) {
        Cursor cursor;
        String sRegisteredTAG= "";
        String customerID;

        // Get the specified serialno data from the database
        try (SQLiteDatabase db = helper.getReadableDatabase()) {
            String[] cols = {"serialno", "IDno","used_status", "battery_status", "onoff_status","lighton_timer"};
            String selparams = "serialno =?";
            String[] params = {serialno};
            cursor = db.query(
                    "TAGForLight2",
                    cols,
                    selparams, //selection
                    params, //selectionArgs
                    null, //groupBy
                    null, //having
                    null
            );

            // Processing when the specified serialno data can be acquired
            if(cursor.getCount()!= 0) {
                cursor.moveToFirst();
                for (int i = 0; i < cursor.getCount(); i++) {

                    // Format serialno and ID
                    String teststring = cursor.getString(1);
                    if(cursor.getString(1).length() != 0) {
                        customerID = "00000";
                        customerID = customerID.concat(cursor.getString(1));
                        customerID = customerID.substring(cursor.getString(1).length(), cursor.getString(1).length() + 5);
                    }else{
                        customerID = "-----";
                    }
                    sRegisteredTAG = String.format("%s&nbsp;&nbsp;%s", cursor.getString(0), customerID);

                    // Format Light on / off
                    switch (cursor.getInt(4)) {
                        case DB_TAG_LIGHT_ON:
                            sRegisteredTAG = sRegisteredTAG.concat("&nbsp;&nbsp;&nbsp;【ON 】");
                            break;
                        case DB_TAG_LIGHT_OFF:
                            sRegisteredTAG = sRegisteredTAG.concat("&nbsp;&nbsp;&nbsp;【OFF】");
                            break;
                        default:
                            sRegisteredTAG = sRegisteredTAG.concat("&nbsp;&nbsp;&nbsp;【----】");
                            break;
                    }

                    // Format the battery status
                    switch (cursor.getInt(3)) {
                        case DB_TAG_BATTERY_SHORT:
                            sRegisteredTAG = String.format("%s&nbsp;&nbsp;【<font color=\"red\">●</font>】", sRegisteredTAG);
                            break;
                        case DB_TAG_BATTERY_FULL:
                            sRegisteredTAG = String.format("%s&nbsp;&nbsp;【<font color=\"blue\">●</font>】", sRegisteredTAG);
                            break;
                        default:
                            sRegisteredTAG = String.format("%s&nbsp;&nbsp;【---】", sRegisteredTAG);
                            break;
                    }
                    cursor.moveToNext();
                }
            }
        }
        cursor.close();
        return sRegisteredTAG;
    }

    // With Light on, turn off the light of the TAG after the specified time has passed
    private void taglightoffControl(){
        Cursor cursor;
        boolean blightoffexist= false;
        String[] cols = {"serialno", "IDno","used_status", "battery_status", "onoff_status","lighton_timer"};
        String selparams = "used_status=? and onoff_status=? and lighton_timer>?";
        String[] params = {String.valueOf(DB_TAG_USED),String.valueOf(DB_TAG_LIGHT_ON),String.valueOf(DB_TAG_LIGHT_ON_EXPIRE)};

        // Get the TAG from the database when it is in use, LIGHT ON, and after the TAG lighting time has elapsed.
        try (SQLiteDatabase db = helper.getReadableDatabase()) {
            cursor = db.query(
                    "TAGForLight2",
                    cols,
                    selparams, //selection
                    params, //selectionArgs
                    null, //groupBy
                    null, //having
                    null
            );
            if (cursor.getCount() != 0) {
                try (SQLiteDatabase db1 = helper.getWritableDatabase()) {
                    cursor.moveToFirst();
                    for (int i = 0; i < cursor.getCount(); i++) {
                        ContentValues cv = new ContentValues();
                        if (cursor.getInt(DB_LIGHT_ON_TIMER) > TIMER_LIGHT_CONTROL_INTERVAL) {
                            cv.put("lighton_timer", String.valueOf(cursor.getInt(DB_LIGHT_ON_TIMER) - TIMER_LIGHT_CONTROL_INTERVAL));
                        } else {
                            cv.put("lighton_timer", String.valueOf(DB_TAG_LIGHT_ON_EXPIRE));
                            blightoffexist = true;
                        }
                        params = new String[]{cursor.getString(DB_SERIALNO)};
                        db.update("TAGForLight2", cv, "serialno=?", params);
                        cursor.moveToNext();
                    }
                }
            }else{
                return;
            }
            cursor.close();
        }

        // Processing when there is a TAG that needs to turn off Light
        if(blightoffexist==true) {
            String[] cols1 = {"serialno", "IDno","used_status", "battery_status", "onoff_status","lighton_timer"};
            selparams = "used_status=? and onoff_status=? and lighton_timer=?";
            String[] params1 = {String.valueOf(DB_TAG_USED),String.valueOf(DB_TAG_LIGHT_ON),String.valueOf(DB_TAG_LIGHT_ON_EXPIRE)};
            try (SQLiteDatabase db = helper.getReadableDatabase()) {
                cursor = db.query(
                        "TAGForLight2",
                        cols1,
                        selparams, //selection
                        params1, //selectionArgs
                        null, //groupBy
                        null, //having
                        null
                );

                if (cursor.getCount() != 0) {
                    closebarcode();
                    cursor.moveToFirst();
                    for (int i = 0; i < cursor.getCount(); i++) {
                        uii = "3C00" + cursor.getString(DB_SERIALNO) + "1DD60000";
                        writeTagWithLightOnOff(cursor.getString(DB_SERIALNO), LIGHT_OFF);
                        dbupdatelight(cursor.getString(DB_SERIALNO), LIGHT_OFF);
                        cursor.moveToNext();
                    }
                }
                cursor.close();
            }
        }
    }
    //=================================
    // Close barcode and RFID
    //=================================
    // Close barcode
    int closebarcode() {
        if (bBarcodeOpen == true) {
            try {
                bBarcodeOpen = false;
                mBarcodeScanner.closeReader();
                return 1;
            } catch (BarcodeException e) {
                e.printStackTrace();
                Log.d("LightTag", "Error1");
                return 0;
            }
        }else{
            return 1;
        }
    }

    // Close RFID
    int closerfid(){
        try {
            mRFIDScanner.navigationTag.stopLightOnByTrigger();
        }catch (Exception e){
            e.printStackTrace();
        }
        if (bRFIDOpen == true) {
            try {
                bRFIDOpen = false;
                mRFIDScanner.close();
                return 1;
            } catch (RFIDException e) {
                e.printStackTrace();
                return 0;
            }
        }else{
            return 1;
        }
    }
    //=================================
    // Open Barcode and RFID
    //=================================
    // Open Barcode
    int openbarcode() {
        if (bBarcodeOpen == false) {
            try {
                mBarcodeScanner.openReader();
                bBarcodeOpen = true;
                return 1;
            } catch (BarcodeException e) {
                e.printStackTrace();
                Log.d("LightTag", "Error3");
                return 0;
            }
        } else {
            return 1;
        }
    }
    //=================================
    // Search for TAG with specified serial number
    //=================================
    public void searchRFID(final ArrayList<String> serialarray) {
        workserialNo = "";
        handlerSearch.post(new Runnable() {
            @Override
            public void run() {

                List<String[]> list = new ArrayList<>();
                for(String serial:serialarray) {
                    try {
                        // Trigger OFF just in case
                        int buttery = -1;
                        int light = -1;
                        byte[] tag_uii;
                        String target_uii = "3C00" + serial + "1DD60000";
                        textviewRegisteredTAG.setText("");
                        RFIDScanner.NavigationTag.TagStatus a = null;
                        boolean flg = false;
                        try {
                            a = mRFIDScanner.getNavigationTag().getTagStatus(stringToByte(target_uii));
                            flg = true;
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                        mRFIDScanner.navigationTag.stopLightOnByTrigger();
                        onclick_ButtonMode(null);
                        mRFIDScanner.close();
                        if (flg == true && a != null) {
                            buttery = a.battery;
                            light = a.light;
                            tag_uii = a.uii;
                            String[] data ={byteToString(tag_uii), String.valueOf(buttery), String.valueOf(light)};
                            list.add(data);
                        }
                    } catch (RFIDException e) {
                        e.printStackTrace();
                        Log.d("LightTag", "Error13");
                    }
                }
                for (String[]row:list){
                    tagStatus(row);
                }

                // Finished processing all TAGs
                openbarcode();
                bRFIDOpen = true;
                textviewOperationMessage.setText(getString(R.string.TAG_is_found_You_can_register_next_TAG_or_turn_ON));
            }
        });
    }
    public void tagStatus(String[]data){
        String sserialNo = data[0].replace("3C00","");
        String serialNo = sserialNo.replace("1DD60000","");
        int ilight, ibattery;
        ibattery = Integer.valueOf(data[1]);
        ilight = Integer.valueOf(data[2]);
        // Update the database from the read TAG information
        dbupdatebattery(serialNo, ibattery, ilight);

        // Display the acquired TAG information
        handlerBarcode.post(new Runnable() {
                    String workserial = "";
                    Runnable setData(String _workserialNo) {
                        workserialNo = _workserialNo;
                        workserial = _workserialNo;
                        return this;
                    }
                    @Override
                    public void run() {
                        // Process display
                        CharSequence csHtml;
                        csHtml = Html.fromHtml(setdisplayline(workserial));
                        textviewRegisteredTAG.append(csHtml);
                        textviewRegisteredTAG.append("\n");
                    }
                }.setData(serialNo)
        );
    }
    //=========================================================
    // Ask for a folder to save the definition file. If it doesn't exist, create it
    //=========================================================
    public static String getAppStorageDirPath(Context context) {
        File[] dirs = context.getExternalFilesDirs(null);
        File dir = null;
        for (int i = dirs.length - 1; 0 <= i; i--) {
            if (dirs[i] != null) {
                dir = dirs[i];
                break;
            }
        }
        if (!dir.exists()) {
            boolean result = dir.mkdir();
            if (!result) {
                return null;
            }
        }
        return dir.getAbsolutePath() + "/";
    }
    class CountDown extends CountDownTimer {
        CountDown(long millisInFuture, long countDownInterval) {
            super(millisInFuture, countDownInterval);
        }
        @Override
        public void onFinish() {
            // Finish
            taglightoffControl();
        }
        // Called at intervals
        @Override
        public void onTick(long millisUntilFinished) {
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            // Transition to the home screen when the return button is pressed

            case KeyEvent.KEYCODE_BACK:

                // Transition the screen after the listener is released for registration.
                if (scannerConnectedOnCreate) {
                    super.getCommScanner().getRFIDScanner().setDataDelegate(null);
                }

                // Backup data
                try {
                    commScanner.setBtSettings(saveBtSetting);
                    commScanner.setParams(saveParamsSetting);
                } catch (CommException ex) {
                    ex.printStackTrace();
                    Log.d("onKeyDown","Error when backup params and bt setting ");
                }
                try {
                    commScanner.getRFIDScanner().setSettings(saveRFIDSetting);
                } catch (RFIDException ex) {
                    ex.printStackTrace();
                    Log.d("onKeyDown","Error when backup rfid setting ");
                }
                try {
                    if (bBarcodeOpen) {
                        mBarcodeScanner.closeReader();
                    }
                    commScanner.getBarcodeScanner().setSettings(saveBarcodeSetting);
                } catch (BarcodeException ex) {
                    ex.printStackTrace();
                    Log.d("onKeyDown","Error when backup barcode setting ");
                }

                disposeFlg = false;

                finish();
                return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}
