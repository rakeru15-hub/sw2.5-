package com.example.sw25floating

import org.json.JSONArray
import org.json.JSONObject

/**
 * 装備・魔法・戦闘特技・練技などによる補正1件分
 * target: "k"（威力）, "c"（C値）, "db"（追加ダメージ）, 将来的に "hit", "eva" 等も拡張可能
 */
data class StatModifier(
    val id: String,
    val label: String,
    val target: String,
    val delta: Int,
    val enabled: Boolean = true,
    val sourceType: String = "custom" // "weapon", "armor", "buff", "skill", "other"
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("label", label)
        put("target", target)
        put("delta", delta)
        put("enabled", enabled)
        put("sourceType", sourceType)
    }

    companion object {
        fun fromJson(obj: JSONObject): StatModifier = StatModifier(
            id = obj.optString("id", ""),
            label = obj.optString("label", ""),
            target = obj.optString("target", "db"),
            delta = obj.optInt("delta", 0),
            enabled = obj.optBoolean("enabled", true),
            sourceType = obj.optString("sourceType", "custom")
        )
    }
}

/**
 * プリセット1枠分（将来のキャラクターデータ・コマンド戦闘へそのまま紐付け可能）
 */
data class CalcPreset(
    val slot: Int,                  // 0..5
    val name: String,               // 自由変更できる表示名
    val baseK: Int = 25,
    val baseCritical: Int = 10,
    val baseDb: Int = 0,
    val modifiers: List<StatModifier> = emptyList(),
    val isEmpty: Boolean = true,
    val linkedCharacterId: String? = null,
    val linkedWeaponIndex: Int = 0
) {
    fun effectiveK(): Int =
        (baseK + modifiers.filter { it.enabled && it.target == "k" }.sumOf { it.delta })
            .coerceIn(0, 100)

    fun effectiveCritical(): Int =
        (baseCritical + modifiers.filter { it.enabled && it.target == "c" }.sumOf { it.delta })
            .coerceAtLeast(3)

    fun effectiveDb(): Int =
        baseDb + modifiers.filter { it.enabled && it.target == "db" }.sumOf { it.delta }

    fun displayTitle(): String = if (isEmpty) "枠${slot + 1}" else name

    fun toJson(): JSONObject = JSONObject().apply {
        put("slot", slot)
        put("name", name)
        put("baseK", baseK)
        put("baseCritical", baseCritical)
        put("baseDb", baseDb)
        put("isEmpty", isEmpty)
        put("linkedCharacterId", linkedCharacterId ?: "")
        put("linkedWeaponIndex", linkedWeaponIndex)
        put("modifiers", JSONArray().apply {
            modifiers.forEach { put(it.toJson()) }
        })
    }

    companion object {
        fun empty(slot: Int): CalcPreset = CalcPreset(
            slot = slot,
            name = "枠${slot + 1}",
            baseK = 25,
            baseCritical = 10,
            baseDb = 0,
            modifiers = emptyList(),
            isEmpty = true,
            linkedCharacterId = null,
            linkedWeaponIndex = 0
        )

        fun fromJson(obj: JSONObject, fallbackSlot: Int): CalcPreset {
            val mods = mutableListOf<StatModifier>()
            val arr = obj.optJSONArray("modifiers")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { mods.add(StatModifier.fromJson(it)) }
                }
            }
            return CalcPreset(
                slot = obj.optInt("slot", fallbackSlot),
                name = obj.optString("name", "枠${fallbackSlot + 1}"),
                baseK = obj.optInt("baseK", 25),
                baseCritical = obj.optInt("baseCritical", 10),
                baseDb = obj.optInt("baseDb", 0),
                modifiers = mods,
                isEmpty = obj.optBoolean("isEmpty", true),
                linkedCharacterId = obj.optString("linkedCharacterId", "").ifBlank { null },
                linkedWeaponIndex = obj.optInt("linkedWeaponIndex", 0)
            )
        }
    }
}
