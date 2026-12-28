package com.example.sw25floating

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** 武器1行分 */
data class WeaponEntry(
    val name: String = "",
    val usage: String = "1H",
    val reqStr: Int = 0,
    val hitMod: Int = 0,
    val k: Int = 10,
    val critical: Int = 10,
    val extraDb: Int = 0,
    val category: String = "ソード",
    val skillKey: String = "lvFig",
    val note: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("usage", usage)
        put("reqStr", reqStr)
        put("hitMod", hitMod)
        put("k", k)
        put("critical", critical)
        put("extraDb", extraDb)
        put("category", category)
        put("skillKey", skillKey)
        put("note", note)
    }

    companion object {
        fun fromJson(obj: JSONObject): WeaponEntry = WeaponEntry(
            name = obj.optString("name", ""),
            usage = obj.optString("usage", "1H"),
            reqStr = obj.optInt("reqStr", 0),
            hitMod = obj.optInt("hitMod", 0),
            k = obj.optInt("k", 10).coerceIn(0, 100),
            critical = obj.optInt("critical", 10).coerceAtLeast(3),
            extraDb = obj.optInt("extraDb", 0),
            category = obj.optString("category", "ソード"),
            skillKey = obj.optString("skillKey", "lvFig"),
            note = obj.optString("note", "")
        )
    }
}

/** 防具1行分 */
data class ArmorEntry(
    val name: String = "",
    val category: String = "非金属鎧",
    val reqStr: Int = 0,
    val evaMod: Int = 0,
    val defPoint: Int = 0,
    val note: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("category", category)
        put("reqStr", reqStr)
        put("evaMod", evaMod)
        put("defPoint", defPoint)
        put("note", note)
    }

    companion object {
        fun fromJson(obj: JSONObject): ArmorEntry = ArmorEntry(
            name = obj.optString("name", ""),
            category = obj.optString("category", "非金属鎧"),
            reqStr = obj.optInt("reqStr", 0),
            evaMod = obj.optInt("evaMod", 0),
            defPoint = obj.optInt("defPoint", 0),
            note = obj.optString("note", "")
        )
    }
}

/** 装飾品1行分 */
data class AccessoryEntry(
    val slot: String = "",
    val name: String = "",
    val note: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("slot", slot)
        put("name", name)
        put("note", note)
    }

    companion object {
        fun fromJson(obj: JSONObject): AccessoryEntry = AccessoryEntry(
            slot = obj.optString("slot", ""),
            name = obj.optString("name", ""),
            note = obj.optString("note", "")
        )
    }
}

/**
 * SW2.5 キャラクターデータ（ゆとシートⅡ for SW2.5 全項目対応版）
 */
