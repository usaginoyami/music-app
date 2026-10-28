package com.usaginoyami.music.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Playlist(val id: String, val name: String, val songIds: List<Long>)

data class SavedQueue(val ids: List<Long>, val index: Int, val positionMs: Long)

/** Guarda favoritas, playlists, recentes e a última fila em SharedPreferences (JSON). */
class LibraryStore(context: Context) {

    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    // ---- favoritas ----
    fun loadFavorites(): Set<Long> = longs(prefs.getString("favorites", null)).toSet()

    fun saveFavorites(set: Set<Long>) {
        prefs.edit().putString("favorites", JSONArray(set.toList()).toString()).apply()
    }

    // ---- recentes ----
    fun loadRecents(): List<Long> = longs(prefs.getString("recents", null))

    fun saveRecents(list: List<Long>) {
        prefs.edit().putString("recents", JSONArray(list).toString()).apply()
    }

    // ---- playlists ----
    fun loadPlaylists(): List<Playlist> {
        val raw = prefs.getString("playlists", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val songs = o.getJSONArray("songs")
                Playlist(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    songIds = (0 until songs.length()).map { songs.getLong(it) }
                )
            }
        } catch (t: Throwable) {
            emptyList()
        }
    }

    fun savePlaylists(list: List<Playlist>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("songs", JSONArray(p.songIds))
            )
        }
        prefs.edit().putString("playlists", arr.toString()).apply()
    }

    // ---- última fila ----
    fun loadQueue(): SavedQueue? {
        val raw = prefs.getString("queue", null) ?: return null
        return try {
            val o = JSONObject(raw)
            val ids = o.getJSONArray("ids")
            SavedQueue(
                ids = (0 until ids.length()).map { ids.getLong(it) },
                index = o.optInt("index", 0),
                positionMs = o.optLong("pos", 0L)
            )
        } catch (t: Throwable) {
            null
        }
    }

    fun saveQueue(q: SavedQueue) {
        val o = JSONObject()
            .put("ids", JSONArray(q.ids))
            .put("index", q.index)
            .put("pos", q.positionMs)
        prefs.edit().putString("queue", o.toString()).apply()
    }

    // ---- pasta de letras (.lrc) escolhida pelo usuário ----
    var lyricsTree: String?
        get() = prefs.getString("lyricsTree", null)
        set(value) {
            prefs.edit().putString("lyricsTree", value).apply()
        }

    // ---- ordenação escolhida ----
    var sortOrder: String?
        get() = prefs.getString("sortOrder", null)
        set(value) {
            prefs.edit().putString("sortOrder", value).apply()
        }

    private fun longs(json: String?): List<Long> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val a = JSONArray(json)
            (0 until a.length()).map { a.getLong(it) }
        } catch (t: Throwable) {
            emptyList()
        }
    }
}
