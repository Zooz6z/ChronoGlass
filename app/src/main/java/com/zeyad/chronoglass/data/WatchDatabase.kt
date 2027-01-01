package com.zeyad.chronoglass.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class HealthSnapshot(
    val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val watchAddress: String,
    val steps: Int,
    val heartRate: Int,
    val spo2: Int,
    val battery: Int
)

data class SavedWatch(
    val address: String,
    val name: String,
    val modelTag: String,
    val writeCharUuid: String?,
    val notifyCharUuid: String?,
    val lastConnectedMs: Long
)

data class PacketLogEntry(
    val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val direction: String, // TX, RX, INFO
    val charUuid: String,
    val hexPayload: String,
    val note: String
)

class WatchDatabase(context: Context) :
    SQLiteOpenHelper(context, "chronoglass.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE saved_watches (
                address TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                model_tag TEXT NOT NULL,
                write_char_uuid TEXT,
                notify_char_uuid TEXT,
                last_connected_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE health_snapshots (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp_ms INTEGER NOT NULL,
                watch_address TEXT NOT NULL,
                steps INTEGER NOT NULL,
                heart_rate INTEGER NOT NULL,
                spo2 INTEGER NOT NULL,
                battery INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE packet_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp_ms INTEGER NOT NULL,
                direction TEXT NOT NULL,
                char_uuid TEXT NOT NULL,
                hex_payload TEXT NOT NULL,
                note TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE app_filters (
                package_name TEXT PRIMARY KEY,
                label TEXT NOT NULL,
                enabled INTEGER NOT NULL
            )
            """.trimIndent()
        )
        seedDefaultAppFilters(db)
    }

    private fun seedDefaultAppFilters(db: SQLiteDatabase) {
        val defaults = listOf(
            Triple("com.whatsapp", "WhatsApp", 1),
            Triple("com.whatsapp.w4b", "WhatsApp Business", 1),
            Triple("org.telegram.messenger", "Telegram", 1),
            Triple("com.google.android.apps.messaging", "Messages (SMS)", 1),
            Triple("com.android.incallui", "Phone Calls", 1),
            Triple("com.facebook.orca", "Messenger", 1),
            Triple("com.instagram.android", "Instagram", 0),
            Triple("com.google.android.gm", "Gmail", 1)
        )
        defaults.forEach { (pkg, label, enabled) ->
            val cv = ContentValues().apply {
                put("package_name", pkg)
                put("label", label)
                put("enabled", enabled)
            }
            db.insertWithOnConflict("app_filters", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun upsertWatch(watch: SavedWatch) {
        val cv = ContentValues().apply {
            put("address", watch.address)
            put("name", watch.name)
            put("model_tag", watch.modelTag)
            put("write_char_uuid", watch.writeCharUuid)
            put("notify_char_uuid", watch.notifyCharUuid)
            put("last_connected_ms", watch.lastConnectedMs)
        }
        writableDatabase.insertWithOnConflict("saved_watches", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getSavedWatches(): List<SavedWatch> {
        val list = mutableListOf<SavedWatch>()
        readableDatabase.rawQuery(
            "SELECT address, name, model_tag, write_char_uuid, notify_char_uuid, last_connected_ms FROM saved_watches ORDER BY last_connected_ms DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    SavedWatch(
                        address = c.getString(0),
                        name = c.getString(1),
                        modelTag = c.getString(2),
                        writeCharUuid = c.getString(3),
                        notifyCharUuid = c.getString(4),
                        lastConnectedMs = c.getLong(5)
                    )
                )
            }
        }
        return list
    }

    fun insertHealthSnapshot(snapshot: HealthSnapshot) {
        val cv = ContentValues().apply {
            put("timestamp_ms", snapshot.timestampMs)
            put("watch_address", snapshot.watchAddress)
            put("steps", snapshot.steps)
            put("heart_rate", snapshot.heartRate)
            put("spo2", snapshot.spo2)
            put("battery", snapshot.battery)
        }
        writableDatabase.insert("health_snapshots", null, cv)
    }

    fun getLatestHealth(): HealthSnapshot? {
        readableDatabase.rawQuery(
            "SELECT id, timestamp_ms, watch_address, steps, heart_rate, spo2, battery FROM health_snapshots ORDER BY timestamp_ms DESC LIMIT 1",
            null
        ).use { c ->
            if (c.moveToFirst()) {
                return HealthSnapshot(
                    id = c.getLong(0),
                    timestampMs = c.getLong(1),
                    watchAddress = c.getString(2),
                    steps = c.getInt(3),
                    heartRate = c.getInt(4),
                    spo2 = c.getInt(5),
                    battery = c.getInt(6)
                )
            }
        }
        return null
    }

    fun insertPacketLog(entry: PacketLogEntry) {
        val cv = ContentValues().apply {
            put("timestamp_ms", entry.timestampMs)
            put("direction", entry.direction)
            put("char_uuid", entry.charUuid)
            put("hex_payload", entry.hexPayload)
            put("note", entry.note)
        }
        writableDatabase.insert("packet_logs", null, cv)
        writableDatabase.execSQL(
            "DELETE FROM packet_logs WHERE id NOT IN (SELECT id FROM packet_logs ORDER BY id DESC LIMIT 300)"
        )
    }

    fun getRecentLogs(limit: Int = 120): List<PacketLogEntry> {
        val list = mutableListOf<PacketLogEntry>()
        readableDatabase.rawQuery(
            "SELECT id, timestamp_ms, direction, char_uuid, hex_payload, note FROM packet_logs ORDER BY id DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    PacketLogEntry(
                        id = c.getLong(0),
                        timestampMs = c.getLong(1),
                        direction = c.getString(2),
                        charUuid = c.getString(3),
                        hexPayload = c.getString(4),
                        note = c.getString(5)
                    )
                )
            }
        }
        return list
    }

    fun clearLogs() {
        writableDatabase.delete("packet_logs", null, null)
    }

    fun getAppFilters(): List<Triple<String, String, Boolean>> {
        val list = mutableListOf<Triple<String, String, Boolean>>()
        readableDatabase.rawQuery(
            "SELECT package_name, label, enabled FROM app_filters ORDER BY label ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(Triple(c.getString(0), c.getString(1), c.getInt(2) == 1))
            }
        }
        return list
    }

    fun setAppFilterEnabled(packageName: String, enabled: Boolean) {
        val cv = ContentValues().apply { put("enabled", if (enabled) 1 else 0) }
        writableDatabase.update("app_filters", cv, "package_name = ?", arrayOf(packageName))
    }

    fun isPackageAllowed(packageName: String): Boolean {
        readableDatabase.rawQuery(
            "SELECT enabled FROM app_filters WHERE package_name = ?",
            arrayOf(packageName)
        ).use { c ->
            if (c.moveToFirst()) return c.getInt(0) == 1
        }
        return false
    }
}
