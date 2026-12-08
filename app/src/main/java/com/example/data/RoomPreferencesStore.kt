package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class RecentRoomRecord(
    val roomId: String,
    val roomCode: String,
    val roomName: String,
    val maxPlayers: Int,
    val entryStake: Int,
    val ruleVariant: String,
    val visitedAtMs: Long
)

class RoomPreferencesStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadRecentRooms(): List<RecentRoomRecord> {
        val raw = prefs.getString(KEY_RECENT_ROOMS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val roomId = obj.optString("roomId")
                    val roomCode = obj.optString("roomCode")
                    if (roomId.isNotBlank() && roomCode.isNotBlank()) {
                        add(
                            RecentRoomRecord(
                                roomId = roomId,
                                roomCode = roomCode,
                                roomName = obj.optString("roomName", "Royal Room"),
                                maxPlayers = obj.optInt("maxPlayers", 4),
                                entryStake = obj.optInt("entryStake", 500),
                                ruleVariant = obj.optString("ruleVariant", "CLASSIC"),
                                visitedAtMs = obj.optLong("visitedAtMs", 0L)
                            )
                        )
                    }
                }
            }.sortedByDescending { it.visitedAtMs }.take(MAX_RECENT_ROOMS)
        }.getOrDefault(emptyList())
    }

    fun recordVisitedRoom(record: RecentRoomRecord): List<RecentRoomRecord> {
        val updated = (listOf(record) + loadRecentRooms().filterNot { it.roomId == record.roomId })
            .take(MAX_RECENT_ROOMS)
        val arr = JSONArray()
        updated.forEach { entry ->
            arr.put(
                JSONObject()
                    .put("roomId", entry.roomId)
                    .put("roomCode", entry.roomCode)
                    .put("roomName", entry.roomName)
                    .put("maxPlayers", entry.maxPlayers)
                    .put("entryStake", entry.entryStake)
                    .put("ruleVariant", entry.ruleVariant)
                    .put("visitedAtMs", entry.visitedAtMs)
            )
        }
        prefs.edit().putString(KEY_RECENT_ROOMS, arr.toString()).apply()
        return updated
    }

    fun loadMutedUids(): Set<String> {
        return prefs.getStringSet(KEY_MUTED_UIDS, emptySet())?.toSet() ?: emptySet()
    }

    fun toggleMutedUid(targetUid: String): Set<String> {
        val current = loadMutedUids().toMutableSet()
        if (!current.add(targetUid)) {
            current.remove(targetUid)
        }
        prefs.edit().putStringSet(KEY_MUTED_UIDS, current).apply()
        return current
    }

    private companion object {
        const val PREFS_NAME = "ludo_room_prefs"
        const val KEY_RECENT_ROOMS = "recent_rooms_json"
        const val KEY_MUTED_UIDS = "muted_chat_uids"
        const val MAX_RECENT_ROOMS = 10
    }
}
