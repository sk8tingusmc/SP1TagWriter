package densowave.com.DensoScannerSDK_demo;


import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.os.Handler;
import android.text.InputType;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.densowave.scannersdk.Barcode.BarcodeData;
import com.densowave.scannersdk.Barcode.BarcodeDataReceivedEvent;
import com.densowave.scannersdk.Barcode.BarcodeException;
import com.densowave.scannersdk.Common.CommScanner;
import com.densowave.scannersdk.Listener.BarcodeDataDelegate;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.List;

public class TagRegister extends BaseActivity implements BarcodeDataDelegate {

    public ArrayList<String> serialArray = new ArrayList<>();
    public ArrayList<String> lightTAG_DEF_ARRAY = new ArrayList<>();

    //************************************
    // Variable definitions commonly used in screen display
    //************************************
    private TextView textviewDummyFocus;
    private Button buttonLightTAG;
    private Button buttonHideLightTAG;
    private TextView textviewOperationMessage;
    private EditText edittextSerialno;
    private EditText edittextIDno;
    private Button buttonReadDefinitionFile;
    private Button buttonHideReadDefinitionFile;
    private Button buttonRegisterTAGbyID;
    private Button buttonHideRegisterTAGbyID;
    private Button buttonReleaseTAGbyID;
    private Button buttonHideReleaseTAGbyID;
    private Button buttonDeleteAllTAG;
    private Button buttonHideDeleteAllTAG;
    private Button buttonRegister_OK;
    private Button buttonHideRegister_OK;
    private Button buttonRegister_NG;
    private Button buttonHideRegister_NG;
    private boolean bdummyfocus;

    //************************************
    // Record of operation status
    //************************************
    private boolean bBarcodeOpen;   // Barcode open status

    private SimpleDatabaseHelper helper = null;
    private Handler handlerBarcode = new Handler();
    private String supdateserialNo;
    private String supdateIDno;
    private TextView textviewRegisteredTAG;
    private boolean bepcup;
    private boolean bIDup;
    private int idbUpdateStatus;

    // Position of each Item obtained from DB
    private static final int DB_SERIALNO = 0;
    private static final int DB_ID_NO = 1;

    // DB update conditions
    private static final int DB_Register_Newserialno = 1;
    private static final int DB_Register_NewserialnoAndNewIDno = 2;
    private static final int DB_Register_SameserialnoAndNewIDno = 3;
    private static final int DB_Register_SameserialnoAndSameIDno = 4;
    private static final int DB_Register_SameserialnoAndUpdateIDno = 5;
    private static final int DB_Release_serialnoAndIDno = 10;
    private static final int DB_Release_AllserialnoWithIDno = 11;
    private static final int DB_Release_serialno = 12;

    private static final int DB_Register_DefinitionData = 20;
    private static final int DB_Delete_AllTag = 100;

    // Database TAG information
    private static final int DB_TAG_BATTERY_FULL = 2;
    private static final int DB_TAG_LIGHT_OFF = 2;
    private static final int DB_TAG_LIGHT_ON_EXPIRE = 0;
    private static final int DB_TAG_NOTUSED = 1;

