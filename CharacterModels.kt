package com.example.sw25floating

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * ゆとシートⅡの武器1行分に相当するデータ
 */
data class WeaponEntry(
    val name: String = "",
    val category: String = "ソード",
    val skillKey: String = "lvFig", // lvFig, lvGra, lvFen, lvSho, lvBat 等
    val k: Int = 10,                // 威力 0..100
    val critical: Int = 10,         // C値 3..12
    val extraDb: Int = 0            // 武器固有の追加ダメージ補正
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("category", category)
        put("skillKey", skillKey)
        put("k", k)
        put("critical", critical)
        put("extraDb", extraDb)
    }

    companion object {
        fun fromJson(obj: JSONObject): WeaponEntry = WeaponEntry(
            name = obj.optString("name", ""),
            category = obj.optString("category", "ソード"),
            skillKey = obj.optString("skillKey", "lvFig"),
            k = obj.optInt("k", 10).coerceIn(0, 100),
            critical = obj.optInt("critical", 10).coerceAtLeast(3),
            extraDb = obj.optInt("extraDb", 0)
        )
    }
}

/**
 * SW2.5 キャラクターデータ（ゆとシートⅡのJSONキー名と相互変換しやすい構造）
 */
data class CharacterSheet(
    val id: String = UUID.randomUUID().toString(),
    val characterName: String = "名称未入力",
    val playerName: String = "",
    val race: String = "人間",
    val exp: Int = 3000,
    val money: Int = 1200,
    val honor: Int = 0,
    // 能力値ベース（技・体・心）
    val sttBaseTec: Int = 0,
    val sttBasePhy: Int = 0,
    val sttBaseSpi: Int = 0,
    // 能力値A〜F
    val sttBaseA: Int = 0,
    val sttBaseB: Int = 0,
    val sttBaseC: Int = 0,
    val sttBaseD: Int = 0,
    val sttBaseE: Int = 0,
    val sttBaseF: Int = 0,
    // 成長
    val sttGrowA: Int = 0,
    val sttGrowB: Int = 0,
    val sttGrowC: Int = 0,
    val sttGrowD: Int = 0,
    val sttGrowE: Int = 0,
    val sttGrowF: Int = 0,
    // 増強
    val sttAddA: Int = 0,
    val sttAddB: Int = 0,
    val sttAddC: Int = 0,
    val sttAddD: Int = 0,
    val sttAddE: Int = 0,
    val sttAddF: Int = 0,
    // 主要技能レベル
    val skills: Map<String, Int> = emptyMap(),
    // 武器リスト
    val weapons: List<WeaponEntry> = listOf(WeaponEntry(name = "ロングソード", k = 18, critical = 10))
) {
    // 各能力値の合計
    fun dex(): Int = sttBaseTec + sttBaseA + sttGrowA + sttAddA
    fun agi(): Int = sttBaseTec + sttBaseB + sttGrowB + sttAddB
    fun str(): Int = sttBasePhy + sttBaseC + sttGrowC + sttAddC
    fun vit(): Int = sttBasePhy + sttBaseD + sttGrowD + sttAddD
    fun intel(): Int = sttBaseSpi + sttBaseE + sttGrowE + sttAddE
    fun mnd(): Int = sttBaseSpi + sttBaseF + sttGrowF + sttAddF

    // 能力値ボーナス（÷6 切り捨て）
    fun dexB(): Int = dex() / 6
    fun agiB(): Int = agi() / 6
    fun strB(): Int = str() / 6
    fun vitB(): Int = vit() / 6
    fun intB(): Int = intel() / 6
    fun mndB(): Int = mnd() / 6

    fun skillLevel(key: String): Int = skills[key] ?: 0

    /** 冒険者レベル（全技能の最大値） */
    fun adventurerLevel(): Int = skills.values.maxOrNull() ?: 0

    fun maxHp(): Int = vit() + adventurerLevel() * 3
    fun maxMp(): Int {
        val magicLvSum = listOf(
            "lvSor", "lvCon", "lvPri", "lvMag", "lvFai", "lvDru", "lvDem", "lvAby", "lvBib", "lvWit"
        ).sumOf { skillLevel(it) }
        return mnd() + magicLvSum * 3
    }

    fun vitResist(): Int = adventurerLevel() + vitB()
    fun mndResist(): Int = adventurerLevel() + mndB()

    /** 指定武器の追加ダメージ（使用技能レベル + 筋力B + 武器固有補正） */
    fun calcWeaponDb(weapon: WeaponEntry): Int =
        skillLevel(weapon.skillKey) + strB() + weapon.extraDb

    /** ゆとシートⅡ互換のフラットJSONキーを含む形式で出力 */
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("characterName", characterName)
        put("playerName", playerName)
        put("race", race)
        put("history0Exp", exp)
        put("history0Money", money)
        put("history0Honor", honor)

        put("sttBaseTec", sttBaseTec)
        put("sttBasePhy", sttBasePhy)
        put("sttBaseSpi", sttBaseSpi)
        put("sttBaseA", sttBaseA)
        put("sttBaseB", sttBaseB)
        put("sttBaseC", sttBaseC)
        put("sttBaseD", sttBaseD)
        put("sttBaseE", sttBaseE)
        put("sttBaseF", sttBaseF)
        put("sttPreGrowA", sttGrowA)
        put("sttPreGrowB", sttGrowB)
        put("sttPreGrowC", sttGrowC)
        put("sttPreGrowD", sttGrowD)
        put("sttPreGrowE", sttGrowE)
        put("sttPreGrowF", sttGrowF)
        put("sttAddA", sttAddA)
        put("sttAddB", sttAddB)
        put("sttAddC", sttAddC)
        put("sttAddD", sttAddD)
        put("sttAddE", sttAddE)
        put("sttAddF", sttAddF)

        skills.forEach { (k, v) -> put(k, v) }

        put("weapons", JSONArray().apply {
            weapons.forEach { put(it.toJson()) }
        })
        // ゆとシートⅡ風フラット表現も併記
        weapons.forEachIndexed { i, w ->
            val n = i + 1
            put("weapon${n}Name", w.name)
            put("weapon${n}Category", w.category)
            put("weapon${n}Rate", w.k)
            put("weapon${n}Crit", w.critical)
            put("weapon${n}Damage", w.extraDb)
        }
    }

    companion object {
        val SKILL_KEYS = listOf(
            "lvFig" to "ファイター",
            "lvGra" to "グラップラー",
            "lvBat" to "バトルダンサー",
            "lvFen" to "フェンサー",
            "lvSho" to "シューター",
            "lvSor" to "ソーサラー",
            "lvCon" to "コンジャラー",
            "lvPri" to "プリースト",
            "lvMag" to "マギテック",
            "lvFai" to "フェアリーテイマー",
            "lvDru" to "ドルイド",
            "lvSco" to "スカウト",
            "lvRan" to "レンジャー",
            "lvSag" to "セージ",
            "lvEnh" to "エンハンサー"
        )

        /** ゆとシートⅡからエクスポートされたJSON、または本アプリのJSONのどちらでも読込可能 */
        fun fromJson(obj: JSONObject): CharacterSheet {
            val skillMap = mutableMapOf<String, Int>()
            SKILL_KEYS.forEach { (key, _) ->
                val lv = obj.optString(key, "0").toIntOrNull() ?: obj.optInt(key, 0)
                if (lv > 0) skillMap[key] = lv
            }

            val weaponList = mutableListOf<WeaponEntry>()
            val weaponsArr = obj.optJSONArray("weapons")
            if (weaponsArr != null && weaponsArr.length() > 0) {
                for (i in 0 until weaponsArr.length()) {
                    weaponsArr.optJSONObject(i)?.let { weaponList.add(WeaponEntry.fromJson(it)) }
                }
            } else {
                // ゆとシートⅡ形式 weapon1Name / weapon1Rate / weapon1Crit からの自動抽出
                for (n in 1..6) {
                    val name = obj.optString("weapon${n}Name", "")
                    if (name.isNotBlank()) {
                        val k = obj.optString("weapon${n}Rate", "10").toIntOrNull() ?: 10
                        val c = obj.optString("weapon${n}Crit", "10").toIntOrNull() ?: 10
                        val db = obj.optString("weapon${n}Damage", "0").toIntOrNull() ?: 0
                        weaponList.add(
                            WeaponEntry(
                                name = name,
                                category = obj.optString("weapon${n}Category", "ソード"),
                                skillKey = "lvFig",
                                k = k.coerceIn(0, 100),
                                critical = c.coerceAtLeast(3),
                                extraDb = db
                            )
                        )
                    }
                }
            }
            if (weaponList.isEmpty()) {
                weaponList.add(WeaponEntry(name = "ロングソード", k = 18, critical = 10))
            }

            fun intVal(key: String): Int = obj.optString(key, "0").toIntOrNull() ?: obj.optInt(key, 0)

            return CharacterSheet(
                id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                characterName = obj.optString("characterName", "名称未入力").ifBlank { "名称未入力" },
                playerName = obj.optString("playerName", ""),
                race = obj.optString("race", "人間").ifBlank { "人間" },
                exp = intVal("history0Exp").let { if (it == 0) 3000 else it },
                money = intVal("history0Money"),
                honor = intVal("history0Honor"),
                sttBaseTec = intVal("sttBaseTec"),
                sttBasePhy = intVal("sttBasePhy"),
                sttBaseSpi = intVal("sttBaseSpi"),
                sttBaseA = intVal("sttBaseA"),
                sttBaseB = intVal("sttBaseB"),
                sttBaseC = intVal("sttBaseC"),
                sttBaseD = intVal("sttBaseD"),
                sttBaseE = intVal("sttBaseE"),
                sttBaseF = intVal("sttBaseF"),
                sttGrowA = intVal("sttPreGrowA"),
                sttGrowB = intVal("sttPreGrowB"),
                sttGrowC = intVal("sttPreGrowC"),
                sttGrowD = intVal("sttPreGrowD"),
                sttGrowE = intVal("sttPreGrowE"),
                sttGrowF = intVal("sttPreGrowF"),
                sttAddA = intVal("sttAddA"),
                sttAddB = intVal("sttAddB"),
                sttAddC = intVal("sttAddC"),
                sttAddD = intVal("sttAddD"),
                sttAddE = intVal("sttAddE"),
                sttAddF = intVal("sttAddF"),
                skills = skillMap,
                weapons = weaponList
            )
        }
    }
}