data class CharacterSheet(
    val id: String = UUID.randomUUID().toString(),
    // 管理・グループ・タグ
    val group: String = "pc",
    val tags: String = "",
    val characterName: String = "名称未入力",
    val aka: String = "",
    val akaRuby: String = "",
    val playerName: String = "",
    // レギュレーション・所持資産
    val exp: Int = 3000,
    val money: Int = 1200,
    val deposit: Int = 0,
    val debt: Int = 0,
    val honor: Int = 0,
    val dishonor: Int = 0,
    val adventurerRank: String = "",
    val regulationNote: String = "",
    // パーソナル情報
    val race: String = "人間",
    val raceFree: String = "",
    val raceAbility: String = "",
    val age: String = "",
    val gender: String = "",
    val sin: Int = 0,
    val birth: String = "",
    val faith: String = "",
    val faithOther: String = "",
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
    val pointbuyType: String = "2.5",
    // サブステータス補正
    val vitResistAdd: Int = 0,
    val mndResistAdd: Int = 0,
    val hpAdd: Int = 0,
    val mpAdd: Int = 0,
    // 技能レベル（戦士・魔法・その他）
    val skills: Map<String, Int> = emptyMap(),
    val faithType: String = "",
    val commonClassesText: String = "",
    // 戦闘特技・秘伝・魔法・練技等（改行区切りテキストで柔軟に保持）
    val combatFeatsText: String = "",
    val mysticArtsText: String = "",
    val craftsText: String = "",
    val languagesText: String = "",
    // 影響表・各種メモ
    val statusEffectNote: String = "",
    val itemsText: String = "",
    val honorItemsText: String = "",
    val appearanceMemo: String = "",
    val sessionHistoryText: String = "",
    // 装備リスト
    val weapons: List<WeaponEntry> = listOf(WeaponEntry(name = "ロングソード", k = 18, critical = 10)),
    val armors: List<ArmorEntry> = listOf(ArmorEntry(name = "ソフトレザー", category = "非金属鎧", reqStr = 7, defPoint = 3)),
    val accessories: List<AccessoryEntry> = defaultAccessories()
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
    fun adventurerLevel(): Int = skills.values.maxOrNull() ?: 0

    fun maxHp(): Int = vit() + adventurerLevel() * 3 + hpAdd
    fun maxMp(): Int {
        val magicLvSum = MAGIC_SKILL_KEYS.sumOf { skillLevel(it) }
        return mnd() + magicLvSum * 3 + mpAdd
    }

    fun vitResist(): Int = adventurerLevel() + vitB() + vitResistAdd
    fun mndResist(): Int = adventurerLevel() + mndB() + mndResistAdd

    /** 判定パッケージ */
    fun monsterKnowledge(): Int = skillLevel("lvSag") + intB()
    fun initiative(): Int = skillLevel("lvSco") + agiB()
    fun moveSpeed(): Int = agi()
    fun limitMove(): Int = 3
    fun dashMove(): Int = agi() * 3

    /** 指定武器の追加ダメージ */
    fun calcWeaponDb(weapon: WeaponEntry): Int =
        skillLevel(weapon.skillKey) + strB() + weapon.extraDb

    /** ゆとシートⅡ互換のフラットJSONキー＋配列を併記して出力 */
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("group", group)
        put("tags", tags)
        put("characterName", characterName)
        put("aka", aka)
        put("akaRuby", akaRuby)
        put("playerName", playerName)
        put("history0Exp", exp)
        put("history0Money", money)
        put("deposit", deposit)
        put("debt", debt)
        put("history0Honor", honor)
        put("dishonor", dishonor)
        put("adventurerRank", adventurerRank)
        put("history0Note", regulationNote)

        put("race", race)
        put("raceFree", raceFree)
        put("raceAbility", raceAbility)
        put("age", age)
        put("gender", gender)
        put("sin", sin)
        put("birth", birth)
        put("faith", faith)
        put("faithOther", faithOther)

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
        put("pointbuyType", pointbuyType)

        put("vitResistAdd", vitResistAdd)
        put("mndResistAdd", mndResistAdd)
        put("hpAdd", hpAdd)
        put("mpAdd", mpAdd)

        skills.forEach { (k, v) -> put(k, v) }
        put("faithType", faithType)
        put("commonClassesText", commonClassesText)
        put("combatFeatsText", combatFeatsText)
        put("mysticArtsText", mysticArtsText)
        put("craftsText", craftsText)
        put("languagesText", languagesText)
        put("statusEffectNote", statusEffectNote)
        put("items", itemsText)
        put("honorItemsText", honorItemsText)
        put("freeNote", appearanceMemo)
        put("sessionHistoryText", sessionHistoryText)

        put("weapons", JSONArray().apply { weapons.forEach { put(it.toJson()) } })
        put("armors", JSONArray().apply { armors.forEach { put(it.toJson()) } })
        put("accessories", JSONArray().apply { accessories.forEach { put(it.toJson()) } })

        // ゆとシートⅡ互換フラットキー
        weapons.forEachIndexed { i, w ->
            val n = i + 1
            put("weapon${n}Name", w.name)
            put("weapon${n}Usage", w.usage)
            put("weapon${n}Reqd", w.reqStr)
            put("weapon${n}Acc", w.hitMod)
            put("weapon${n}Rate", w.k)
            put("weapon${n}Crit", w.critical)
            put("weapon${n}Damage", w.extraDb)
            put("weapon${n}Category", w.category)
            put("weapon${n}Note", w.note)
        }
    }

    companion object {
        val ACCESSORY_SLOTS = listOf("頭", "顔", "耳", "首", "背中", "右手", "左手", "腰", "足", "他")

        val MAGIC_SKILL_KEYS = listOf(
            "lvSor", "lvCon", "lvPri", "lvMag", "lvFai", "lvDru", "lvDem", "lvAby", "lvBib", "lvWit"
        )

        val ALL_SKILL_KEYS = listOf(
            // 戦士系
            "lvFig" to "ファイター",
            "lvGra" to "グラップラー",
            "lvBat" to "バトルダンサー",
            "lvVit" to "ヴァイタルスミス",
            "lvFen" to "フェンサー",
            "lvSho" to "シューター",
            // 魔法使い系
            "lvSor" to "ソーサラー",
            "lvCon" to "コンジャラー",
            "lvPri" to "プリースト",
            "lvMag" to "マギテック",
            "lvFai" to "フェアリーテイマー",
            "lvDru" to "ドルイド",
            "lvDem" to "デーモンルーラー",
            "lvAby" to "アビスゲイザー",
            "lvBib" to "ビブリオマンサー",
            "lvWit" to "ウィッチ",
            // その他系
            "lvSco" to "スカウト",
            "lvRan" to "レンジャー",
            "lvSag" to "セージ",
            "lvEnh" to "エンハンサー",
            "lvBar" to "バード",
            "lvRid" to "ライダー",
            "lvAlc" to "アルケミスト",
            "lvGeo" to "ジオマンサー",
            "lvWar" to "ウォーリーダー",
            "lvDar" to "ダークハンター",
            "lvPhy" to "フィジカルマスター"
        )

        fun defaultAccessories(): List<AccessoryEntry> =
            ACCESSORY_SLOTS.map { AccessoryEntry(slot = it) }

        fun fromJson(obj: JSONObject): CharacterSheet {
            fun intVal(key: String): Int = obj.optString(key, "0").toIntOrNull() ?: obj.optInt(key, 0)

            val skillMap = mutableMapOf<String, Int>()
            ALL_SKILL_KEYS.forEach { (key, _) ->
                val lv = intVal(key)
                if (lv > 0) skillMap[key] = lv
            }

            val weaponList = mutableListOf<WeaponEntry>()
            val weaponsArr = obj.optJSONArray("weapons")
            if (weaponsArr != null && weaponsArr.length() > 0) {
                for (i in 0 until weaponsArr.length()) {
                    weaponsArr.optJSONObject(i)?.let { weaponList.add(WeaponEntry.fromJson(it)) }
                }
            } else {
                for (n in 1..6) {
                    val name = obj.optString("weapon${n}Name", "")
                    if (name.isNotBlank()) {
                        weaponList.add(
                            WeaponEntry(
                                name = name,
                                usage = obj.optString("weapon${n}Usage", "1H"),
                                reqStr = intVal("weapon${n}Reqd"),
                                hitMod = intVal("weapon${n}Acc"),
                                k = intVal("weapon${n}Rate").let { if (it == 0) 10 else it }.coerceIn(0, 100),
                                critical = intVal("weapon${n}Crit").let { if (it == 0) 10 else it }.coerceAtLeast(3),
                                extraDb = intVal("weapon${n}Damage"),
                                category = obj.optString("weapon${n}Category", "ソード"),
                                skillKey = "lvFig",
                                note = obj.optString("weapon${n}Note", "")
                            )
                        )
                    }
                }
            }
            if (weaponList.isEmpty()) weaponList.add(WeaponEntry(name = "ロングソード", k = 18, critical = 10))

            val armorList = mutableListOf<ArmorEntry>()
            val armorsArr = obj.optJSONArray("armors")
            if (armorsArr != null && armorsArr.length() > 0) {
                for (i in 0 until armorsArr.length()) {
                    armorsArr.optJSONObject(i)?.let { armorList.add(ArmorEntry.fromJson(it)) }
                }
            }
            if (armorList.isEmpty()) armorList.add(ArmorEntry())

            val accList = mutableListOf<AccessoryEntry>()
            val accArr = obj.optJSONArray("accessories")
            if (accArr != null && accArr.length() > 0) {
                for (i in 0 until accArr.length()) {
                    accArr.optJSONObject(i)?.let { accList.add(AccessoryEntry.fromJson(it)) }
                }
            }
            if (accList.isEmpty()) accList.addAll(defaultAccessories())

            return CharacterSheet(
                id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                group = obj.optString("group", "pc"),
                tags = obj.optString("tags", ""),
                characterName = obj.optString("characterName", "名称未入力").ifBlank { "名称未入力" },
                aka = obj.optString("aka", ""),
                akaRuby = obj.optString("akaRuby", ""),
                playerName = obj.optString("playerName", ""),
                exp = intVal("history0Exp").let { if (it == 0) 3000 else it },
                money = intVal("history0Money"),
                deposit = intVal("deposit"),
                debt = intVal("debt"),
                honor = intVal("history0Honor"),
                dishonor = intVal("dishonor"),
                adventurerRank = obj.optString("adventurerRank", ""),
                regulationNote = obj.optString("history0Note", ""),
                race = obj.optString("race", "人間").ifBlank { "人間" },
                raceFree = obj.optString("raceFree", ""),
                raceAbility = obj.optString("raceAbility", ""),
                age = obj.optString("age", ""),
                gender = obj.optString("gender", ""),
                sin = intVal("sin"),
                birth = obj.optString("birth", ""),
                faith = obj.optString("faith", ""),
                faithOther = obj.optString("faithOther", ""),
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
                pointbuyType = obj.optString("pointbuyType", "2.5"),
                vitResistAdd = intVal("vitResistAdd"),
                mndResistAdd = intVal("mndResistAdd"),
                hpAdd = intVal("hpAdd"),
                mpAdd = intVal("mpAdd"),
                skills = skillMap,
                faithType = obj.optString("faithType", ""),
                commonClassesText = obj.optString("commonClassesText", ""),
                combatFeatsText = obj.optString("combatFeatsText", ""),
                mysticArtsText = obj.optString("mysticArtsText", ""),
                craftsText = obj.optString("craftsText", ""),
                languagesText = obj.optString("languagesText", ""),
                statusEffectNote = obj.optString("statusEffectNote", ""),
                itemsText = obj.optString("items", ""),
                honorItemsText = obj.optString("honorItemsText", ""),
                appearanceMemo = obj.optString("freeNote", ""),
                sessionHistoryText = obj.optString("sessionHistoryText", ""),
                weapons = weaponList,
                armors = armorList,
                accessories = accList
            )
        }
    }
}
