package com.example.sw25floating

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object PresetStore {
    const val SLOT_COUNT = 6
    private const val KEY_PRESETS_JSON = "presets_json_v1"
    private const val KEY_ACTIVE_SLOT = "active_preset_slot"

    private fun prefs(context: Context) =
        context.getSharedPreferences(FloatingCalcService.PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(context: Context): List<CalcPreset> {
        val raw = prefs(context).getString(KEY_PRESETS_JSON, null)
        val result = MutableList(SLOT_COUNT) { CalcPreset.empty(it) }
        if (raw.isNullOrBlank()) return result

        try {
            val arr = JSONArray(raw)
            for (i in 0 until minOf(arr.length(), SLOT_COUNT)) {
                val obj: JSONObject? = arr.optJSONObject(i)
                if (obj != null) {
                    val preset = CalcPreset.fromJson(obj, i)
                    val idx = preset.slot.coerceIn(0, SLOT_COUNT - 1)
                    result[idx] = preset.copy(slot = idx)
                }
            }
        } catch (_: Exception) {
            // 破損時は初期6枠で復帰
        }
        return result
    }

    fun saveAll(context: Context, presets: List<CalcPreset>) {
        val arr = JSONArray()
        presets.take(SLOT_COUNT).forEachIndexed { idx, preset ->
            arr.put(preset.copy(slot = idx).toJson())
        }
        prefs(context).edit().putString(KEY_PRESETS_JSON, arr.toString()).apply()
    }

    fun saveSlot(
        context: Context,
        slot: Int,
        name: String,
        baseK: Int,
        baseCritical: Int,
        baseDb: Int,
        modifiers: List<StatModifier> = emptyList(),
        linkedCharacterId: String? = null,
        linkedWeaponIndex: Int = 0
    ): List<CalcPreset> {
        val list = loadAll(context).toMutableList()
        val idx = slot.coerceIn(0, SLOT_COUNT - 1)
        val trimmedName = name.trim().ifEmpty { "枠${idx + 1}" }
        list[idx] = CalcPreset(
            slot = idx,
            name = trimmedName,
            baseK = baseK.coerceIn(0, 100),
            baseCritical = baseCritical.coerceAtLeast(3),
            baseDb = baseDb,
            modifiers = modifiers,
            isEmpty = false,
            linkedCharacterId = linkedCharacterId,
            linkedWeaponIndex = linkedWeaponIndex
        )
        saveAll(context, list)
        setActiveSlot(context, idx)
        return list
    }

    fun renameSlot(context: Context, slot: Int, newName: String): List<CalcPreset> {
        val list = loadAll(context).toMutableList()
        val idx = slot.coerceIn(0, SLOT_COUNT - 1)
        val current = list[idx]
        val trimmedName = newName.trim().ifEmpty { "枠${idx + 1}" }
        list[idx] = current.copy(name = trimmedName, isEmpty = false)
        saveAll(context, list)
        return list
    }

    fun deleteSlot(context: Context, slot: Int): List<CalcPreset> {
        val list = loadAll(context).toMutableList()
        val idx = slot.coerceIn(0, SLOT_COUNT - 1)
        list[idx] = CalcPreset.empty(idx)
        saveAll(context, list)
        return list
    }

    fun getActiveSlot(context: Context): Int =
        prefs(context).getInt(KEY_ACTIVE_SLOT, 0).coerceIn(0, SLOT_COUNT - 1)

    fun setActiveSlot(context: Context, slot: Int) {
        prefs(context).edit().putInt(KEY_ACTIVE_SLOT, slot.coerceIn(0, SLOT_COUNT - 1)).apply()
    }
}
