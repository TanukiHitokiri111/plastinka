package ru.tanukihitokiri.plastinka.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.provider.MediaStore

class MediaLibrary(private val context: Context) {
    // Call on a background thread. The transaction preserves the old library on failure.
    fun scan(): Int {
        val columns = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.SIZE, MediaStore.Audio.Media.DATE_ADDED, MediaStore.Audio.Media.ALBUM_ID)
        val cursor = context.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, columns, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, null) ?: error("MediaStore недоступен")
        LibraryDb(context).use { helper ->
            val db = helper.writableDatabase
            db.beginTransaction()
            try {
                db.execSQL("CREATE TEMP TABLE scanned_ids (media_id INTEGER PRIMARY KEY)")
                var count = 0
                cursor.use { c ->
                    while (c.moveToNext()) {
                        val values = ContentValues().apply {
                            put("media_id", c.getLong(0)); put("title", c.getString(1)); put("artist", c.getString(2)); put("album", c.getString(3)); put("duration_ms", c.getLong(4)); put("path", c.getString(5)); put("size", c.getLong(6)); put("added_at", c.getLong(7)); if (c.isNull(8)) putNull("album_id") else put("album_id", c.getLong(8))
                        }
                        db.insertWithOnConflict("track", null, values, SQLiteDatabase.CONFLICT_REPLACE).also { check(it != -1L) }
                        db.execSQL("INSERT INTO scanned_ids VALUES (?)", arrayOf(c.getLong(0)))
                        count++
                    }
                }
                db.execSQL("DELETE FROM track WHERE media_id NOT IN (SELECT media_id FROM scanned_ids)")
                db.execSQL("DROP TABLE scanned_ids")
                db.setTransactionSuccessful()
                return count
            } finally { db.endTransaction() }
        }
    }

    fun setFavorite(id: Long, value: Boolean) = LibraryDb(context).use { h -> h.writableDatabase.execSQL(if (value) "INSERT OR IGNORE INTO favorite(track_id) VALUES (?)" else "DELETE FROM favorite WHERE track_id = ?", arrayOf(id)) }

    fun isFavorite(id: Long): Boolean = LibraryDb(context).use { h -> h.readableDatabase.rawQuery("SELECT 1 FROM favorite WHERE track_id=?", arrayOf(id.toString())).use { it.moveToFirst() } }

    fun load(): List<Track> = LibraryDb(context).use { helper ->
        helper.readableDatabase.query("track", arrayOf("media_id", "title", "artist", "duration_ms", "album_id", "path", "EXISTS(SELECT 1 FROM favorite WHERE track_id=media_id) AS favorite"), null, null, null, null, "title COLLATE NOCASE ASC").use { c ->
            buildList { while (c.moveToNext()) add(Track(c.getLong(0), c.getString(1) ?: "Без названия", c.getString(2) ?: "Неизвестный исполнитель", c.getLong(3), if (c.isNull(4)) null else c.getLong(4), c.getString(5), c.getInt(6) != 0)) }
        }
    }
}
