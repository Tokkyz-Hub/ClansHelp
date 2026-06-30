package com.example.clanshelp

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class ClansHelpDbHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE snapshot (tag TEXT PRIMARY KEY, name TEXT)")
        db.execSQL("CREATE TABLE logs (id INTEGER PRIMARY KEY AUTOINCREMENT, tag TEXT, name TEXT, action TEXT, timestamp LONG)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS snapshot")
        db.execSQL("DROP TABLE IF EXISTS logs")
        onCreate(db)
    }

    fun getOldSnapshot(): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT tag, name FROM snapshot", null)
        while (cursor.moveToNext()) {
            map[cursor.getString(0)] = cursor.getString(1)
        }
        cursor.close()
        return map
    }

    fun updateSnapshot(newMembers: Map<String, String>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL("DELETE FROM snapshot")
            for ((tag, name) in newMembers) {
                val values = ContentValues().apply {
                    put("tag", tag)
                    put("name", name)
                }
                db.insert("snapshot", null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun logChange(tag: String, name: String, action: String) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("tag", tag)
            put("name", name)
            put("action", action)
            put("timestamp", System.currentTimeMillis())
        }
        db.insert("logs", null, values)
    }

    fun getAllLogs(): List<String> {
        val list = mutableListOf<String>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT name, action, timestamp FROM logs ORDER BY timestamp DESC", null)
        while (cursor.moveToNext()) {
            val name = cursor.getString(0)
            val action = cursor.getString(1)
            val actText = if (action == "JOIN") "è entrato nel clan" else "ha lasciato il clan"
            list.add("[$name] $actText")
        }
        cursor.close()
        return list
    }

    companion object {
        const val DATABASE_VERSION = 1
        const val DATABASE_NAME = "ClansHelp.db"
    }
}
