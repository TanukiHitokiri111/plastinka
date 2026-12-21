package ru.tanukihitokiri.plastinka.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class LibraryDb(context: Context) : SQLiteOpenHelper(context.applicationContext, "plastinka.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE track (_id INTEGER PRIMARY KEY AUTOINCREMENT, media_id INTEGER UNIQUE, title TEXT, artist TEXT, album TEXT, duration_ms INTEGER, path TEXT, size INTEGER, added_at INTEGER, album_id INTEGER)""")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE track ADD COLUMN album_id INTEGER")
    }
}

data class Track(val mediaId: Long, val title: String, val artist: String, val durationMs: Long, val albumId: Long? = null, val path: String? = null)
