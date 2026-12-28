package com.example.sw25floating

import kotlin.random.Random

data class RaceData(
    val id: String,
    val name: String,
    val sin: Int,
    val languages: String,
    val features: String,
    val diceA: String,
    val diceB: String,
    val diceC: String,
    val diceD: String,
    val diceE: String,
    val diceF: String
)

/** Pairの入れ子を避けるための役割テンプレート用クラス */
data class RoleBuildPreset(
    val skills: Map<String, Int>,
    val weapon: WeaponEntry
)

object CharacterDatabase {

    val RACES: List<RaceData> = listOf(
        RaceData("human", "人間", 0, "地方語（会話・読文） / 交易共通語（会話・読文）", "剣の加護/運命変転", "2d", "2d", "2d", "2d", "2d", "2d"),
        RaceData("elf", "エルフ", 0, "エルフ語（会話・読文） / 交易共通語（会話・読文）", "暗視 / 剣の加護/優しき水", "2d", "2d", "1d", "2d", "2d", "2d"),
        RaceData("dwarf", "ドワーフ", 0, "ドワーフ語（会話・読文） / 交易共通語（会話・読文）", "暗視 / 剣の加護/炎身", "2d+6", "1d", "2d", "2d", "1d", "2d+6"),
        RaceData("tabbit", "タビット", 0, "神紀文明語（読文） / 交易共通語（会話・読文）", "第六感（プリースト不可）", "1d", "1d", "1d", "2d", "2d+6", "2d"),
        RaceData("runefolk", "ルーンフォーク", 0, "魔動機文明語（会話・読文） / 交易共通語（会話・読文）", "暗視 / HP変換（プリ・フェアリー不可）", "2d", "1d", "2d", "2d", "2d", "1d"),
        RaceData("nightmare", "ナイトメア", 1, "生まれ種族の言語 / 交易共通語（会話・読文）", "異貌 / 弱点（銀・特定属性+2）", "2d", "2d", "1d", "1d", "2d", "2d"),
        RaceData("lycanthrope", "リカント", 0, "リカント語（会話・読文） / 交易共通語（会話・読文）", "暗視（獣変貌） / 獣変貌", "1d", "1d+3", "2d", "2d", "1d+6", "1d"),
        RaceData("lildraken", "リルドラケン", 0, "ドラゴン語（会話） / 交易共通語（会話・読文）", "鱗の皮膚 / 尻尾が武器 / 剣の加護/風の翼", "1d", "2d", "2d", "2d+6", "1d", "2d"),
        RaceData("grassrunner", "グラスランナー", 0, "グラスランナー語（会話・読文） / 交易共通語（会話・読文）", "マナ不干渉 / 虫や植物との意思疎通", "2d", "2d", "1d", "2d+6", "1d", "2d+6"),
        RaceData("melia", "メリア", 0, "妖精語（会話） / 交易共通語（会話・読文）", "繁茂する生命（睡眠不要）", "2d", "2d", "1d", "2d+6", "1d", "2d+6"),
        RaceData("tience", "ティエンス", 0, "魔神語（会話） / 交易共通語（会話・読文）", "通じ合う意識", "2d", "2d", "1d", "1d+3", "2d", "2d+3"),
        RaceData("leprechaun", "レプラカーン", 0, "交易共通語（会話・読文） / 魔動機文明語（会話・読文）", "暗視 / 見えざる手 / 姿なき職人", "2d", "1d", "2d", "2d", "2d", "2d"),
        RaceData("spriggan", "スプリガン", 0, "交易共通語 / 魔法文明語 / 巨人語", "暗視 / 巨人化", "1d", "2d", "1d", "1d", "2d", "1d"),
        RaceData("abyssborne", "アビスボーン", 0, "交易共通語 / 地方語", "奈落の落とし子", "2d", "1d", "1d+6", "2d", "2d", "1d"),
        RaceData("highman", "ハイマン", 0, "交易共通語 / 魔法文明語", "魔法の申し子 / デジャヴ", "2d", "1d", "2d", "1d", "1d", "1d"),
        RaceData("flowlight", "フロウライト", 0, "交易共通語 / 任意の言語1つ", "魂の輝き / 鉱石の生命 / 晶石の身体", "2d", "2d", "2d+6", "2d", "1d", "2d+6"),
        RaceData("shadow", "シャドウ", 0, "シャドウ語 / 交易共通語", "暗視 / 月光の守り", "1d", "1d", "2d", "2d", "2d", "2d"),
        RaceData("soleil", "ソレイユ", 0, "ソレイユ語（会話） / 交易共通語", "輝く肉体 / 太陽の再生 / 太陽の子", "1d", "2d", "1d+6", "2d", "1d", "2d")
    )

    /** "2d+6", "1d", "1d+3" のようなダイス表記を振る */
    fun rollDiceExpr(expr: String): Int {
        val clean = expr.trim().lowercase()
        val plusParts = clean.split("+")
        val dicePart = plusParts[0]
        val bonus = plusParts.getOrNull(1)?.toIntOrNull() ?: 0
        val count = dicePart.substringBefore("d").toIntOrNull() ?: 1
        var sum = 0
        repeat(count) { sum += Random.nextInt(1, 7) }
        return sum + bonus
    }

    /** 種族の技・体・心（一般的な冒険者作成の基準値） */
    fun baseTecPhySpiFor(raceId: String): Triple<Int, Int, Int> = when (raceId) {
        "human" -> Triple(7, 7, 7)
        "elf" -> Triple(10, 4, 9)
        "dwarf" -> Triple(7, 10, 6)
        "tabbit" -> Triple(6, 5, 11)
        "runefolk" -> Triple(8, 9, 6)
        "nightmare" -> Triple(8, 7, 8)
        "lycanthrope" -> Triple(7, 9, 6)
        "lildraken" -> Triple(6, 10, 6)
        "grassrunner" -> Triple(11, 5, 9)
        "melia" -> Triple(8, 5, 9)
        "tience" -> Triple(8, 8, 7)
        "leprechaun" -> Triple(9, 7, 8)
        "soleil" -> Triple(6, 11, 5)
        "shadow" -> Triple(9, 7, 7)
        else -> Triple(7, 7, 7)
    }

    /** 役割テンプレート */
    fun buildPresetForRole(role: String): RoleBuildPreset {
        return when (role) {
            "前衛戦士（ファイター）" -> RoleBuildPreset(
                skills = mapOf("lvFig" to 2, "lvSco" to 1),
                weapon = WeaponEntry(name = "ロングソード", usage = "1H両", reqStr = 13, k = 18, critical = 10, category = "ソード", skillKey = "lvFig")
            )
            "軽戦士（フェンサー）" -> RoleBuildPreset(
                skills = mapOf("lvFen" to 2, "lvSco" to 1),
                weapon = WeaponEntry(name = "サーベル", usage = "1H", reqStr = 10, k = 10, critical = 9, category = "ソード", skillKey = "lvFen")
            )
            "射手（シューター）" -> RoleBuildPreset(
                skills = mapOf("lvSho" to 2, "lvRan" to 1),
                weapon = WeaponEntry(name = "ロングボウ", usage = "2H", reqStr = 12, k = 22, critical = 10, category = "ボウ", skillKey = "lvSho")
            )
            else -> RoleBuildPreset(
                skills = mapOf("lvSor" to 2, "lvSag" to 1),
                weapon = WeaponEntry(name = "クォータースタッフ", usage = "2H", reqStr = 4, k = 14, critical = 12, category = "スタッフ", skillKey = "lvSor")
            )
        }
    }
}
