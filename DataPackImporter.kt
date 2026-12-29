package com.example.sw25floating

import android.content.ContentValues
import org.json.JSONObject

/**
 * 将来追加するサプリメントデータや自作データ（JSON形式の拡張パック）を
 * sw25_runtime.db へ安全にインポート／上書き／削除するクラス
 */
object DataPackImporter {

    data class ImportSummary(val packId: String, val weaponsAdded: Int, val monstersAdded: Int)

    fun importJsonPack(dbHelper: Sw25DbHelper, rawJson: String): ImportSummary {
        val root = JSONObject(rawJson)
        val meta = root.getJSONObject("pack")
        val packId = meta.getString("pack_id")
        val db = dbHelper.openRuntimeWritable()

        var wCount = 0
        var mCount = 0

        db.beginTransaction()
        try {
            // 既存同packIdを置換
            deletePackInternal(db, packId)

            db.insert("data_packs", null, ContentValues().apply {
                put("pack_id", packId)
                put("name", meta.optString("name", packId))
                put("version", meta.optString("version", "1.0"))
                put("source_book", meta.optString("source_book", ""))
                put("enabled", 1)
                put("installed_at", System.currentTimeMillis())
            })

            // 武器追加
            root.optJSONArray("weapons")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val w = arr.getJSONObject(i)
                    val wId = w.getString("id")
                    db.insertWithOnConflict("weapons", null, ContentValues().apply {
                        put("id", wId)
                        put("pack_id", packId)
                        put("name", w.getString("name"))
                        put("sub_category", w.optString("sub_category", "ソード"))
                        put("rank", w.optString("rank", "B"))
                        if (!w.isNull("price")) put("price", w.optInt("price"))
                        put("is_magical", if (w.optBoolean("is_magical", false)) 1 else 0)
                        put("description", w.optString("description", ""))
                        put("ext_json", w.optJSONObject("ext")?.toString() ?: "{}")
                    }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)

                    val modes = w.optJSONArray("modes")
                    if (modes != null) {
                        for (j in 0 until modes.length()) {
                            val m = modes.getJSONObject(j)
                            db.insert("weapon_modes", null, ContentValues().apply {
                                put("weapon_id", wId)
                                put("mode_order", j)
                                put("usage", m.optString("usage", "1H"))
                                put("req_str", m.optInt("req_str", 0))
                                put("hit_mod", m.optInt("hit_mod", 0))
                                put("power_k", m.optInt("power_k", 10))
                                put("crit_c", m.optInt("crit_c", 10))
                                put("extra_db", m.optInt("extra_db", 0))
                                put("range_m", m.optString("range_m", ""))
                            })
                        }
                    }
                    wCount++
                }
            }

            // 魔物追加
            root.optJSONArray("monsters")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val m = arr.getJSONObject(i)
                    val mId = m.getString("id")
                    db.insertWithOnConflict("monsters", null, ContentValues().apply {
                        put("id", mId)
                        put("pack_id", packId)
                        put("category", m.getString("category"))
                        put("level", m.getInt("level"))
                        put("name", m.getString("name"))
                        put("initiative", m.optInt("initiative", 10))
                        put("notoriety", m.optInt("notoriety", 10))
                        if (!m.isNull("weakness_val")) put("weakness_val", m.optInt("weakness_val"))
                        put("weakness", m.optString("weakness", ""))
                        put("vit_res_base", m.optInt("vit_res_base", 0))
                        put("mnd_res_base", m.optInt("mnd_res_base", 0))
                        put("core_part", m.optString("core_part", "本体"))
                        put("description", m.optString("description", ""))
                        put("ext_json", m.optJSONObject("ext")?.toString() ?: "{}")
                    }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)

                    m.optJSONArray("parts")?.let { pArr ->
                        for (j in 0 until pArr.length()) {
                            val p = pArr.getJSONObject(j)
                            db.insert("monster_parts", null, ContentValues().apply {
                                put("monster_id", mId)
                                put("part_order", j)
                                put("part_name", p.optString("part_name", "本体"))
                                put("attack_method", p.optString("attack_method", "武器"))
                                if (!p.isNull("hit_base")) put("hit_base", p.optInt("hit_base"))
                                if (!p.isNull("hit_fixed")) put("hit_fixed", p.optInt("hit_fixed"))
                                put("damage_expr", p.optString("damage_expr", "2d"))
                                if (!p.isNull("eva_base")) put("eva_base", p.optInt("eva_base"))
                                if (!p.isNull("eva_fixed")) put("eva_fixed", p.optInt("eva_fixed"))
                                put("def_point", p.optInt("def_point", 0))
                                put("max_hp", p.optInt("max_hp", 10))
                                put("max_mp", p.optInt("max_mp", 0))
                            })
                        }
                    }
                    mCount++
                }
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return ImportSummary(packId, wCount, mCount)
    }

    private fun deletePackInternal(db: android.database.sqlite.SQLiteDatabase, packId: String) {
        db.execSQL("DELETE FROM weapon_modes WHERE weapon_id IN (SELECT id FROM weapons WHERE pack_id = ?)", arrayOf(packId))
        db.delete("weapons", "pack_id = ?", arrayOf(packId))
        db.execSQL("DELETE FROM monster_parts WHERE monster_id IN (SELECT id FROM monsters WHERE pack_id = ?)", arrayOf(packId))
        db.delete("monsters", "pack_id = ?", arrayOf(packId))
        db.delete("data_packs", "pack_id = ?", arrayOf(packId))
    }
}
