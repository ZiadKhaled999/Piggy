package com.oryno.piggy_ledger.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class SyncCheckpointStore(context: Context) {
    private val prefs = context.getSharedPreferences("sync_checkpoints", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun getDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val generated = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
        return generated
    }

    fun get(userId: String): Long = prefs.getLong("ck_$userId", 0L)

    fun put(userId: String, seq: Long) {
        prefs.edit().putLong("ck_$userId", seq).apply()
    }

    fun clear(userId: String) {
        prefs.edit()
            .remove("ck_$userId")
            .remove("diag_$userId")
            .apply()
    }

    fun clearAll() {
        val deviceId = prefs.getString(KEY_DEVICE_ID, null)
        prefs.edit().clear().apply()
        if (!deviceId.isNullOrBlank()) {
            prefs.edit().putString(KEY_DEVICE_ID, deviceId).apply()
        }
    }

    fun saveDiagnostics(snapshot: SyncDiagnosticsSnapshot) {
        try {
            val encoded = json.encodeToString(snapshot)
            prefs.edit().putString(KEY_LAST_DIAGNOSTICS, encoded).apply()
        } catch (_: Exception) {
        }
    }

    fun loadDiagnostics(): SyncDiagnosticsSnapshot {
        val raw = prefs.getString(KEY_LAST_DIAGNOSTICS, null)
        if (raw.isNullOrBlank()) {
            return SyncDiagnosticsSnapshot(deviceId = getDeviceId())
        }
        return try {
            json.decodeFromString<SyncDiagnosticsSnapshot>(raw).copy(deviceId = getDeviceId())
        } catch (_: Exception) {
            SyncDiagnosticsSnapshot(deviceId = getDeviceId())
        }
    }

    companion object {
        private const val KEY_DEVICE_ID = "sync_device_id"
        private const val KEY_LAST_DIAGNOSTICS = "last_sync_diagnostics"
    }
}
