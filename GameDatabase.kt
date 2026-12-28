package com.example.sw25floating

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** JSONから読み込む種族データ */
data class DbRace(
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

/** 武器データ（計算機にそのまま渡せるフラット構造） */
data class DbWeapon(
    val id: String,
    val name: String,
    val category: String,
    val rank: String,
    val usage: String,
    val reqStr: Int,
    val hit: Int,
    val k: Int,
    val c: Int,
    val db: Int,
    val price: Int?
) {
    /** プルダウン・検索表示用 */
    override fun toString(): String = "$name [$category/$rank] k$k @$c"
}

/** 防具データ */
data class DbArmor(
    val id: String,
    val name: String,
    val category: String,
    val rank: String,
    val reqStr: Int,
    val eva: Int,
    val def: Int,
    val price: Int?
) {
    override fun toString(): String = "$name [$category/$rank] 防$def 回$eva"
}

/** 魔法データ */
data class DbMagic(
    val id: String,
    val name: String,
    val category: String,
    val level: Int,
    val mpCost: Int,
    val k: Int?,
    val c: Int?,
    val summary: String
) {
    override fun toString(): String = "$name ($category Lv.$level)"
}

/**
 * 全データベースを assets/ のJSONから統一的に読み込む管理クラス
 * - sw25_character_creation_database.json
 * - sw25_item_and_mount_data.json
 * - sw25_skills_and_magic_database-1.json
 */
object GameDatabase {
    private var loaded = false

    val races = mutableListOf<DbRace>()
    val weapons = mutableListOf<DbWeapon>()
    val armors = mutableListOf<DbArmor>()
    val magics = mutableListOf<DbMagic>()

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loadRaces(context)
        loadItems(context)
        loadMagics(context)
        loaded = true
    }

    private fun loadRaces(context: Context) {
        try {
            val raw = context.assets.open("sw25_character_creation_database.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val arr = JSONObject(raw).optJSONArray("races") ?: return
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val dice = o.optJSONObject("ability_dice")
                val langs = o.optJSONArray("initial_languages")?.let { a ->
                    (0 until a.length()).joinToString(" / ") { a.optString(it) }
                } ?: ""
                val feats = o.optJSONArray("features")?.let { a ->
                    (0 until a.length()).joinToString(" / ") {
                        a.optJSONObject(it)?.optString("name", "") ?: ""
                    }
                } ?: ""
                races.add(
                    DbRace(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        sin = o.optInt("穢れ", 0),
                        languages = langs,
                        features = feats,
                        diceA = dice?.optString("A", "2d") ?: "2d",
                        diceB = dice?.optString("B", "2d") ?: "2d",
                        diceC = dice?.optString("C", "2d") ?: "2d",
                        diceD = dice?.optString("D", "2d") ?: "2d",
                        diceE = dice?.optString("E", "2d") ?: "2d",
                        diceF = dice?.optString("F", "2d") ?: "2d"
                    )
                )
            }
        } catch (_: Exception) {
            // 未配置時は既存の CharacterDatabase.RACES をフォールバック利用
        }
    }

    private fun loadItems(context: Context) {
        try {
            val raw = context.assets.open("sw25_item_and_mount_data.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val arr = JSONObject(raw).optJSONArray("items") ?: return
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                when (o.optString("category")) {
                    "Weapon" -> {
                        val eq = o.optJSONArray("equipments")?.optJSONObject(0) ?: continue
                        weapons.add(
                            DbWeapon(
                                id = o.optString("id"),
                                name = o.optString("name"),
                                category = o.optString("subCategory"),
                                rank = o.optString("rank", "B"),
                                usage = eq.optString("usage", "1H"),
                                reqStr = eq.optInt("requiredStrength", 0),
                                hit = eq.optInt("accuracy", 0),
                                k = eq.optInt("power", 10).coerceIn(0, 100),
                                c = eq.optInt("criticalValue", 10).let { if (it <= 0) 12 else it },
                                db = eq.optInt("additionalDamage", 0),
                                price = if (o.isNull("price")) null else o.optInt("price")
                            )
                        )
                    }
                    "Armor" -> {
                        armors.add(
                            DbArmor(
                                id = o.optString("id"),
                                name = o.optString("name"),
                                category = o.optString("subCategory"),
                                rank = o.optString("rank", "B"),
                                reqStr = o.optInt("requiredStrength", 0),
                                eva = o.optInt("evasion", 0),
                                def = o.optInt("defense", 0),
                                price = if (o.isNull("price")) null else o.optInt("price")
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun loadMagics(context: Context) {
        try {
            val raw = context.assets.open("sw25_skills_and_magic_database-1.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val magicObj = JSONObject(raw)
                .optJSONObject("sw25_database_sample")
                ?.optJSONObject("database")
                ?.optJSONObject("magic") ?: return

            fun readArray(arr: JSONArray?) {
                if (arr == null) return
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val rt = o.optJSONObject("rating_table")
                    val mp = o.optJSONObject("cost")?.optInt("value", 0) ?: 0
                    magics.add(
                        DbMagic(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            category = o.optString("skill_category"),
                            level = o.optInt("level_requirement", 0),
                            mpCost = mp,
                            k = rt?.let { if (it.isNull("base_power")) null else it.optInt("base_power") },
                            c = rt?.let { if (it.isNull("critical_value")) null else it.optInt("critical_value") },
                            summary = o.optString("summary")
                        )
                    )
                }
            }

            val keys = magicObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = magicObj.opt(k)
                if (v is JSONArray) readArray(v)
                else if (v is JSONObject && k == "fairy_magic") {
                    readArray(v.optJSONArray("basic_fairy_magic"))
                    v.optJSONArray("attribute")?.let { attrArr ->
                        for (i in 0 until attrArr.length()) {
                            val g = attrArr.optJSONObject(i) ?: continue
                            val gKeys = g.keys()
                            while (gKeys.hasNext()) readArray(g.optJSONArray(gKeys.next()))
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
    }
}
