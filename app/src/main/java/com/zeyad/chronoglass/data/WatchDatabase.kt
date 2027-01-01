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
    val calories: Int,
    val heartRate: Int,
    val spo2: Int,
    val bpSystolic: Int,
    val bpDiastolic: Int,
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
    val direction: String,
    val charUuid: String,
    val hexPayload: String,
    val note: String
)

data class WatchAlarm(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean,
    val label: String
)

data class FavoriteContact(
    val id: Long = 0,
    val name: String,
    val phone: String
)

data class QrCardItem(
    val id: Long = 0,
    val title: String,
    val content: String
)

class WatchDatabase(context: Context) : SQLiteOpenHelper(context, "chronoglass_v3.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE saved_watches (address TEXT PRIMARY KEY, name TEXT NOT NULL, model_tag TEXT NOT NULL, write_char_uuid TEXT, notify_char_uuid TEXT, last_connected_ms INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE health_snapshots (id INTEGER PRIMARY KEY AUTOINCREMENT, timestamp_ms INTEGER NOT NULL, watch_address TEXT NOT NULL, steps INTEGER NOT NULL, calories INTEGER NOT NULL, heart_rate INTEGER NOT NULL, spo2 INTEGER NOT NULL, bp_sys INTEGER NOT NULL, bp_dia INTEGER NOT NULL, battery INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE packet_logs (id INTEGER PRIMARY KEY AUTOINCREMENT, timestamp_ms INTEGER NOT NULL, direction TEXT NOT NULL, char_uuid TEXT NOT NULL, hex_payload TEXT NOT NULL, note TEXT NOT NULL)")
        db.execSQL("CREATE TABLE app_filters (package_name TEXT PRIMARY KEY, enabled INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE alarms (id INTEGER PRIMARY KEY, hour INTEGER NOT NULL, minute INTEGER NOT NULL, enabled INTEGER NOT NULL, label TEXT NOT NULL)")
        db.execSQL("CREATE TABLE favorite_contacts (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, phone TEXT NOT NULL)")
        db.execSQL("CREATE TABLE qr_cards (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, content TEXT NOT NULL)")
        db.execSQL("CREATE TABLE prefs (k TEXT PRIMARY KEY, v TEXT NOT NULL)")
        seedDefaults(db)
    }

    private fun seedDefaults(db: SQLiteDatabase) {
        listOf("com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "com.google.android.apps.messaging", "com.android.incallui", "com.facebook.orca", "com.google.android.gm").forEach { pkg ->
            val cv = ContentValues().apply { put("package_name", pkg); put("enabled", 1) }
            db.insertWithOnConflict("app_filters", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }
        listOf(
            WatchAlarm(1, 7, 0, false, "منبه الصباح / Morning"),
            WatchAlarm(2, 13, 30, false, "منبه الظهر / Midday"),
            WatchAlarm(3, 22, 0, false, "تذكير النوم / Sleep")
        ).forEach { a ->
            val cv = ContentValues().apply { put("id", a.id); put("hour", a.hour); put("minute", a.minute); put("enabled", if (a.enabled) 1 else 0); put("label", a.label) }
            db.insertWithOnConflict("alarms", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun getPref(key: String, default: String): String {
        readableDatabase.rawQuery("SELECT v FROM prefs WHERE k = ?", arrayOf(key)).use { c ->
            if (c.moveToFirst()) return c.getString(0)
        }
        return default
    }

    fun setPref(key: String, value: String) {
        val cv = ContentValues().apply { put("k", key); put("v", value) }
        writableDatabase.insertWithOnConflict("prefs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun upsertWatch(watch: SavedWatch) {
        val cv = ContentValues().apply {
            put("address", watch.address); put("name", watch.name); put("model_tag", watch.modelTag)
            put("write_char_uuid", watch.writeCharUuid); put("notify_char_uuid", watch.notifyCharUuid); put("last_connected_ms", watch.lastConnectedMs)
        }
        writableDatabase.insertWithOnConflict("saved_watches", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getSavedWatches(): List<SavedWatch> {
        val list = mutableListOf<SavedWatch>()
        readableDatabase.rawQuery("SELECT address, name, model_tag, write_char_uuid, notify_char_uuid, last_connected_ms FROM saved_watches ORDER BY last_connected_ms DESC", null).use { c ->
            while (c.moveToNext()) list.add(SavedWatch(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getLong(5)))
        }
        return list
    }

    fun insertHealthSnapshot(s: HealthSnapshot) {
        val cv = ContentValues().apply {
            put("timestamp_ms", s.timestampMs); put("watch_address", s.watchAddress); put("steps", s.steps); put("calories", s.calories)
            put("heart_rate", s.heartRate); put("spo2", s.spo2); put("bp_sys", s.bpSystolic); put("bp_dia", s.bpDiastolic); put("battery", s.battery)
        }
        writableDatabase.insert("health_snapshots", null, cv)
    }

    fun getLatestHealth(): HealthSnapshot? {
        readableDatabase.rawQuery("SELECT id, timestamp_ms, watch_address, steps, calories, heart_rate, spo2, bp_sys, bp_dia, battery FROM health_snapshots ORDER BY timestamp_ms DESC LIMIT 1", null).use { c ->
            if (c.moveToFirst()) return HealthSnapshot(c.getLong(0), c.getLong(1), c.getString(2), c.getInt(3), c.getInt(4), c.getInt(5), c.getInt(6), c.getInt(7), c.getInt(8), c.getInt(9))
        }
        return null
    }

    fun insertPacketLog(entry: PacketLogEntry) {
        val cv = ContentValues().apply { put("timestamp_ms", entry.timestampMs); put("direction", entry.direction); put("char_uuid", entry.charUuid); put("hex_payload", entry.hexPayload); put("note", entry.note) }
        writableDatabase.insert("packet_logs", null, cv)
        writableDatabase.execSQL("DELETE FROM packet_logs WHERE id NOT IN (SELECT id FROM packet_logs ORDER BY id DESC LIMIT 300)")
    }

    fun getRecentLogs(limit: Int = 120): List<PacketLogEntry> {
        val list = mutableListOf<PacketLogEntry>()
        readableDatabase.rawQuery("SELECT id, timestamp_ms, direction, char_uuid, hex_payload, note FROM packet_logs ORDER BY id DESC LIMIT ?", arrayOf(limit.toString())).use { c ->
            while (c.moveToNext()) list.add(PacketLogEntry(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5)))
        }
        return list
    }

    fun clearLogs() { writableDatabase.delete("packet_logs", null, null) }

    fun getEnabledPackages(): Set<String> {
        val set = mutableSetOf<String>()
        readableDatabase.rawQuery("SELECT package_name FROM app_filters WHERE enabled = 1", null).use { c ->
            while (c.moveToNext()) set.add(c.getString(0))
        }
        return set
    }

    fun setAppFilterEnabled(packageName: String, enabled: Boolean) {
        val cv = ContentValues().apply { put("package_name", packageName); put("enabled", if (enabled) 1 else 0) }
        writableDatabase.insertWithOnConflict("app_filters", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun setAllAppsEnabled(packages: List<String>, enabled: Boolean) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            packages.forEach { pkg ->
                val cv = ContentValues().apply { put("package_name", pkg); put("enabled", if (enabled) 1 else 0) }
                db.insertWithOnConflict("app_filters", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun isPackageAllowed(packageName: String): Boolean {
        readableDatabase.rawQuery("SELECT enabled FROM app_filters WHERE package_name = ?", arrayOf(packageName)).use { c ->
            if (c.moveToFirst()) return c.getInt(0) == 1
        }
        return false
    }

    fun getAlarms(): List<WatchAlarm> {
        val list = mutableListOf<WatchAlarm>()
        readableDatabase.rawQuery("SELECT id, hour, minute, enabled, label FROM alarms ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) list.add(WatchAlarm(c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3) == 1, c.getString(4)))
        }
        return list
    }

    fun updateAlarm(alarm: WatchAlarm) {
        val cv = ContentValues().apply { put("hour", alarm.hour); put("minute", alarm.minute); put("enabled", if (alarm.enabled) 1 else 0); put("label", alarm.label) }
        writableDatabase.update("alarms", cv, "id = ?", arrayOf(alarm.id.toString()))
    }

    fun addFavoriteContact(name: String, phone: String) {
        val cv = ContentValues().apply { put("name", name); put("phone", phone) }
        writableDatabase.insert("favorite_contacts", null, cv)
    }

    fun getFavoriteContacts(): List<FavoriteContact> {
        val list = mutableListOf<FavoriteContact>()
        readableDatabase.rawQuery("SELECT id, name, phone FROM favorite_contacts ORDER BY id DESC", null).use { c ->
            while (c.moveToNext()) list.add(FavoriteContact(c.getLong(0), c.getString(1), c.getString(2)))
        }
        return list
    }

    fun deleteFavoriteContact(id: Long) { writableDatabase.delete("favorite_contacts", "id = ?", arrayOf(id.toString())) }

    fun addQrCard(title: String, content: String) {
        val cv = ContentValues().apply { put("title", title); put("content", content) }
        writableDatabase.insert("qr_cards", null, cv)
    }

    fun getQrCards(): List<QrCardItem> {
        val list = mutableListOf<QrCardItem>()
        readableDatabase.rawQuery("SELECT id, title, content FROM qr_cards ORDER BY id DESC", null).use { c ->
            while (c.moveToNext()) list.add(QrCardItem(c.getLong(0), c.getString(1), c.getString(2)))
        }
        return list
    }

    fun deleteQrCard(id: Long) { writableDatabase.delete("qr_cards", "id = ?", arrayOf(id.toString())) }
}
