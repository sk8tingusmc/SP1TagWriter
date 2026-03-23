package densowave.com.DensoScannerSDK_demo;


import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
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
import com.densowave.scannersdk.Common.CommScanner;
import com.densowave.scannersdk.Dto.RFIDScannerSettings;
import com.densowave.scannersdk.Listener.BarcodeDataDelegate;
import com.densowave.scannersdk.RFID.RFIDException;
import com.densowave.scannersdk.RFID.RFIDScanner;

import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.List;

import static densowave.com.DensoScannerSDK_demo.NavigationTagActivity.mRFIDScanner;

public class TagDisplay extends BaseActivity implements BarcodeDataDelegate {

    private TextView textviewDummyFocus;
    private TextView textviewOperationMessage;
    private TextView textviewConnectDisconnect;
    private TextView textviewBattryLevel;
    private TextView textviewLightONOFF;
    private TextView textviewRegisteredTAG;
    private EditText edittextTagQRcodeOrID;
    private Button buttonLightTAG;
    private Button buttonSelectConnect;
    private Button buttonSelectBattry;
    private Button buttonSelectLight;
    private Button buttonSelectALL;
    private Button buttonHideLightTAG;
    private Button buttonHideSelectConnect;
    private Button buttonHideSelectBattry;
    private Button buttonHideSelectLight;
    private Button buttonHideSelectALL;
    private boolean bdummyfocus;

    private SimpleDatabaseHelper helper = null;
    private int iSelectConnect;
    private int iSelectBattery;
    private int iSelectLight;
    private Handler handlerScanner = new Handler();
    private Handler handlerSearch = new Handler();
    private boolean bBarcodeSetDataDelegate;
    private boolean bRFIDSetDataDelegate;

    // Database definition
    // Database TAG information
    private static final int DB_TAG_BATTERY_UNDEFINED = 0;
    private static final int DB_TAG_BATTERY_SHORT = 1;
    private static final int DB_TAG_BATTERY_FULL = 0;
    private static final int DB_TAG_LIGHT_ON = 1;
    private static final int DB_TAG_LIGHT_OFF = 0;
    private static final int DB_START_UPDATE = 1;
    private static final int DB_END_UPDATE = 2;

    // Position of each item obtained from database
    private static final int DB_SERIALNO = 0;
    private static final int DB_ID_NO = 1;
    private static final int DB_BATTERY_STATUS = 3;
    private static final int DB_ONOFF_STATUS = 4;
    private static final int DB_UPDATE_STATUS = 6;

    public ArrayList<String> serialArray = new ArrayList<>();

    //*******************************************
    // For TAG search
    // count > 0: Waiting for response from SP1
    // count = 0: Timeout
    // count = -1: Count is suspended
    // count = -2: Count stopped
    //*******************************************
    private static final int TIMER_BASIC_INTERVAL = 1000;
    private static final int TIMER_TAG_SEARCH = 10;     // 10秒間
    private int tagSearchTimer;
    private Runnable updateTimer;
    private Handler handlerTimer = new Handler();

