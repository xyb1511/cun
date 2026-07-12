package com.YunLuo.AIassistant;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

public class ChatDatabaseHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "chat_history.db";
    private static final int DB_VERSION = 2;
    private static final String TABLE_NAME = "messages";
    private static final String COL_ID = "id";
    private static final String COL_ROLE = "role";
    private static final String COL_CONTENT = "content";
    private static final String COL_THINKING = "thinking";
    private static final String COL_TIMESTAMP = "timestamp";

    public ChatDatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String createTable = "CREATE TABLE " + TABLE_NAME + " (" +
                COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_ROLE + " TEXT NOT NULL, " +
                COL_CONTENT + " TEXT NOT NULL, " +
                COL_THINKING + " TEXT DEFAULT '', " +
                COL_TIMESTAMP + " LONG NOT NULL)";
        db.execSQL(createTable);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE " + TABLE_NAME + " ADD COLUMN " + COL_THINKING + " TEXT DEFAULT ''");
        }
    }

    public void insertMessage(String role, String content) {
        insertMessage(role, content, "");
    }

    public void insertMessage(String role, String content, String thinking) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_ROLE, role);
        values.put(COL_CONTENT, content);
        values.put(COL_THINKING, thinking);
        values.put(COL_TIMESTAMP, System.currentTimeMillis());
        db.insert(TABLE_NAME, null, values);
        db.close();
    }

    public List<ChatRecord> getAllMessages() {
        List<ChatRecord> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(TABLE_NAME, null, null, null, null, null, COL_TIMESTAMP + " ASC");
        while (cursor.moveToNext()) {
            int id = cursor.getInt(cursor.getColumnIndex(COL_ID));
            String role = cursor.getString(cursor.getColumnIndex(COL_ROLE));
            String content = cursor.getString(cursor.getColumnIndex(COL_CONTENT));
            String thinking = cursor.getString(cursor.getColumnIndex(COL_THINKING));
            if (thinking == null) thinking = "";
            long ts = cursor.getLong(cursor.getColumnIndex(COL_TIMESTAMP));
            list.add(new ChatRecord(id, role, content, thinking, ts));
        }
        cursor.close();
        db.close();
        return list;
    }

    public void clearAllMessages() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_NAME, null, null);
        db.close();
    }
}