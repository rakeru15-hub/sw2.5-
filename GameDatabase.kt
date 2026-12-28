package com.example.sw25floating

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** アプリ内でそのまま計算・表示に使えるシンプルな武器データ */
data class DbWeapon(
    val id: String,
    val name: String,
    val category: String,   // ソード, アックス, スピア 等
    val rank: String,       // B, A, S, SS
    val usage: String,      // 1H, 2H, 1H両 等
    val reqStr: Int,        // 必筋
    val hit: Int,           // 命中修正
    val k: Int,             // 威力 0..100
    val c: Int,             // C値
    val db: Int,            // 武器固有の追加D
    val price: Int?
)

/** 防具データ */
data class DbArmor(
    val id: String,
    val name: String,
    val category: String,   // 非金属鎧, 金属鎧, 盾
    val rank: String,
    val reqStr: Int,
    val eva: Int,
    val def: Int,
    val price: Int?
)

/** 魔法データ（威力計算にそのまま渡せる） */
data class DbMagic(
    val id: String,
    val name: String,
    val category: String,   // 真語魔法, 操霊魔法 等
    val level: Int,
    val mpCost: Int,
    val k: Int?,            // 攻撃・回復魔法の威力（ない場合はnull）
    val c: Int?,            // C値（ない場合はnull）
    val summary: String
)

/**
 * 外部JSON（sw25_item_and_mount_data.json / sw25_skills_and_magic_database-1.json）を
 * フラットで扱いやすいリストに変換して保持するデータベース
 */
object GameDatabase {
    private var loaded = false

    val weapons = mutableListOf<DbWeapon>()
    val armors = mutableListOf<DbArmor>()
    val magics = mutableListOf<DbMagic>()

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loadItems(context)
        loadMagics(context)
        loaded = true
    }

    /** 武器を名前やカテゴリで検索 */
    fun findWeapons(query: String = ""): List<DbWeapon> =
        if (query.isBlank()) weapons else weapons.filter { it.name.contains(query) || it.category.contains(query) }

    /** 魔法を名前や系統で検索 */
    fun findMagics(query: String = ""): List<DbMagic> =
        if (query.isBlank()) magics else magics.filter { it.name.contains(query) || it.category.contains(query) }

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
            // 未配置でも落ちないように保護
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
                    val costObj = o.optJSONObject("cost")
                    val mp = costObj?.optInt("value", 0) ?: 0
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
            // 未配置でも落ちないように保護
        }
    }
}