    //************************************
    // Record of operation status
    //************************************
    private boolean bBarcodeOpen;               // Barcode open status
    private boolean bRFIDOpen;                  // RFID open status


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tagdisplay);

        NavigationTagActivity.mBarcodeScanner.setDataDelegate(this);
        bBarcodeSetDataDelegate = true;

        textviewDummyFocus = (TextView) findViewById(R.id.dummyfocus);
        textviewOperationMessage =  (TextView) findViewById(R.id.OperationMessage);
        edittextTagQRcodeOrID = (EditText) findViewById(R.id.TagQRcodeOrID);
        textviewConnectDisconnect = (TextView) findViewById(R.id.ConnectDisconnect);
        textviewBattryLevel =  (TextView) findViewById(R.id.BattryLevel);
        textviewLightONOFF =  (TextView) findViewById(R.id.LightONOFF);
        textviewRegisteredTAG =  (TextView) findViewById(R.id.RegisteredTAG);
        buttonLightTAG = (Button) findViewById(R.id.LightTAG);
        buttonSelectALL = (Button) findViewById(R.id.SelectALL);
        buttonSelectConnect = (Button) findViewById(R.id.SelectConnect);
        buttonSelectLight = (Button) findViewById(R.id.SelectLight);
        buttonSelectBattry = (Button) findViewById(R.id.SelectBattry);
        buttonHideLightTAG = (Button) findViewById(R.id.HideLightTAG);
        buttonHideSelectALL = (Button) findViewById(R.id.HideSelectALL);
        buttonHideSelectConnect = (Button) findViewById(R.id.HideSelectConnect);
        buttonHideSelectBattry = (Button) findViewById(R.id.HideSelectLight);
        buttonHideSelectLight = (Button) findViewById(R.id.HideSelectBattry);
        selectConnect(3);
        iSelectConnect = 3;
        selectbattery(3);
        iSelectBattery = 3;
        selectlight(3);
        iSelectLight = 3;
        setButtonVisibleInit();
        textviewOperationMessage.setText(getString(R.string.Collecting_TAGs_information));
        // Set un-updated in database
        helper = new SimpleDatabaseHelper(this);
        DBAllsetUpdateStatus(DB_START_UPDATE);
        // RFID open and update database to the last state
        bBarcodeSetDataDelegate = false;
        bRFIDSetDataDelegate = false;
        // Start of periodic timer start (1 second interval)
        // (tagSearchCount> = 0: Counting, tagSearchCount = -1: Count pause, tagSearchCount = -2: Count stop)
        tagSearchTimer = TIMER_TAG_SEARCH;
        starttimer();
        edittextTagQRcodeOrID.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {

                ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(v.getWindowToken(), 0);
                focusleave(v);
                return false;
            }
        });
        edittextTagQRcodeOrID.setOnFocusChangeListener(new android.view.View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(android.view.View view, boolean hasFocus) {
                // Processing when the focus is [entered] or [exited] in the edit view of [TAG No] or [ID] input
                if (hasFocus) {
                    // When focus is on. [Display IME and wait for input]
                    InputMethodManager inputMethodMgr = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                    inputMethodMgr.showSoftInput(view, 0);
                    bdummyfocus = false;
                } else {
                    focusleave(view);
                }
            }
        });

        new Handler().postDelayed(new Runnable() {
            // Runnable型のインスタンス化と定義
            @Override
            public void run() {
                openrfid();
            }
        }, 10);
        setdelegaterfid();
    }

    @Override
    protected void onPause() {
        super.onPause();

        if (bBarcodeOpen == true) {
            closebarcode();
            bBarcodeOpen = true;
        }

        NavigationTagActivity.mBarcodeScanner.setDataDelegate(null);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (bBarcodeOpen == true) {
            bBarcodeOpen = false;
            openbarcode();
        }

        NavigationTagActivity.mBarcodeScanner.setDataDelegate(this);
    }

    public void focusleave(View view){
        // When focus is off. [Erase IME and confirm input]
        InputMethodManager inputMethodMgr = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        inputMethodMgr.hideSoftInputFromWindow(view.getWindowToken(), InputMethodManager.HIDE_NOT_ALWAYS);

        if (bdummyfocus == true) {
            bdummyfocus = false;
            return;
        }
        // Set [1:serial no,2:ID,3:invalid,4:unregistered(serial no),5:unregistered(ID)] to entered value
        int ibarcodetype = check_serialno_ID(edittextTagQRcodeOrID.getText().toString());
        String sID = "";
        if (ibarcodetype == 2) {
            sID = edittextTagQRcodeOrID.getText().toString();
        } else {
            ibarcodetype = 5;
        }

        // Update the prompt message to display the specified [serial no] or [ID no] TAG information
        handlerScanner.post(new Runnable() {
                    int imessage_type;
                    ArrayList<String> serialArray;
                    String sID;

                    Runnable setData(int _ibarcodetype, ArrayList<String> _serialArray, String _sID) {
                        imessage_type = _ibarcodetype;
                        serialArray = _serialArray;
                        sID = _sID;
                        return this;
                    }

                    @Override
                    public void run() {
                        // Update prompt message
                        updatePromptMessageA(imessage_type, "", sID);
                        // Display registered data
                        textviewRegisteredTAG.setText("");
                        if ((imessage_type == 1) || (imessage_type == 2)) {
                            for (int i = 0; i < serialArray.size(); i++) {
                                display1tag(i, serialArray);
                            }
                        }
                    }
                }.setData(ibarcodetype, serialArray, sID)
        );
    }

    private void selectbattery(int type) {
        String html;
        CharSequence csHtml;
        switch (type) {
            case 1:
                html = String.format("【<font color=\"red\">●</font>】");
                csHtml = Html.fromHtml(html);
                textviewBattryLevel.setText(csHtml);
                break;
            case 2:
                html = String.format("【<font color=\"blue\">●</font>】");
                csHtml = Html.fromHtml(html);
                textviewBattryLevel.setText(csHtml);
                break;
            case 3:
                html = String.format("【ALL】");
                csHtml = Html.fromHtml(html);
                textviewBattryLevel.setText(csHtml);
                break;
            default:
                break;
        }
    }

    // Event when you touch the screen
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        bdummyfocus = true;
        textviewDummyFocus.requestFocus();
        return super.onTouchEvent(event);
    }

    private void selectlight(int type) {
        switch (type) {
            case 1:
                textviewLightONOFF.setText(getString(R.string.LightON_condition));
                break;
            case 2:
                textviewLightONOFF.setText(getString(R.string.LightOFF_condition));
                break;
            case 3:
                textviewLightONOFF.setText(getString(R.string.ALL_condition));
                break;
            default:
                break;
        }
    }

    private void selectConnect(int type) {
        switch (type) {
            case DB_START_UPDATE:
                textviewConnectDisconnect.setText(getString(R.string.ComNG_condition));
                break;
            case DB_END_UPDATE:
                textviewConnectDisconnect.setText(getString(R.string.ComOK_condition));
                break;
            default:
                textviewConnectDisconnect.setText(getString(R.string.ALL_condition));
                break;
        }
    }

    private String display1tag(int wkcounter, ArrayList<String> wkserialArray) {
        Cursor cursor;
        String s1Tag = "";

        try (SQLiteDatabase db = helper.getReadableDatabase()) {
            // Search database
            String[] cols = {"serialno", "IDno", "used_status", "battery_status", "onoff_status", "lighton_timer", "update_status"};
            String selparams = "serialno=?";
            String[] params = new String[]{wkserialArray.get(wkcounter)};
            cursor = db.query("TAGForLight2", cols, selparams, params, null, null, null);

            if (cursor.getCount() != 0) {
                cursor.moveToFirst();
                // Database update information
                int i = cursor.getInt(DB_UPDATE_STATUS);
                switch(i){
                    case DB_START_UPDATE:
                        textviewRegisteredTAG.append(" #");
                        break;
                    case DB_END_UPDATE:
                        textviewRegisteredTAG.append(" -");
                        break;
                }

                if (cursor.getString(DB_ID_NO).equals("")) {
                    s1Tag = String.format("%s%s&nbsp;&nbsp;-----", s1Tag, cursor.getString(DB_SERIALNO));

                } else {
                    s1Tag = String.format("%s%s&nbsp;&nbsp;%s", s1Tag, cursor.getString(DB_SERIALNO), cursor.getString(DB_ID_NO));
                }
                if(i == DB_END_UPDATE) {
                    switch (cursor.getInt(DB_ONOFF_STATUS)) {
                        case DB_TAG_LIGHT_ON:
                            s1Tag = s1Tag.concat("&nbsp;&nbsp;【ON 】");
                            break;
                        case DB_TAG_LIGHT_OFF:
                            s1Tag = s1Tag.concat("&nbsp;&nbsp;【OFF】");
                            break;
                        default:
                            s1Tag = s1Tag.concat("&nbsp;&nbsp;【-----】");
                            break;
                    }
                    switch (cursor.getInt(DB_BATTERY_STATUS)) {
                        case DB_TAG_BATTERY_SHORT:
                            s1Tag = String.format("%s&nbsp;&nbsp;【<font color=\"red\">●</font>】", s1Tag);
                            break;
                        case DB_TAG_BATTERY_FULL:
                            s1Tag = String.format("%s&nbsp;&nbsp;【<font color=\"blue\">●</font>】", s1Tag);
                            break;
                        default:
                            s1Tag = String.format("%s&nbsp;&nbsp;【---】", s1Tag);
                            break;
                    }
                } else {
                    s1Tag = s1Tag.concat("&nbsp;&nbsp;【-----】");
                    s1Tag = String.format("%s&nbsp;&nbsp;【---】", s1Tag);
                }

                textviewRegisteredTAG.append(Html.fromHtml(s1Tag));
                textviewRegisteredTAG.append("\n");
                cursor.close();
            }
            return s1Tag;
        }
    }

    private void displayalltag(int iworkConnect,int iworkSelectLight, int iworkSelectBattery) {
        Cursor cursor;
        String sRegisteredTAG= "";
        CharSequence csHtml;
        String customerID;

        textviewRegisteredTAG.setText("");
        try (SQLiteDatabase db = helper.getReadableDatabase()) {
            String order_by = "serialno ASC"; //  Value to sort, ascending (ASC) or descending (DESC)
            String[] cols = {"serialno", "IDno", "used_status", "battery_status", "onoff_status", "lighton_timer", "update_status"};
            String selparams = null;
            String[] params = null;
            //　　  Battery　　　　  Light
            //　　  1(Few/Less)      1（ON)
            //	　            　 　　2 (OFF)
            //	　　　　             3 (ALL)
            //　　　2(Many)          1（ON)
            //	　　　　             2 (OFF)
            //	　　　　             3 (ALL)
            //　　　3(Unsettled)     1（ON)
            //	　　　　             2 (OFF)
            //	　　　　             3 (ALL)
            //　　　4(ALL)           1（ON)
            //	　　　　             2 (OFF)
            //	　　　　             3 (ALL)
            if((iworkConnect==DB_START_UPDATE)||(iworkConnect==DB_END_UPDATE)) {
                switch (iworkSelectBattery) {
                    case 1:
                    case 2:
                        switch (iworkSelectLight) {
                            case 1:
                            case 2:
                                selparams = "update_status =? and battery_status =? and onoff_status=?";
                                params = new String[]{String.valueOf(iworkConnect), String.valueOf(iworkSelectBattery), String.valueOf(iworkSelectLight)};
                                break;
                            case 3:
                                selparams = "update_status =? and battery_status =?";
                                params = new String[]{String.valueOf(iworkConnect), String.valueOf(iworkSelectBattery)};
                                break;
                        }
                        break;
                    case 3:
                        switch (iworkSelectLight) {
                            case 1:
                            case 2:
                                selparams = "update_status =? and onoff_status=?";
                                params = new String[]{String.valueOf(iworkConnect), String.valueOf(iworkSelectLight)};
                                break;
                            case 3:
                                selparams = "update_status =?";
                                params = new String[]{String.valueOf(iworkConnect)};
                                break;
                        }
                        break;
                }
            } else {
                switch (iworkSelectBattery) {
                    case 1:
                        switch (iworkSelectLight) {
                            case 1:
                            case 2:
                                selparams = "battery_status =? and onoff_status=?";
                                params = new String[]{String.valueOf(iworkSelectBattery), String.valueOf(iworkSelectLight)};
                                break;
                            case 3:
                                selparams = "battery_status =?";
                                params = new String[]{String.valueOf(iworkSelectBattery)};
                                break;
                        }
                        break;
                    case 2:
                        switch (iworkSelectLight) {
                            case 1:
                                selparams = "battery_status =? and onoff_status=?";
                                params = new String[]{String.valueOf(iworkSelectBattery), String.valueOf(iworkSelectLight)};
                                break;
                            case 3:
                                selparams = "battery_status =?";
                                params = new String[]{String.valueOf(iworkSelectBattery)};
                                break;
                        }
                        break;
                    case 3:
                        switch (iworkSelectLight) {
                            case 1:
                            case 2:
                                selparams = "onoff_status=?";
                                params = new String[]{String.valueOf(iworkSelectLight)};
                                break;
                            case 3:
                                selparams = null;
                                params = null;
                                break;
                        }
                        break;
                }

            }
            cursor = db.query(
                    "TAGForLight2",
                    cols,
                    selparams, //selection
                    params, //selectionArgs
                    null, //groupBy
                    null, //having
                    order_by
            );
            cursor.moveToFirst();
            int j = cursor.getCount();
            for (int i = 0; i < cursor.getCount(); i++) {
                customerID = cursor.getString(DB_ID_NO);
                if(customerID.length() == 0){
                    customerID = "-----";
                }
                // Database update information
                int ii = cursor.getInt(DB_UPDATE_STATUS);
                switch(ii){
                    case DB_START_UPDATE:
                        textviewRegisteredTAG.append(" #");
                        break;
                    case DB_END_UPDATE:
                        textviewRegisteredTAG.append(" -");
                        break;
                }
                sRegisteredTAG = String.format("%s&nbsp;&nbsp;%s", cursor.getString(DB_SERIALNO), customerID);

                // Battery Status
                if(cursor.getInt(DB_UPDATE_STATUS) == DB_END_UPDATE) {
                    switch (cursor.getInt(DB_ONOFF_STATUS)) {
                        case DB_TAG_LIGHT_ON:
                            sRegisteredTAG = sRegisteredTAG.concat("&nbsp;&nbsp;【ON 】");
                            break;
                        case DB_TAG_LIGHT_OFF:
                            sRegisteredTAG = sRegisteredTAG.concat("&nbsp;&nbsp;【OFF】");
                            break;
                        default:
                            sRegisteredTAG = sRegisteredTAG.concat("&nbsp;&nbsp;【-----】");
                            break;
                    }
                }else{
                    sRegisteredTAG = sRegisteredTAG.concat("&nbsp;&nbsp;【-----】");
                }
                if(cursor.getInt(DB_UPDATE_STATUS) == DB_END_UPDATE) {
                    switch (cursor.getInt(DB_BATTERY_STATUS)) {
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
                }else{
                    sRegisteredTAG = String.format("%s&nbsp;&nbsp;【---】", sRegisteredTAG);
                }
                csHtml = Html.fromHtml(sRegisteredTAG);
                textviewRegisteredTAG.append(csHtml);
                textviewRegisteredTAG.append("\n");
                cursor.moveToNext();
            }
            cursor.close();
        }
    }

    @Override
    public void onBarcodeDataReceived(CommScanner commScanner, BarcodeDataReceivedEvent barcodeEvent) {
        List<BarcodeData> barcodeDataList = barcodeEvent.getBarcodeData();
        BarcodeData barcodeData = barcodeDataList.get(0);
        // Check read QR code
        String barcodetext = null;
        int ibarcodetype;
        String sserialno = "";
        String sID = "";

        try {
            barcodetext = new String(barcodeData.getData(), "Shift-JIS");
        } catch (UnsupportedEncodingException e) {
            e.printStackTrace();
            Log.d("LightTag","Error7");
        }

        // Set [1:serial no,2:ID,3:invalid,4:unregistered(serial no),5:unregistered(ID)] to entered value
        ibarcodetype = check_serialno_ID(barcodetext);
        if(ibarcodetype == 1){
            sserialno = barcodetext.substring(4, 16);
        }
        if(ibarcodetype == 2){
            sID = barcodetext;
        }

        // Update the prompt message to display the specified [serial no] or [ID no] TAG information
        handlerScanner.post(new Runnable() {
                    int imessage_type;
                    ArrayList<String> serialArray;
                    String sserialno;
                    String sID;

                    Runnable setData(int _ibarcodetype, ArrayList<String> _serialArray, String _sserialno, String _sID) {
                        imessage_type = _ibarcodetype;
                        serialArray = _serialArray;
                        sserialno = _sserialno;
                        sID = _sID;
                        return this;
                    }
                    @Override
                    public void run() {
                        // Update prompt message
                        updatePromptMessageA(imessage_type,sserialno,sID);
                        // Display registered data
                        textviewRegisteredTAG.setText("");
                    }
                }.setData(ibarcodetype, serialArray, sserialno, sID)
        );
    }

    public void onclick_lightTAG(View view) {
        // End the use of SP1
        resetdelegateBarcode();
        resetdelegaterfid();
        closebarcode();
        closerfid();
        finish();
    }

    public void onclick_SelectConnect(View view) {
        iSelectConnect++;
        if(iSelectConnect==4){
            iSelectConnect = 1;
        }
        edittextTagQRcodeOrID.setText("");
        selectConnect(iSelectConnect);
        displayalltag(iSelectConnect,iSelectLight,iSelectBattery);
    }

    public void onclick_SelectLight(View view) {
        iSelectLight++;
        if(iSelectLight == 4){
            iSelectLight = 1;
        }
        edittextTagQRcodeOrID.setText("");
        selectlight(iSelectLight);
        displayalltag(iSelectConnect,iSelectLight,iSelectBattery);
    }

    public void onclick_SelectBattry(View view) {
        iSelectBattery++;
        if(iSelectBattery == 4){
            iSelectBattery = 1;
        }
        edittextTagQRcodeOrID.setText("");
        selectbattery(iSelectBattery);
        displayalltag(iSelectConnect,iSelectLight,iSelectBattery);
    }

    public void onclick_SelectAll(View view) {

        //----------------------------
        closebarcode();

        selectConnect(3);
        iSelectConnect = 3;
        selectbattery(3);
        iSelectBattery = 3;
        selectlight(3);
        iSelectLight = 3;
        textviewOperationMessage.setText(getString(R.string.Collecting_TAGs_information));
        textviewRegisteredTAG.setText("");
        edittextTagQRcodeOrID.setText("");

        // Set un-updated in database
        helper = new SimpleDatabaseHelper(this);
        DBAllsetUpdateStatus(DB_START_UPDATE);
        //FPT 210621A-S Fix bug 4838
        // 周期タイマ起動（１秒間隔）のスタート（tagSearchCount>=0:カウント中、tagSearchCount=-1:カウント一時中断、tagSearchCount=-2：カウント停止）
        tagSearchTimer = TIMER_TAG_SEARCH;
        starttimer();
        //FPT 210621A-E Fix bug 4838
        openrfid();
    }

    int check_serialno_ID(String snumber){
        int itype;
        if (snumber.length() == 24) {
            // For TAG QR code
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
                if (setSerialNoFromID(snumber) == 0){
                    // If no serial no corresponding to the ID
                    itype = 5;
                }else{
                    // If serial no corresponding to the ID
                    itype = 2;
                }
            } else {
                itype = 3;
            }
        }
        return itype;
    }

    //============================================================
    //  Set TAG serial number corresponding to ID in [serialArray]
    //  Returns number set in [serialArray]
    //============================================================
    int setSerialNoFromID(String sworkID) {
        // Get a 5-digit ID
        //5桁のIDを得る
        String sID = "00000";
        sID = sID.concat(sworkID);
        sID = sID.substring(sworkID.length(), sworkID.length() + 5);

        // Set seril no corresponding to 5-digit ID in [serialArray]
        String selparams= "IDno=?";
        String[] params = {sID};

        int icount = setSelecteItems(selparams,params);
        return icount;
    }

    //=============================================================
    // Set TAG serial number corresponding to uii in [serialArray]
    // Returns number set in [serialArray]
    //=============================================================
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

    //======================================================================================
    // The record of the specified condition is searched from the database,
    // and if it hits, the serial number of the TAG corresponding to [serialArray] is set.
    //=======================================================================================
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

    //============================================
    // Search for TAG with specified serial number
    // ===========================================
    public void searchRFID() {
        handlerSearch.post(new Runnable() {
            @Override
            public void run() {
                try {
                    int buttery = -1;
                    int light = -1;

                    textviewRegisteredTAG.setText("");
                    RFIDScanner.NavigationTag.TagStatus[] a = mRFIDScanner.getNavigationTag().getTagStatusAll();
                    if(a!=null){
                        for(RFIDScanner.NavigationTag.TagStatus row: a) {
                            // Convert the obtained UII to a string
                            String target_tag1 = byteToString(row.uii);
                            // Convert to UII excluding fixed values
                            String target_tag2 = target_tag1.substring(4,16);
                            buttery = row.battery;
                            light = row.light;
                            tagStatus(buttery, light,target_tag2);
                        }
                        // Finished processing all TAGs
                        openbarcode();
                        textviewOperationMessage.setText(getString(R.string.TAG_is_found_You_can_register_next_TAG_or_turn_ON));
                    }
                    setButtonVisibleWaitInput();
                    bRFIDOpen = true;
                } catch (RFIDException e) {
                    e.printStackTrace();
                    Log.d("LightTag", "Error13");
                }
            }
        });
    }

    public void tagStatus(int battery,int light,String serialno){
        String sserialNo = serialno;
        int ilight, ibattery;
        ibattery = battery;
        ilight = light;
        // Update the database from the read TAG information
        DB1setUpdateStatus(DB_END_UPDATE, ibattery, ilight, serialno);
    }

    //=================================
    // Close barcode and RFID
    //=================================
    // Close barcode
    int closebarcode() {
        if (bBarcodeOpen == true) {
            try {
                NavigationTagActivity.mBarcodeScanner.closeReader();
                bBarcodeOpen = false;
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
    private int closerfid(){
        if (bRFIDOpen == true) {
            try {
                NavigationTagActivity.mRFIDScannerSettings = mRFIDScanner.getSettings();
                NavigationTagActivity.mRFIDScannerSettings.scan.triggerMode = RFIDScannerSettings.Scan.TriggerMode.CONTINUOUS2;
                mRFIDScanner.setSettings(NavigationTagActivity.mRFIDScannerSettings);
                bRFIDOpen = false;
                return 1;
            } catch (RFIDException e) {
                e.printStackTrace();
                return 0;
            }
            finally {
                return 1;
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
                NavigationTagActivity.mBarcodeScanner.openReader();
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

    // Open RFID
    private int openrfid(){
        if (bRFIDOpen == false) {
            try {
                NavigationTagActivity.mRFIDScannerSettings = mRFIDScanner.getSettings();
                NavigationTagActivity.mRFIDScannerSettings.scan.triggerMode = RFIDScannerSettings.Scan.TriggerMode.CONTINUOUS1;
                mRFIDScanner.setSettings(NavigationTagActivity.mRFIDScannerSettings);
                // Search RFID
                searchRFID();
                bRFIDOpen = true;
                return 1;
            } catch (RFIDException e) {
                e.printStackTrace();
                Log.d("LightTag", "Error3");
                return 0;
            }
        } else {
            searchRFID();
            return 1;
        }
    }

    private void resetdelegateBarcode() {
        if (bBarcodeSetDataDelegate == true) {
            NavigationTagActivity.mBarcodeScanner.setDataDelegate(null);
            bBarcodeSetDataDelegate = false;
        }
    }

    private void setdelegaterfid() {
        if (bRFIDSetDataDelegate == false) {
            bRFIDSetDataDelegate = true;
        }
    }

    private void resetdelegaterfid(){
        if (bRFIDSetDataDelegate == true) {
            mRFIDScanner.setDataDelegate(null);
            bRFIDSetDataDelegate = false;
        }
    }

    private String byteToString(byte[] bytes) {
        StringBuilder stringBuilder = new StringBuilder();
        for (byte b : bytes) {
            stringBuilder.append(String.format("%02X", b));
        }
        return stringBuilder.toString();
    }

    // Set "Update start" for each record in the database
    private void DBAllsetUpdateStatus(int iupdate_status) {
        String[] cols = {"serialno", "IDno", "used_status", "battery_status", "onoff_status", "lighton_timer", "update_status"};

        try (SQLiteDatabase db = helper.getReadableDatabase();
             Cursor cursor = db.query("TAGForLight2", cols, null, null, null, null, null, null)) {
            int count = cursor.getCount();
            if(count!=0) {
                cursor.moveToFirst();
                try (SQLiteDatabase db1 = helper.getWritableDatabase()) {
                    for (int i = 0; i < count; i++) {
                        ContentValues cv = new ContentValues();
                        cv.put("update_status", String.valueOf(iupdate_status));
                        cv.put("battery_status",String.valueOf(DB_TAG_BATTERY_UNDEFINED));
                        String param = cursor.getString(DB_SERIALNO);
                        String[] params = {param};
                        db.update("TAGForLight2", cv, "serialno=?", params);
                        cursor.moveToNext();
                    }
                }
            }
        }
    }

    private void DB1setUpdateStatus(int iupdate_status,int ibattery_status,int ionoff_status, String sserialno) {
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            ContentValues cv = new ContentValues();
            if(ibattery_status != -1) {
                cv.put("battery_status", String.valueOf(ibattery_status));
            }
            if(ionoff_status != -1) {
                cv.put("onoff_status", String.valueOf(ionoff_status));
            }
            if(iupdate_status != -1) {
                cv.put("update_status", String.valueOf(iupdate_status));
            }
            String[] params = {sserialno};
            db.update("TAGForLight2", cv, "serialno=?", params);
        }
    }

    //=========================
    // Timer that starts at 1 second intervals
    //=========================
    private void starttimer() {
        updateTimer = new Runnable() {
            @Override
            public void run() {
                // Control to automatically turn off TAG LIGHT (check at "TIMER_LIGHT_CONTROL_INTERVAL" intervals)
                if (tagSearchTimer == 0) {
                    iSelectConnect = 3;
                    selectConnect(iSelectConnect);
                    iSelectLight = 3;
                    selectlight(iSelectLight);
                    iSelectBattery = 3;
                    selectbattery(iSelectBattery);

                    displayalltag(iSelectConnect,iSelectLight,iSelectBattery);
                    closerfid();
                    resetdelegaterfid();
                    openbarcode();
                    textviewOperationMessage.setText(getString(R.string.Please_scan_QR_code_on_TAG_or_input_ID_manually));
                    setButtonVisibleWaitInput();
                    handlerTimer.removeCallbacks(updateTimer);
                } else {
                    tagSearchTimer--;
                    handlerTimer.postDelayed(updateTimer, TIMER_BASIC_INTERVAL);
                }
            }
        };
        handlerTimer.postDelayed(updateTimer, TIMER_BASIC_INTERVAL);
    }

    // Update prompt message according to display type
    private void updatePromptMessageA(int imessage_type,String sworkserialno,String sworkID) {
        textviewRegisteredTAG.setText("");
        switch (imessage_type) {
            // 1:serial no
            case 1:
                textviewOperationMessage.setText(getString(R.string.Please_scan_QR_code_on_TAG_or_input_ID_manually));
                edittextTagQRcodeOrID.setText(sworkserialno);
                break;

            // 2:ID
            case 2:
                textviewOperationMessage.setText(getString(R.string.Please_scan_QR_code_on_TAG_or_input_ID_manually));
                edittextTagQRcodeOrID.setText(sworkID);
                break;

            // 3:Invalid (不正)
            case 3:
                textviewOperationMessage.setText(getString(R.string.QR_code_is_invalid_Please_scan_it_again));
                edittextTagQRcodeOrID.setText("");
                break;

            // 4:Serial-no not registered
            case 4:
                textviewOperationMessage.setText(getString(R.string.This_Tag_is_not_registered));
                edittextTagQRcodeOrID.setText(sworkserialno);
                break;

            // 5:ID Not registered
            case 5:
                textviewOperationMessage.setText(getString(R.string.This_ID_is_not_registered));
                edittextTagQRcodeOrID.setText(sworkID);
                break;
            default:
                break;
        }
    }

    //=============================
    //  Setting button
    //=============================
    // After app start (Reading tag)
    private void setButtonVisibleInit() {
        buttonLightTAG.setVisibility(View.INVISIBLE);
        buttonSelectALL.setVisibility(View.INVISIBLE);
        buttonSelectConnect.setVisibility(View.INVISIBLE);
        buttonSelectLight.setVisibility(View.INVISIBLE);
        buttonSelectBattry.setVisibility(View.INVISIBLE);

        buttonHideLightTAG.setVisibility(View.VISIBLE);
        buttonHideSelectALL.setVisibility(View.VISIBLE);
        buttonHideSelectConnect.setVisibility(View.VISIBLE);
        buttonHideSelectBattry.setVisibility(View.VISIBLE);
        buttonHideSelectLight.setVisibility(View.VISIBLE);
    }

    // After read tag
    private void setButtonVisibleWaitInput() {
        buttonLightTAG.setVisibility(View.VISIBLE);
        buttonSelectALL.setVisibility(View.VISIBLE);
        buttonSelectConnect.setVisibility(View.VISIBLE);
        buttonSelectLight.setVisibility(View.VISIBLE);
        buttonSelectBattry.setVisibility(View.VISIBLE);

        buttonHideLightTAG.setVisibility(View.INVISIBLE);
        buttonHideSelectALL.setVisibility(View.INVISIBLE);
        buttonHideSelectConnect.setVisibility(View.INVISIBLE);
        buttonHideSelectBattry.setVisibility(View.INVISIBLE);
        buttonHideSelectLight.setVisibility(View.INVISIBLE);
    }
}

