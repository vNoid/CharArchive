package com.example.chararchive

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import java.io.File

const val MAX_IMAGES = 5
private const val MAX_IMAGE_BYTES = 5L * 1024 * 1024

data class Section(val id: Long, val title: String, val description: String, val count: Int, val cover: File?)
data class Person(val id: Long, val sectionId: Long, val name: String, val description: String, val cover: File?)
data class Picture(val id: Long, val file: File)
class Repo(private val context: Context) : SQLiteOpenHelper(context, "char_archive.db", null, 2) {

    private val imageDir = File(context.filesDir, "images").apply { mkdirs() }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE sections(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, description TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE TABLE characters(id INTEGER PRIMARY KEY AUTOINCREMENT, section_id INTEGER NOT NULL, name TEXT NOT NULL, description TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE TABLE images(id INTEGER PRIMARY KEY AUTOINCREMENT, owner_type TEXT NOT NULL, owner_id INTEGER NOT NULL, file TEXT NOT NULL)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL(
                "DELETE FROM sections WHERE id = 1 AND title = 'Unlisted' AND description = '' " +
                    "AND NOT EXISTS (SELECT 1 FROM characters WHERE section_id = 1) " +
                    "AND NOT EXISTS (SELECT 1 FROM images WHERE owner_type = 'section' AND owner_id = 1)",
            )
        }
    }

    private fun <T> query(sql: String, vararg args: Any, map: (Cursor) -> T): List<T> =
        readableDatabase.rawQuery(sql, args.map { it.toString() }.toTypedArray()).use { c ->
            buildList { while (c.moveToNext()) add(map(c)) }
        }

    private fun Cursor.file(index: Int): File? = if (isNull(index)) null else File(imageDir, getString(index))

    private fun cover(type: String, owner: String) =
        "(SELECT file FROM images WHERE owner_type = '$type' AND owner_id = $owner ORDER BY id LIMIT 1)"

    fun sections(): List<Section> = query(
        "SELECT s.id, s.title, s.description, " +
            "(SELECT COUNT(*) FROM characters c WHERE c.section_id = s.id), " +
            cover("section", "s.id") + " FROM sections s ORDER BY s.id",
    ) { Section(it.getLong(0), it.getString(1), it.getString(2), it.getInt(3), it.file(4)) }

    fun section(id: Long): Section? = sections().find { it.id == id }

    fun characters(): List<Person> = query(
        "SELECT c.id, c.section_id, c.name, c.description, " + cover("character", "c.id") +
            " FROM characters c ORDER BY c.name COLLATE NOCASE",
    ) { Person(it.getLong(0), it.getLong(1), it.getString(2), it.getString(3), it.file(4)) }

    fun character(id: Long): Person? = characters().find { it.id == id }

    fun addSection(title: String) {
        writableDatabase.insert("sections", null, ContentValues().apply { put("title", title) })
    }

    fun addCharacter(sectionId: Long, name: String) {
        writableDatabase.insert("characters", null, ContentValues().apply {
            put("section_id", sectionId)
            put("name", name)
        })
    }

    fun update(table: String, id: Long, column: String, value: String) {
        writableDatabase.update(table, ContentValues().apply { put(column, value) }, "id = ?", arrayOf("$id"))
    }

    fun deleteSection(id: Long) {
        characters().filter { it.sectionId == id }.forEach { deleteCharacter(it.id) }
        pictures("section", id).forEach { deletePicture(it) }
        writableDatabase.delete("sections", "id = ?", arrayOf("$id"))
    }

    fun deleteCharacter(id: Long) {
        pictures("character", id).forEach { deletePicture(it) }
        writableDatabase.delete("characters", "id = ?", arrayOf("$id"))
    }

    fun pictures(type: String, ownerId: Long): List<Picture> = query(
        "SELECT id, file FROM images WHERE owner_type = ? AND owner_id = ? ORDER BY id", type, ownerId,
    ) { Picture(it.getLong(0), File(imageDir, it.getString(1))) }
    fun addPicture(type: String, ownerId: Long, uri: Uri): Boolean {
        val file = File(imageDir, "${System.currentTimeMillis()}.img")
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)!!.use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
        }.isSuccess
        if (!copied || file.length() > MAX_IMAGE_BYTES) {
            file.delete()
            return false
        }
        writableDatabase.insert("images", null, ContentValues().apply {
            put("owner_type", type)
            put("owner_id", ownerId)
            put("file", file.name)
        })
        return true
    }

    fun deletePicture(picture: Picture) {
        writableDatabase.delete("images", "id = ?", arrayOf("${picture.id}"))
        picture.file.delete()
    }
}
