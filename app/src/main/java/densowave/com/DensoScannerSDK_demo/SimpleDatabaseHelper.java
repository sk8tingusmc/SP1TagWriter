package densowave.com.DensoScannerSDK_demo;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class SimpleDatabaseHelper extends SQLiteOpenHelper {
    static final private String DBNAME = "TAGForLight2.sqlite";
    static final private int VERSION = 11;

    SimpleDatabaseHelper(Context context) {
        super(context, DBNAME, null, VERSION);

    }

    @Override
    public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // Creating data for testing
        db.execSQL("CREATE TABLE TAGForLight2 (" + "serialno TEXT PRIMARY KEY, IDno TEXT, used_status INTEGER, battery_status INTEGER, onoff_status INTEGER,lighton_timer INTEGER,update_status INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS TAGForLight2");
        onCreate(db);
    }
}
