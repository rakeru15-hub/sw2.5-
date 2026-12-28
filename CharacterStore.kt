package com.example.sw25floating

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object CharacterStore {
    private const val KEY_CHARS_JSON = "characters_json_v1"

    private fun prefs(context: Context) =
        context.getSharedPreferences(FloatingCalcService.PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(context: Context): List<CharacterSheet> {
        val raw = prefs(context).getString(KEY_CHARS_JSON, null) ?: return emptyList()
        val list = mutableListOf<CharacterSheet>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj: JSONObject? = arr.optJSONObject(i)
                if (obj != null) list.add(CharacterSheet.fromJson(obj))
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun findById(context: Context, id: String?): CharacterSheet? {
        if (id.isNullOrBlank()) return null
        return loadAll(context).firstOrNull { it.id == id }
    }

    fun upsert(context: Context, sheet: CharacterSheet): List<CharacterSheet> {
        val list = loadAll(context).toMutableList()
        val idx = list.indexOfFirst { it.id == sheet.id }
        if (idx >= 0) {
            list[idx] = sheet
        } else {
            list.add(sheet)
        }
        saveAll(context, list)
        return list
    }

    fun delete(context: Context, id: String): List<CharacterSheet> {
        val list = loadAll(context).filterNot { it.id == id }
        saveAll(context, list)
        return list
    }

    private fun saveAll(context: Context, list: List<CharacterSheet>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs(context).edit().putString(KEY_CHARS_JSON, arr.toString()).apply()
    }
}