    // File related definitions
    // File Name
    public static final String SERIALNO_IDNO_FILE_NAME = "light_tag.txt";
    // File operation error
    private static final int FILE_NOT_FOUND = 100;
    private static final int FILE_READ_ERROR = 101;
    private static final int FILE_NO_RECORD = 102;
    private static final int NO_SERIAL_NO = 1;
    private static final int SERIAL_NO_LENGTH_ERROR = 2;
    private static final int NO_ID_NO = 11;
    private static final int ID_NO_LENGTH_ERROR = 12;
    private static final int ID_NO_NOT_NUMERIC = 13;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tagregister);

        // Database processing
        helper = new SimpleDatabaseHelper(this);
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            Toast.makeText(this, "接続しました",
                    Toast.LENGTH_SHORT).show();
        }

        // Display setting
        textviewDummyFocus = (TextView) findViewById(R.id.dummyfocus);
        buttonLightTAG = (Button) findViewById(R.id.LightTAG);
        buttonHideLightTAG = (Button) findViewById(R.id.HideLightTAG);
        textviewOperationMessage =  (TextView) findViewById(R.id.OperationMessage);
        edittextSerialno = (EditText) findViewById(R.id.serialno);
        edittextIDno = (EditText) findViewById(R.id.IDno);
        buttonReadDefinitionFile = (Button) findViewById(R.id.ReadDefinitionFile);
        buttonHideReadDefinitionFile = (Button) findViewById(R.id.HideReadDefinitionFile);
        buttonRegisterTAGbyID = (Button) findViewById(R.id.registerTAGbyID);
        buttonHideRegisterTAGbyID = (Button) findViewById(R.id.HideregisterTAGbyID);
        buttonReleaseTAGbyID = (Button) findViewById(R.id.releaseTAGbyID);
        buttonHideReleaseTAGbyID = (Button) findViewById(R.id.HidereleaseTAGbyID);
        buttonDeleteAllTAG = (Button) findViewById(R.id.deleteAllTAG);
        buttonHideDeleteAllTAG = (Button) findViewById(R.id.HidedeleteAllTAG);
        buttonRegister_OK = (Button) findViewById(R.id.register_OK);
        buttonRegister_NG = (Button) findViewById(R.id.register_NG);
        buttonHideRegister_OK = (Button) findViewById(R.id.Hideregister_OK);
        buttonHideRegister_NG = (Button) findViewById(R.id.Hideregister_NG);

        edittextSerialno.setRawInputType(InputType.TYPE_NULL);
        edittextSerialno.setTextIsSelectable(true);
        edittextSerialno.requestFocus();

        setButtonVisibleInit();

        // Processing when IDno is entered
        edittextIDno.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER) {
                    ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(v.getWindowToken(), 0);
                }
                int iTAGnumber;
                iTAGnumber = checkserialno();
                textviewRegisteredTAG.setText("");
                if(iTAGnumber == 0){
                    // TAG number and Group ID entered
                    setSerialNoFromUII("3C00" + edittextSerialno.getText().toString() + "1DD60000");
                    display1TAGnumber(edittextSerialno.getText().toString());
                }else{
                    // Only Group ID entered
                    setSerialNoFromGroup(edittextIDno.getText().toString());
                    displayAllGroupID(edittextIDno.getText().toString());
                }

                textviewDummyFocus.requestFocus();
                return false;
            }
        });

        // Processing when the focus is on and out of the IDno part
        edittextIDno.setOnFocusChangeListener(new android.view.View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(android.view.View view, boolean hasFocus) {
                // Processing when the focus is "entered" or "exited" in the edit view of "TAG No" or "ID" input
                if (hasFocus) {
                    // When the focus is on. "Display IME and wait for input"
                    InputMethodManager inputMethodMgr = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                    inputMethodMgr.showSoftInput(view, 0);
                    bdummyfocus = false;
                } else {
                    // When the focus comes out. "Erase IME and confirm input"
                    InputMethodManager inputMethodMgr = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                    inputMethodMgr.hideSoftInputFromWindow(view.getWindowToken(), InputMethodManager.HIDE_NOT_ALWAYS);

                    if (bdummyfocus == true) {
                        bdummyfocus = false;
                        return;
                    }
                }
            }
        });
        textviewRegisteredTAG = (TextView) findViewById(R.id.RegisteredTAG);
        textviewOperationMessage.setText(getString(R.string.Please_scan_QR_code_on_TAG));
        textviewRegisteredTAG.setText("");

        bBarcodeOpen = false;
        bepcup = true;
        bIDup = true;
    }

    // Event when you touch the screen
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        bdummyfocus = true;
        textviewDummyFocus.requestFocus();
        return super.onTouchEvent(event);
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Initial setting of SP1 (open barcode)
        openbarcode();
        NavigationTagActivity.mBarcodeScanner.setDataDelegate(this);

        // Display-related initialization
        textviewOperationMessage.setText(getString(R.string.Please_scan_QR_code_on_TAG_or_input_ID_manually));
    }

    @Override
    protected void onPause() {
        super.onPause();

        closebarcode();
        NavigationTagActivity.mBarcodeScanner.setDataDelegate(null);
    }

    @Override
    public void onBarcodeDataReceived(CommScanner commScanner, BarcodeDataReceivedEvent barcodeEvent) {
        int QRcodetype;
        int iTAGnumber;
        int iInputtype = 0;

        List<BarcodeData> barcodeDataList = barcodeEvent.getBarcodeData();
        BarcodeData barcodeData = barcodeDataList.get(0);
        String barcodetext = null;
        try {
            barcodetext = new String(barcodeData.getData(), "Shift-JIS");
        } catch (UnsupportedEncodingException e) {
            e.printStackTrace();
        }
        QRcodetype = check_QRcode(barcodetext);
        if(QRcodetype == 1){
            // If a TAG number is entered
            setSerialNoFromUII(barcodetext);
        } else if(QRcodetype == 2) {
            // If no group ID has been entered
            iTAGnumber = checkserialno();
            if(iTAGnumber == 0){
                // TAG number and Group ID entered
                setSerialNoFromUII("3C00" + edittextSerialno.getText().toString() + "1DD60000");
            } else {
                // Only Group ID entered
                setSerialNoFromGroup(barcodetext);
                iInputtype = 1;
            }
        }

        // Update the prompt message and search for TAG if serialno, ID
        handlerBarcode.post(new Runnable() {
                    int imessage_type;
                    int display_type;
                    String sQRcode;

                    Runnable setData(int _imessage_type,  int _display_type, String _sQRcode) {
                        imessage_type = _imessage_type;
                        display_type = _display_type;
                        sQRcode = _sQRcode;
                        return this;
                    }

                    @Override
                    public void run() {
                        // Registration information area clear
                        textviewRegisteredTAG.setText("");

                        // Update prompt message
                        switch (imessage_type) {
                            case 1:
                                edittextSerialno.setText((sQRcode.substring(4, 16)));
                                display1TAGnumber(sQRcode.substring(4, 16));
                                textviewOperationMessage.setText(getString(R.string.Please_scan_QR_code_on_TAG_or_input_ID_manually));
                                edittextIDno.requestFocus();
                                break;
                            case 2:
                                edittextIDno.setText(sQRcode);
                                if(display_type == 0){
                                    // TAG number Display matching TAG information specified
                                    display1TAGnumber(edittextSerialno.getText().toString());
                                } else {
                                    // Display matching TAG information for group ID specification
                                    displayAllGroupID(sQRcode);
                                }
                                textviewOperationMessage.setText(getString(R.string.Please_scan_QR_code_on_TAG_or_input_ID_manually));
                                edittextSerialno.requestFocus();
                                break;
                            case 3:
                                textviewOperationMessage.setText(getString(R.string.The_TAG_number_is_incorrect));
                                break;
                        }
                    }
                }.setData(QRcodetype, iInputtype, barcodetext)
        );
    }

    private int displayalltag(int iworkorder) {
        Cursor cursor;
        String sRegisteredTAG;
        String customerID;
        String order_by;
        textviewRegisteredTAG.setText("");
        try (SQLiteDatabase db = helper.getReadableDatabase()) {
            if (iworkorder == 1) {
                if (bepcup == true) {
                    if (bIDup == true) {
                        order_by = "serialno ASC, IDno ASC"; // The value to sort, ascending (ASC) or descending (DESC)
                    } else {
                        order_by = "serialno ASC, IDno DESC"; // The value to sort, ascending (ASC) or descending (DESC)
                    }
                } else {
                    if (bIDup == true) {
                        order_by = "serialno DESC, IDno ASC"; // The value to sort, ascending (ASC) or descending (DESC)
                    } else {
                        order_by = "serialno DESC, IDno DESC"; // The value to sort, ascending (ASC) or descending (DESC)
                    }
                }
            } else {
                if (bepcup == true) {
                    if (bIDup == true) {
                        order_by = "IDno ASC, serialno ASC"; // The value to sort, ascending (ASC) or descending (DESC)
                    } else {
                        order_by = "IDno DESC, serialno ASC"; // The value to sort, ascending (ASC) or descending (DESC)
                    }
                } else {
                    if (bIDup == true) {
                        order_by = "IDno ASC, serialno DESC"; // The value to sort, ascending (ASC) or descending (DESC)
                    } else {
                        order_by = "IDno DESC, serialno DESC"; // The value to sort, ascending (ASC) or descending (DESC)
                    }
                }
            }
            String[] cols = {"serialno", "IDno", "used_status", "battery_status", "onoff_status", "lighton_timer"};
            cursor = db.query(
                    "TAGForLight2",
                    cols,
                    null, //selection
                    null, //selectionArgs
                    null, //groupBy
                    null, //having
                    order_by
            );
            cursor.moveToFirst();
            for (int i = 0; i < cursor.getCount(); i++) {
                if(cursor.getString(DB_ID_NO).length() != 0) {
                    customerID = "00000";
                    customerID = customerID.concat(cursor.getString(DB_ID_NO));
                    customerID = customerID.substring(cursor.getString(DB_ID_NO).length(), cursor.getString(DB_ID_NO).length() + 5);
                }else {
                    customerID = "----------";
                }
                sRegisteredTAG = "";
                sRegisteredTAG = sRegisteredTAG.concat(cursor.getString(DB_SERIALNO));
                sRegisteredTAG = sRegisteredTAG.concat("            ");
                sRegisteredTAG = sRegisteredTAG.concat(customerID);
                textviewRegisteredTAG.append(sRegisteredTAG);
                textviewRegisteredTAG.append("\n");
                cursor.moveToNext();
            }
            cursor.close();
        }
        return(cursor.getCount());
    }

    //====================================================
    // Set the TAG serial number corresponding to the ID in "serialArray"
    // Returns the number set in "serialArray"
    //====================================================
    int setSerialNoFromGroup(String sworkID) {
        //5桁のIDを得る
        String sID = "00000";
        sID = sID.concat(sworkID);
        sID = sID.substring(sworkID.length(), sworkID.length() + 5);

        // Set serilno corresponding to the 5-digit ID in "serialArray"
        String selparams = "IDno=?";
        String[] params = {sID};

        int icount = setSelecteItems(selparams, params);
        return icount;
    }

    //====================================================
    // Set the TAG serial number corresponding to uii in "serialArray"
    // Returns the number set in "serialArray"
    //====================================================
    int setSerialNoFromUII(String sworkUII) {
        if ((sworkUII.substring(0, 4).equals("3C00"))) {
            if ((sworkUII.substring(16, 24).equals("1DD60000"))) {
                // Check if there is a 12 digit serialno in the database and set serilno to "serialArray" if there is one
                String selparams = "serialno=?";
                String[] params = {sworkUII.substring(4, 16)};
                int icount = setSelecteGroupItems(selparams, params);
                return icount;
            } else {
                return -1;
            }
        } else {
            return -1;
        }
    }

    //==============================================================================================
    // The record of the specified condition is searched from the database, and if it hits
    // the serial number of the TAG corresponding to "serialArray" is set.
    //==============================================================================================
    int setSelecteItems(String selparams, String[] params) {

        int icount;

        String[] cols = {"serialno", "IDno"};
        try (SQLiteDatabase db = helper.getReadableDatabase();
             Cursor cs = db.query("TAGForLight2", cols, selparams, params, null, null, null, null)) {
            icount = cs.getCount();

            serialtagclear();
            if (icount != 0) {
                // If the ID is in the database, set "serialArray" to the "TAG serial number" corresponding to the ID.
                cs.moveToFirst();
                for (int i = 0; i < cs.getCount(); i++) {
                    serialtagadd(cs.getString(0));
                    cs.moveToNext();
                }
            }
        }
        return icount;
    }

    //==============================================================================================
    // The record of the specified condition is searched from the database, and if it hits
    // the serial number of the TAG corresponding to "serialArray" is set.
    //==============================================================================================
    int setSelecteGroupItems(String selparams, String[] params) {

        int icount;

        String[] cols = {"serialno", "IDno"};
        try (SQLiteDatabase db = helper.getReadableDatabase();
             Cursor cs = db.query("TAGForLight2", cols, selparams, params, null, null, null, null)) {
            icount = cs.getCount();

            serialtagclear();
            if (icount != 0) {
                // If the ID is in the database,
                // set "serialArray" to the "TAG serial number" corresponding to the ID.
                cs.moveToFirst();
                for (int i = 0; i < cs.getCount(); i++) {
                    serialtagadd(cs.getString(1));
                    cs.moveToNext();
                }
            }
        }
        return icount;
    }

    public void onclick_lightTAG(View view) {
        closebarcode();
        NavigationTagActivity.mBarcodeScanner.setDataDelegate(null);
        Intent i = new Intent(this,MainActivity.class);
        finish();
    }

    // Read "serialno" and "ID" from the definition file
    public void onclick_readDefinitionFile(View view) {
        int ireturn;

        // Move focus (turn off IME)
        textviewDummyFocus.requestFocus();

        // Clear registered data display
        textviewRegisteredTAG.setText("");

        ireturn = getFileToListArray();
        if (ireturn != 0) {
            switch (ireturn) {
                case NO_SERIAL_NO:
                    textviewOperationMessage.setText(getString(R.string.TAG_ERROR1));
                    break;
                case SERIAL_NO_LENGTH_ERROR:
                    textviewOperationMessage.setText(getString(R.string.TAG_ERROR2));
                    break;
                case NO_ID_NO:
                    textviewOperationMessage.setText(getString(R.string.ID_ERROE11));
                    break;
                case ID_NO_LENGTH_ERROR:
                    textviewOperationMessage.setText(getString(R.string.ID_ERROE12));
                    break;
                case ID_NO_NOT_NUMERIC:
                    textviewOperationMessage.setText(getString(R.string.ID_ERROE13));
                    break;
                case FILE_NOT_FOUND:
                    textviewOperationMessage.setText(getString(R.string.Definition_file_is_not_found));
                    break;
                case FILE_READ_ERROR:
                    textviewOperationMessage.setText(getString(R.string.Error_of_loading_definition_file));
                    break;
                case FILE_NO_RECORD:
                    textviewOperationMessage.setText(getString(R.string.There_is_no_record_in_definition_file));
                    break;
            }
            return;
        }
        dispAlldefinitionData();
        textviewOperationMessage.setText(getString(R.string.Do_you_register_this_TAG));
        setButtonVisibleConfirm();
        idbUpdateStatus = DB_Register_DefinitionData;
        return;


    }

    // Register "serial no" or "serial no and ID no" of TAG
    public void onclick_registerTAG(View view) {
        String selparams;
        String sIDno;
        int recordCounter;
        supdateserialNo = "";
        supdateIDno = "";

        // Move focus (turn off IME)
        textviewDummyFocus.requestFocus();

        // Clear registered data display
        textviewRegisteredTAG.setText("");

        // Check if "serial no" of TAG is entered
        if (checkserialno() == 1) {
            // Make sure that "serial no" is entered (in case of registration, "serial no" is required)
            textviewOperationMessage.setText(getString(R.string.QR_code_is_not_input));
            return;
        }
        if (checkserialno() == 2) {
            // Make sure that "serial no" is entered (in case of registration, "serial no" is required)
            textviewOperationMessage.setText(getString(R.string.QR_code_is_invalid));
            return;
        }
        supdateserialNo = edittextSerialno.getText().toString();

        // Check if "ID no" is entered (in the case of registration, it is not necessary to enter "ID no"
        if (checkIDno()==1) {
            // Registration of "serial no" only
            selparams = "serialno=?";
            String[] params = {edittextSerialno.getText().toString()};
            recordCounter = setSelecteItems(selparams, params, DB_ID_NO);
            if (recordCounter != 0) {
                display1item(edittextSerialno.getText().toString(), serialArray.get(0));
                textviewOperationMessage.setText(getString(R.string.This_QR_code_has_already_been_registered));
                return;
            } else {
                textviewRegisteredTAG.setText("");
                textviewOperationMessage.setText(getString(R.string.Do_you_register_this_TAG));
                setButtonVisibleConfirm();
                idbUpdateStatus = DB_Register_Newserialno;
                return;
            }
        }
        if(checkIDno()==2) {
            textviewOperationMessage.setText(getString(R.string.ID_is_invalid));
            return;
        }
        if(checkIDno()==3) {
            textviewOperationMessage.setText(getString(R.string.ID_is_invalid));
            return;
        }
        supdateIDno= edittextIDno.getText().toString();
        supdateIDno = ("00000" + supdateIDno).substring(supdateIDno.length(), supdateIDno.length() + 5);
        // Register "serial no" and "ID"
        selparams = "serialno=?";
        String[] params = {supdateserialNo};
        recordCounter = setSelecteItems(selparams, params, DB_ID_NO);
        // Check if "serial no" is registered
        if (recordCounter == 0) {
            // If "serial no" is not registered
            textviewOperationMessage.setText(getString(R.string.Do_you_register_this_QR_code_and_ID_newly));
            setButtonVisibleConfirm();
            idbUpdateStatus = DB_Register_NewserialnoAndNewIDno;
            return;
        } else {
            // "Serial no" is registered
            sIDno = edittextIDno.getText().toString();
            if (serialArray.get(0).equals("")) {
                // When "IDno" is not registered in the specified "serialno" that is registered
                display1item(edittextSerialno.getText().toString(), "");
                textviewOperationMessage.setText(getString(R.string.Do_you_register_specific_ID_to_this_QR_code));
                setButtonVisibleConfirm();
                idbUpdateStatus = DB_Register_SameserialnoAndNewIDno;
                return;
            }
            if (serialArray.get(0).equals(supdateIDno)) {
                // When the "IDno" of the specified specified "serialno" registered is the same as the entered "IDno"
                display1item(edittextSerialno.getText().toString(), supdateIDno);
                textviewOperationMessage.setText(getString(R.string.This_QR_code_and_ID_have_already_been_registered_Do_you_register_them_again));
                setButtonVisibleConfirm();
                idbUpdateStatus = DB_Register_SameserialnoAndSameIDno;
                return;
            } else {
                // When the "IDno" of the specified "serialno" registered is different from the entered "IDno"
                display1item(edittextSerialno.getText().toString(), serialArray.get(0));
                textviewOperationMessage.setText(getString(R.string.This_QR_code_is_registered_with_another_ID_Do_you_renew_its_registration));
                setButtonVisibleConfirm();
                idbUpdateStatus = DB_Register_SameserialnoAndUpdateIDno;
                return;
            }
        }
    }

    // Unregister "IDno" associated with "serialno"
    public void onclick_releaseTAG(View view) {
        String selparams;
        String sIDno;
        int recordCounter;
        int ireturn;

        // Move focus (turn off IME)
        textviewDummyFocus.requestFocus();

        // Clear registered data display
        textviewRegisteredTAG.setText("");

        // Check if "serial no" of TAG is entered
        ireturn = checkserialno();
        if (ireturn == 1) {
            // Make sure that "serialno" is entered
            // (in case of deletion of registration, "serialno" is required)
            supdateserialNo = "";
        }
        if (ireturn == 2) {
            // Check if "serial no" is entered
            // (in case of deletion of registration, it is mandatory to enter the registered "serial no")
            textviewOperationMessage.setText(getString(R.string.QR_code_is_invalid));
            return;
        }
        if(ireturn == 0) {
            supdateserialNo = edittextSerialno.getText().toString();
            selparams = "serialno=?";
            String[] params = {edittextSerialno.getText().toString()};
            recordCounter = setSelecteItems(selparams, params, DB_ID_NO);
            // Check if "serial no" is registered
            if (recordCounter == 0) {
                // When "serial no" is not registered
                textviewOperationMessage.setText(getString(R.string.QR_code_is_not_registered));
                return;
            } else {
                // When "serial no" is registered
                supdateIDno = serialArray.get(0);
            }
        }
        // Check if "ID no" is entered (in the case of registration, it is not necessary to enter "ID no"
        ireturn = checkIDno();
        if (ireturn==1) {
            if(supdateserialNo.equals("")) {
                // When "ID no" is not entered and "serial no" is not entered
                textviewOperationMessage.setText(getString(R.string.ID_is_not_input));
                return;
            }
        }
        if(ireturn==2) {
            textviewOperationMessage.setText(getString(R.string.ID_is_invalid));
            return;
        }
        if(ireturn==3) {
            textviewOperationMessage.setText(getString(R.string.ID_is_invalid));
            return;
        }
        if(ireturn==0) {
            supdateIDno = edittextIDno.getText().toString();
            supdateIDno = ("00000" + supdateIDno).substring(supdateIDno.length(), supdateIDno.length() + 5);
        }
        if(supdateserialNo.equals("")){
            selparams = "IDno=?";
            String[] params1 = {supdateIDno};
            recordCounter = setSelecteItems(selparams, params1, DB_SERIALNO);
        }else {
            if(supdateIDno.equals("")) {
                selparams = "serialno=?";
                String[] params1 = {supdateserialNo};
                recordCounter = setSelecteItems(selparams, params1, DB_SERIALNO);
            }else {
                selparams = "serialno=? and IDno=?";
                String[] params1 = {edittextSerialno.getText().toString(), supdateIDno};
                recordCounter = setSelecteItems(selparams, params1, DB_SERIALNO);
            }
        }
        // Check if the entered "serial no" and "ID no" records are registered in the database
        if (recordCounter == 0) {
            // When "serial no" is not registered
            textviewOperationMessage.setText(getString(R.string.QR_code_and_ID_are_not_registered));
            return;
        } else {
            if (supdateserialNo.equals("")) {
                displayallitemofIDno(supdateIDno);
                idbUpdateStatus = DB_Release_AllserialnoWithIDno;
                textviewOperationMessage.setText(getString(R.string.Do_you_cancel_specified_ID));
            } else {
                display1item(edittextSerialno.getText().toString(), supdateIDno);
                if (supdateIDno.equals("")) {
                    idbUpdateStatus = DB_Release_serialno;
                    textviewOperationMessage.setText(getString(R.string.Do_you_cancel_specified_TAG));
                } else {
                    idbUpdateStatus = DB_Release_serialnoAndIDno;
                    textviewOperationMessage.setText(getString(R.string.Do_you_cancel_registration_for_specified_TAG_and_ID));
                }
            }
            setButtonVisibleConfirm();
            return;
        }
    }
    public void onclick_deleteAllTAG(View view) {
        int iTAGQty;

        // Display all registered TAGs.
        bepcup = true;
        bIDup = true;
        iTAGQty = displayalltag(1);
        if (iTAGQty == 0) {
            textviewOperationMessage.setText(getString(R.string.QR_code_is_not_registered));
        } else {
            edittextIDno.setText("");
            edittextSerialno.setText("");
            textviewOperationMessage.setText(getString(R.string.Do_you_want_to_delete_all_of_the_TAG_information));
            setButtonVisibleConfirm();
            idbUpdateStatus = DB_Delete_AllTag;
        }
        return;
    }
    public void onclick_registerOK(View view) {
        switch (idbUpdateStatus) {
            case DB_Register_Newserialno:
                registerserialnoAndIDno(supdateserialNo, "");
                break;
            case DB_Register_NewserialnoAndNewIDno:
                registerserialnoAndIDno(supdateserialNo, supdateIDno);
                break;
            case DB_Register_SameserialnoAndNewIDno:
                registerserialnoAndIDno(supdateserialNo, supdateIDno);
                break;
            case DB_Register_SameserialnoAndSameIDno:
                registerserialnoAndIDno(supdateserialNo, supdateIDno);
                break;
            case DB_Register_SameserialnoAndUpdateIDno:
                registerserialnoAndIDno(supdateserialNo, supdateIDno);
                break;
            case DB_Release_serialnoAndIDno:
                releaseserialnoAndIDno(supdateserialNo, supdateIDno);
                supdateIDno = "";
                break;
            case DB_Release_AllserialnoWithIDno:
                releaseAllserialnoWithIDno(supdateIDno);
                break;
            case DB_Release_serialno:
                releaseserialno(supdateserialNo);
                break;
            case DB_Register_DefinitionData:
                registerdefinitionfile();
                break;
            case DB_Delete_AllTag:
                deleteAllTag();
                break;
        }
        edittextSerialno.setText("");
        edittextIDno.setText("");
        if(idbUpdateStatus==DB_Register_DefinitionData){
            dispAlldefinitionData();
        }else if(idbUpdateStatus == DB_Delete_AllTag) {
            bepcup = true;
            bIDup = true;
            displayalltag(1);
        }else if(idbUpdateStatus == DB_Release_AllserialnoWithIDno){
            displayallitemofIDno("");
        }else            {
            display1item(supdateserialNo, supdateIDno);
        }
        textviewOperationMessage.setText(getString(R.string.Please_scan_QR_code_on_TAG_or_input_ID_manually));
        setButtonVisibleNextInput();
        edittextSerialno.requestFocus();

    }

    public void onclick__registerNG(View view) {
        edittextSerialno.setText("");
        edittextIDno.setText("");
        textviewRegisteredTAG.setText("");
        textviewOperationMessage.setText(getString(R.string.Please_scan_QR_code_on_TAG_or_input_ID_manually));
        setButtonVisibleNextInput();
        edittextSerialno.requestFocus();

    }

    //=============================
    // Operation of "serialArray"
    //=============================
    // Clear [serialArray]
    private void serialtagclear() {
        serialArray.clear();
    }

    // Add [serialArray]
    private void serialtagadd(String sserialno) {
        serialArray.add(sserialno);
    }
    //==============================================================================================
    // The record of the specified condition is searched from the database, and when it hits,
    // the information of the selected item is set in "serialArray".
    //==============================================================================================
    private int setSelecteItems(String selparams, String[] params, int itemno) {
        int icount;

        String[] cols = {"serialno", "IDno", "used_status", "battery_status", "onoff_status", "lighton_timer"};
        try (SQLiteDatabase db = helper.getReadableDatabase();
             Cursor cs = db.query("TAGForLight2", cols, selparams, params, null, null, null, null)) {
            icount = cs.getCount();

            serialtagclear();
            if (icount != 0) {
                // If the ID is in the database, set "serialArray" to the "TAG serial number" corresponding to the ID.
                cs.moveToFirst();
                for (int i = 0; i < cs.getCount(); i++) {
                    serialtagadd(cs.getString(itemno));
                    cs.moveToNext();
                }
            }
        }
        return icount;
    }
    //==============================================================================================
    // Add / update the specified "serial no" and "ID no" records
    //==============================================================================================
    private void registerserialnoAndIDno(String sserialno, String sIDno) {
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            if (sIDno.equals("")) {
                ContentValues cv = new ContentValues();
                cv.put("serialno",sserialno);
                cv.put("IDno", "");
                cv.put("used_status", String.valueOf(DB_TAG_NOTUSED));
                cv.put("battery_status", String.valueOf(DB_TAG_BATTERY_FULL));
                cv.put("onoff_status", String.valueOf(DB_TAG_LIGHT_OFF));
                cv.put("lighton_timer", String.valueOf(DB_TAG_LIGHT_ON_EXPIRE));
                db.insertWithOnConflict("TAGForLight2", null,cv,SQLiteDatabase.CONFLICT_REPLACE);
            } else {
                ContentValues cv = new ContentValues();
                cv.put("serialno",sserialno);
                cv.put("IDno", sIDno);
                cv.put("used_status", String.valueOf(DB_TAG_NOTUSED));
                cv.put("battery_status", String.valueOf(DB_TAG_BATTERY_FULL));
                cv.put("onoff_status", String.valueOf(DB_TAG_LIGHT_OFF));
                cv.put("lighton_timer", String.valueOf(DB_TAG_LIGHT_ON_EXPIRE));
                String[] params = {sserialno};
                db.insertWithOnConflict("TAGForLight2", null,cv,SQLiteDatabase.CONFLICT_REPLACE);
            }
        }
    }

    //==============================================================================================
    // Delete the specified "serialno" and "IDno" records
    // (actually, clear the "IDno" information of the specified "serialno")
    //==============================================================================================
    private void releaseserialnoAndIDno(String sserialno, String sIDno) {
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            ContentValues cv = new ContentValues();
            cv.put("IDno", "");
            cv.put("used_status", String.valueOf(DB_TAG_NOTUSED));
            cv.put("battery_status", String.valueOf(DB_TAG_BATTERY_FULL));
            cv.put("onoff_status", String.valueOf(DB_TAG_LIGHT_OFF));
            cv.put("lighton_timer", String.valueOf(DB_TAG_LIGHT_ON_EXPIRE));
            String[] params = {sserialno, sIDno};
            db.update("TAGForLight2", cv, "serialno=? and IDno=?", params);
        }
    }

    //==============================================================================================
    // Delete the record of the specified "IDno"
    // (actually, clear the specified "IDno" information)
    //==============================================================================================
    private void releaseAllserialnoWithIDno(String sIDno){

        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            for (int i = 0; i < serialArray.size(); i++) {
                ContentValues cv = new ContentValues();
                cv.put("IDno", "");
                cv.put("used_status", String.valueOf(DB_TAG_NOTUSED));
                cv.put("battery_status", String.valueOf(DB_TAG_BATTERY_FULL));
                cv.put("onoff_status", String.valueOf(DB_TAG_LIGHT_OFF));
                cv.put("lighton_timer", String.valueOf(DB_TAG_LIGHT_ON_EXPIRE));
                String[] params = {serialArray.get(i)};
                db.update("TAGForLight2", cv, "serialno=?", params);
            }
        }
    }

    //==============================================================================================
    // Delete the database record of the specified "serialno"
    //==============================================================================================
    private void releaseserialno(String serialNo){
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            String[] params = {serialNo};
            db.delete("TAGForLight2", "serialno=?", params);
        }
    }

    //==============================================================================================
    // Register the definition file data in the database
    //==============================================================================================
    private void registerdefinitionfile(){
        String sline;
        String sserialno;
        String sIDno;

        textviewRegisteredTAG.setText("");

        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            ContentValues cv = new ContentValues();
            for (int i = 0; i < lightTAG_DEF_ARRAY.size(); i++) {
                sline = lightTAG_DEF_ARRAY.get(i);
                sserialno = getString(1, sline);
                sIDno = getString(2, sline);

                cv.put("serialno",sserialno);
                cv.put("IDno", sIDno);
                cv.put("used_status", String.valueOf(DB_TAG_NOTUSED));
                cv.put("battery_status", String.valueOf(DB_TAG_BATTERY_FULL));
                cv.put("onoff_status", String.valueOf(DB_TAG_LIGHT_OFF));
                cv.put("lighton_timer", String.valueOf(DB_TAG_LIGHT_ON_EXPIRE));
                db.insertWithOnConflict("TAGForLight2", null,cv,SQLiteDatabase.CONFLICT_REPLACE);
            }
        }
    }

    //=========================================================================================
    // Delete all records in the database
    //=========================================================================================
    private void deleteAllTag(){
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            db.delete("TAGForLight2", null, null);
        }
    }

    //=========================================================================================
    // Display-related processing
    //=========================================================================================
    // Display the specified "serial no" and "ID no"
    private void display1item(String serialno, String IDno) {
        String sRegisteredTAG = "";
        if (serialno.equals("")) {
            sRegisteredTAG = sRegisteredTAG.concat("----------------------");
        } else {
            sRegisteredTAG = sRegisteredTAG.concat(serialno);
        }
        sRegisteredTAG = sRegisteredTAG.concat("            ");
        if (IDno.equals("")) {
            sRegisteredTAG = sRegisteredTAG.concat("----------");
        } else {
            sRegisteredTAG = sRegisteredTAG.concat(("00000" + IDno).substring(IDno.length(), IDno.length() + 5));
        }
        textviewRegisteredTAG.setText(sRegisteredTAG);
    }

    // Display all records with the specified ID no
    private void displayallitemofIDno(String sIDno) {
        textviewRegisteredTAG.setText("");
        for (int i = 0; i < serialArray.size(); i++) {
            if (sIDno !=""){
                textviewRegisteredTAG.append(serialArray.get(i) + "            " + sIDno + '\n');
            }else{
                textviewRegisteredTAG.append(serialArray.get(i) + "            " + "----------" + '\n');
            }
        }
    }

    private void display1TAGnumber(String sTAGnumber){
        String sRegisteredTAG = "";

        if(serialArray.size() != 0) {
            sRegisteredTAG = sTAGnumber;
            sRegisteredTAG = sRegisteredTAG.concat("            ");
            if (serialArray.get(0).equals("")) {
                sRegisteredTAG = sRegisteredTAG.concat("----------");
            } else {
                sRegisteredTAG = sRegisteredTAG.concat(serialArray.get(0));
            }
            textviewRegisteredTAG.setText(sRegisteredTAG);
        }
    }

    private void displayAllGroupID(String sGroupID){
        String sGroupIDdisplay = "";

        sGroupIDdisplay = ("00000" + sGroupID).substring(sGroupID.length(), sGroupID.length() + 5);

        for (int i = 0; i < serialArray.size(); i++) {
            textviewRegisteredTAG.append(serialArray.get(i) + "            " + sGroupIDdisplay);
            if (i != (serialArray.size() - 1)){
                textviewRegisteredTAG.append("\n");
            }
        }
    }

    // Display the data registered in lightTAG_DEF_ARRAY
    private void dispAlldefinitionData(){
        String sline;
        String sserialno;
        String sIDno;

        textviewRegisteredTAG.setText("");
        for(int i = 0;i<lightTAG_DEF_ARRAY.size();i++){
            sline = lightTAG_DEF_ARRAY.get(i);
            sserialno = getString(1,sline);
            sIDno = getString(2,sline);
            if(sIDno.equals("")) {
                sIDno = "----------";
            }
            textviewRegisteredTAG.append(sserialno + "            " + sIDno + '\n');
        }
    }

    //=================================
    // Open Barcode
    //=================================
    // Open Barcode
    private int openbarcode() {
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
    //=================================
    // Close barcode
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

    //=====================================================================
    // Check the entered QR code. (Result 1: serialno, 2: IDno, 3: invalid)
    //=====================================================================
    int check_QRcode(String snumber){
        int itype = 3;
        if (snumber.length() == 24) {
            if ((snumber.substring(0, 4).equals("3C00"))) {
                if ((snumber.substring(16, 24).equals("1DD60000"))) {
                    itype = 1;
                }
            }
        }else{
            if ((snumber.length() > 0)&& (snumber.length() <= 5)) {
                if(("00000" + snumber).substring(snumber.length(),snumber.length()+5).equals("00000")) {
                }else{
                    itype = 2;
                }
            }
        }
        return itype;
    }

    //========================================
    // Check the entered "serial no" and "ID no"
    //========================================
    // serialno
    private int checkserialno() {
        if (edittextSerialno.getText().length() == 0) {
            return 1;
        }
        if (edittextSerialno.getText().length() != 12) {
            return 2;
        }

        return 0;
    }
    // ID
    private int checkIDno() {
        if (edittextIDno.getText().length() == 0) {
            return 1;
        }
        if (edittextIDno.getText().length() > 5) {
            return 2;
        }
        for (int i = 0; i < edittextIDno.getText().length(); i++) {
            char testc = edittextIDno.getText().charAt(i);
            if ((edittextIDno.getText().charAt(i) < '0') || (edittextIDno.getText().charAt(i) > '9')) {
                return 3;
            }
        }
        for (int i = 0; i < edittextIDno.getText().length(); i++) {
            char testc = edittextIDno.getText().charAt(i);
            if (edittextIDno.getText().charAt(i) != '0') {
                break;
            }
            if(i==edittextIDno.getText().length()-1){
                return 3;
            }
        }
        return 0;
    }

    //====================================================
    // Read "serialno" and "IDno" correspondence table and register in database
    //====================================================
    public int getFileToListArray() {
        int error_code;
        FileReader fileReader = null;
        BufferedReader bufferReader = null;
        String lightTAG_DefFile = "";
        String sline = null;
        int ireturn = 0;

        // File name of definition file of "serial no" and "ID no"
        lightTAG_DefFile = getAppStorageDirPath(getApplicationContext()) + SERIALNO_IDNO_FILE_NAME;
        if(lightTAG_DefFile == null){
            return FILE_NOT_FOUND;
        }

        // Open the file in read mode. FileNotFoundException is thrown if the file does not exist.
        try {
            fileReader = new FileReader(lightTAG_DefFile);
        } catch (FileNotFoundException e) {
            e.printStackTrace();
            return FILE_NOT_FOUND;
        }

        // Initialize the Array that stores each read row
        lightTAG_DEF_ARRAY.clear();

        // Create an object for BufferedReader, a convenient class for reading files.
        bufferReader = new BufferedReader(fileReader);
        do {
            // Read one line
            try {
                sline = bufferReader.readLine();
            } catch (IOException e) {
                e.printStackTrace();
                try {
                    bufferReader.close();
                } catch (IOException ex) {
                    ex.printStackTrace();
                }
                ireturn = FILE_READ_ERROR;
                break;
            }
            // Check if you have finished reading to the end
            if (sline != null) {
                // If it is not blank, check "serial no" and "ID no"
                if (!sline.equals("")) {
                    ireturn = checkline(sline);
                    if (ireturn != 0) {
                        break;
                    } else {
                        lightTAG_DEF_ARRAY.add(sline);
                    }
                }
            }else {
                ireturn = 0;
            }
        }while(sline!=null);

        try {
            bufferReader.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        if(lightTAG_DEF_ARRAY.isEmpty()){
            ireturn = FILE_NO_RECORD;
        }
        return ireturn;
    }

    // Ask for a folder to save the definition file. If it doesn't exist, create it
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

    int checkline(String line){
        String serialno;
        String IDno;

        // Extract "serial no"
        serialno = getString(1,line);
        if(serialno.equals("")){
            return NO_SERIAL_NO;
        }
        if(serialno.length()!=12){
            return SERIAL_NO_LENGTH_ERROR;
        }

        // IDno check
        IDno = getString(2,line);
        if(IDno.length()>5){
            return ID_NO_LENGTH_ERROR;
        }
        for(int i=0;i<IDno.length();i++){
            if((IDno.charAt(i)<'0') ||(IDno.charAt(i)>'9')){
                return ID_NO_NOT_NUMERIC;
            }
        }
        return 0;
    }
    private String getString(int number,String line){
        String string1="";
        String string2="";
        for(int i=0,j=0,space=1; i<line.length();++i){
            if ((line.charAt(i) == ' ')||(line.charAt(i) =='\t')||(line.charAt(i) =='　')){
                space=1;
            }else{
                if(space == 1){
                    j++;
                    space = 0;
                }
                if(j==1){
                    if(i == (line.length() -1)){
                        string1=string1.concat(line.substring(i));
                    }else {
                        string1 = string1.concat(line.substring(i, i + 1));
                    }
                }
                if(j==2){
                    if(i == (line.length() -1)){
                        string2=string2.concat(line.substring(i));
                    }else {
                        string2 = string2.concat(line.substring(i, i + 1));
                    }
                }
            }
        }
        if(number == 1){
            return string1;
        }
        if(number ==2) {
            if (string2.equals("")) {
                return ("");
            } else {
                string2 = ("00000" + string2).substring(string2.length(), string2.length() + 5);
                return string2;
            }
        }
        return("");
    }

    //=============================
    //  Setting button
    //=============================
    // After app start (Reading tag)
    private void setButtonVisibleInit() {
        buttonLightTAG.setVisibility(View.VISIBLE);
        buttonHideLightTAG.setVisibility(View.INVISIBLE);

        buttonReadDefinitionFile.setVisibility(View.VISIBLE);
        buttonHideReadDefinitionFile.setVisibility(View.INVISIBLE);

        buttonRegisterTAGbyID.setVisibility(View.VISIBLE);
        buttonReleaseTAGbyID.setVisibility(View.VISIBLE);
        buttonDeleteAllTAG.setVisibility(View.VISIBLE);
        buttonRegister_OK.setVisibility(View.INVISIBLE);
        buttonRegister_NG.setVisibility(View.INVISIBLE);

        buttonHideRegisterTAGbyID.setVisibility(View.INVISIBLE);
        buttonHideReleaseTAGbyID.setVisibility(View.INVISIBLE);
        buttonHideDeleteAllTAG.setVisibility(View.INVISIBLE);
        buttonHideRegister_OK.setVisibility(View.INVISIBLE);
        buttonHideRegister_NG.setVisibility(View.INVISIBLE);
    }
    // Confirmation of registration and cancellation
    private void setButtonVisibleConfirm() {
        buttonLightTAG.setVisibility(View.INVISIBLE);
        buttonHideLightTAG.setVisibility(View.VISIBLE);

        buttonReadDefinitionFile.setVisibility(View.INVISIBLE);
        buttonHideReadDefinitionFile.setVisibility(View.VISIBLE);

        buttonRegisterTAGbyID.setVisibility(View.INVISIBLE);
        buttonReleaseTAGbyID.setVisibility(View.INVISIBLE);
        buttonDeleteAllTAG.setVisibility(View.INVISIBLE);
        buttonRegister_OK.setVisibility(View.VISIBLE);
        buttonRegister_NG.setVisibility(View.VISIBLE);

        buttonHideRegisterTAGbyID.setVisibility(View.INVISIBLE);
        buttonHideReleaseTAGbyID.setVisibility(View.INVISIBLE);
        buttonHideDeleteAllTAG.setVisibility(View.INVISIBLE);
        buttonHideRegister_OK.setVisibility(View.INVISIBLE);
        buttonHideRegister_NG.setVisibility(View.INVISIBLE);
    }
    private void setButtonVisibleNextInput() {
        buttonLightTAG.setVisibility(View.VISIBLE);
        buttonHideLightTAG.setVisibility(View.INVISIBLE);

        buttonReadDefinitionFile.setVisibility(View.VISIBLE);
        buttonHideReadDefinitionFile.setVisibility(View.INVISIBLE);

        buttonRegisterTAGbyID.setVisibility(View.VISIBLE);
        buttonReleaseTAGbyID.setVisibility(View.VISIBLE);
        buttonDeleteAllTAG.setVisibility(View.VISIBLE);
        buttonRegister_OK.setVisibility(View.INVISIBLE);
        buttonRegister_NG.setVisibility(View.INVISIBLE);

        buttonHideRegisterTAGbyID.setVisibility(View.INVISIBLE);
        buttonHideReleaseTAGbyID.setVisibility(View.INVISIBLE);
        buttonHideDeleteAllTAG.setVisibility(View.INVISIBLE);
        buttonHideRegister_OK.setVisibility(View.INVISIBLE);
        buttonHideRegister_NG.setVisibility(View.INVISIBLE);
    }
}
