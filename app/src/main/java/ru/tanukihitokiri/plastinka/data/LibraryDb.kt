package ru.tanukihitokiri.plastinka.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class LibraryDb(context: Context) : SQLiteOpenHelper(context.applicationContext, "plastinka.db", null, 3) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE track (_id INTEGER PRIMARY KEY AUTOINCREMENT, media_id INTEGER UNIQUE, title TEXT, artist TEXT, album TEXT, duration_ms INTEGER, path TEXT, size INTEGER, added_at INTEGER, album_id INTEGER)""")
        db.execSQL("CREATE TABLE favorite (track_id INTEGER PRIMARY KEY)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE track ADD COLUMN album_id INTEGER")
        if (oldVersion < 3) db.execSQL("CREATE TABLE favorite (track_id INTEGER PRIMARY KEY)")
    }
}

data class Track(val mediaId: Long, val title: String, val artist: String, val durationMs: Long, val albumId: Long? = null, val path: String? = null, val favorite: Boolean = false, val url: String? = null)
