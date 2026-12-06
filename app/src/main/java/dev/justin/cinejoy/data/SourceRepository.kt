package dev.justin.cinejoy.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.UUID

/**
 * Persists user-added stream [Source] items in SharedPreferences as a JSON array.
 */
object SourceRepository {
    private const val PREFS_NAME = "cinejoy_sources"
    private const val KEY_SOURCES = "sources"

    private const val FIELD_ID = "id"
    private const val FIELD_NAME = "name"
    private const val FIELD_URL = "url"
    private const val FIELD_ADDED_AT = "addedAt"

    @Synchronized
    fun load(ctx: Context): List<Source> {
        val raw = ctx.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SOURCES, null)
            ?: return emptyList()

        if (raw.isBlank()) return emptyList()

        return try {
            val array = JSONArray(raw)
            val result = ArrayList<Source>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString(FIELD_ID, "")
                val name = obj.optString(FIELD_NAME, "")
                val url = obj.optString(FIELD_URL, "")
                if (id.isEmpty() || url.isEmpty()) continue
                val addedAt = obj.optLong(FIELD_ADDED_AT, 0L)
                result.add(Source(id = id, name = name, url = url, addedAt = addedAt))
            }
            result
        } catch (_: JSONException) {
            emptyList()
        }
    }

    @Synchronized
    fun save(ctx: Context, sources: List<Source>) {
        val array = JSONArray()
        for (source in sources) {
            val obj = JSONObject().apply {
                put(FIELD_ID, source.id)
                put(FIELD_NAME, source.name)
                put(FIELD_URL, source.url)
                put(FIELD_ADDED_AT, source.addedAt)
            }
            array.put(obj)
        }
        ctx.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SOURCES, array.toString())
            .apply()
    }

    @Synchronized
    fun add(ctx: Context, name: String, url: String): Source {
        val source = Source(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            url = url.trim(),
            addedAt = System.currentTimeMillis(),
        )
        val updated = load(ctx).toMutableList().apply { add(source) }
        save(ctx, updated)
        return source
    }

    @Synchronized
    fun remove(ctx: Context, id: String) {
        val updated = load(ctx).filterNot { it.id == id }
        save(ctx, updated)
    }
}
