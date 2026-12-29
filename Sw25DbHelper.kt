package com.example.sw25floating

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File
import java.io.FileOutputStream

/**
 * マスタDB（assets/sw25_master.db）をアプリ領域へコピーし、
 * ユーザー追加データパック・戦闘ランタイム用DB（sw25_runtime.db）と統合管理するクラス
 */
class Sw25DbHelper(private val context: Context) {

    companion object {
        private const val MASTER_DB_NAME = "sw25_master.db"
        private const val MASTER_ASSET_VERSION = 2
        private const val PREF_KEY_MASTER_VER = "sw25_master_db_version"
    }

    private val runtimeHelper = RuntimeDbHelper(context)
    private var masterDb: SQLiteDatabase? = null

    fun openMaster(): SQLiteDatabase {
        masterDb?.let { if (it.isOpen) return it }
        val dbFile = context.getDatabasePath(MASTER_DB_NAME)
        val prefs = context.getSharedPreferences(FloatingCalcService.PREFS_NAME, Context.MODE_PRIVATE)
        val installedVer = prefs.getInt(PREF_KEY_MASTER_VER, 0)

        if (!dbFile.exists() || installedVer < MASTER_ASSET_VERSION) {
            dbFile.parentFile?.mkdirs()
            context.assets.open(MASTER_DB_NAME).use { input ->
                FileOutputStream(dbFile).use { output -> input.copyTo(output) }
            }
            prefs.edit().putInt(PREF_KEY_MASTER_VER, MASTER_ASSET_VERSION).apply()
        }
        return SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY).also {
            masterDb = it
        }
    }

    fun openRuntimeWritable(): SQLiteDatabase = runtimeHelper.writableDatabase
    fun openRuntimeReadable(): SQLiteDatabase = runtimeHelper.readableDatabase

    /** 武器検索（マスタ＋ユーザー追加パックを統合） */
    fun searchWeapons(query: String = "", limit: Int = 300): List<DbWeapon> {
        val result = mutableListOf<DbWeapon>()
        val like = "%${query.trim()}%"
        val sql = """
            SELECT w.id, w.name, w.sub_category, w.rank, m.usage,
                   m.req_str, m.hit_mod, m.power_k, m.crit_c, m.extra_db, w.price
            FROM weapons w
            JOIN weapon_modes m ON w.id = m.weapon_id
            WHERE w.name LIKE ? OR w.sub_category LIKE ?
            ORDER BY w.name, m.mode_order
            LIMIT ?
        """.trimIndent()

        fun queryDb(db: SQLiteDatabase) {
            db.rawQuery(sql, arrayOf(like, like, limit.toString())).use { c ->
                while (c.moveToNext()) {
                    result.add(
                        DbWeapon(
                            id = c.getString(0),
                            name = c.getString(1),
                            category = c.getString(2),
                            rank = c.getString(3),
                            usage = c.getString(4),
                            reqStr = c.getInt(5),
                            hit = c.getInt(6),
                            k = c.getInt(7),
                            c = c.getInt(8),
                            db = c.getInt(9),
                            price = if (c.isNull(10)) null else c.getInt(10)
                        )
                    )
                }
            }
        }
        queryDb(openMaster())
        queryDb(openRuntimeReadable())
        return result
    }

    /** 魔物検索（分類・レベル範囲・名前で高速絞り込み、マスタ＋拡張パック統合） */
    fun searchMonsters(
        query: String = "",
        category: String = "",
        minLv: Int = 1,
        maxLv: Int = 30
    ): List<DbMonster> {
        val list = mutableListOf<DbMonster>()
        val like = "%${query.trim()}%"
        val catArg = if (category.isBlank()) "%" else category
        val sql = """
            SELECT id, category, level, name, initiative, notoriety, weakness_val, weakness,
                   vit_res_base, mnd_res_base, core_part
            FROM monsters
            WHERE (name LIKE ? OR category LIKE ?)
              AND category LIKE ?
              AND level BETWEEN ? AND ?
            ORDER BY level, name
        """.trimIndent()

        fun queryDb(db: SQLiteDatabase) {
            db.rawQuery(sql, arrayOf(like, like, catArg, minLv.toString(), maxLv.toString())).use { c ->
                while (c.moveToNext()) {
                    val mId = c.getString(0)
                    val parts = loadMonsterParts(db, mId)
                    list.add(
                        DbMonster(
                            id = mId,
                            category = c.getString(1),
                            level = c.getInt(2),
                            name = c.getString(3),
                            initiative = if (c.isNull(4)) 0 else c.getInt(4),
                            notoriety = if (c.isNull(5)) 0 else c.getInt(5),
                            weaknessVal = if (c.isNull(6)) null else c.getInt(6),
                            weakness = c.getString(7) ?: "",
                            vitResBase = if (c.isNull(8)) 0 else c.getInt(8),
                            mndResBase = if (c.isNull(9)) 0 else c.getInt(9),
                            corePart = c.getString(10) ?: "本体",
                            parts = parts
                        )
                    )
                }
            }
        }
        queryDb(openMaster())
        queryDb(openRuntimeReadable())
        return list
    }

    private fun loadMonsterParts(db: SQLiteDatabase, monsterId: String): List<DbMonsterPart> {
        val parts = mutableListOf<DbMonsterPart>()
        db.rawQuery(
            """
            SELECT part_name, attack_method, hit_base, hit_fixed, damage_expr,
                   eva_base, eva_fixed, def_point, max_hp, max_mp
            FROM monster_parts WHERE monster_id = ? ORDER BY part_order
            """.trimIndent(),
            arrayOf(monsterId)
        ).use { c ->
            while (c.moveToNext()) {
                parts.add(
                    DbMonsterPart(
                        name = c.getString(0) ?: "本体",
                        attack = c.getString(1) ?: "",
                        hitBase = if (c.isNull(2)) null else c.getInt(2),
                        hitFixed = if (c.isNull(3)) null else c.getInt(3),
                        dmg = c.getString(4),
                        evaBase = if (c.isNull(5)) null else c.getInt(5),
                        evaFixed = if (c.isNull(6)) null else c.getInt(6),
                        def = if (c.isNull(7)) 0 else c.getInt(7),
                        hp = if (c.isNull(8)) 1 else c.getInt(8),
                        mp = if (c.isNull(9)) 0 else c.getInt(9)
                    )
                )
            }
        }
        return parts
    }

    /** ユーザー拡張パック＋戦闘セッション永続化用 Runtime DB */
    private class RuntimeDbHelper(context: Context) :
        SQLiteOpenHelper(context, "sw25_runtime.db", null, 1) {

        override fun onCreate(db: SQLiteDatabase) {
            // 1. 導入済み拡張データパック管理
            db.execSQL("""
                CREATE TABLE data_packs (
                    pack_id TEXT PRIMARY KEY,
                    name TEXT NOT NULL,
                    version TEXT NOT NULL,
                    source_book TEXT,
                    enabled INTEGER NOT NULL DEFAULT 1,
                    installed_at INTEGER NOT NULL
                )
            """)
            // 2. 拡張用オーバーレイテーブル（マスタと同スキーマ）
            db.execSQL("""
                CREATE TABLE weapons (
                    id TEXT PRIMARY KEY, pack_id TEXT NOT NULL, name TEXT NOT NULL,
                    sub_category TEXT, rank TEXT, price INTEGER, is_magical INTEGER DEFAULT 0,
                    weapon_types_json TEXT, description TEXT, ext_json TEXT DEFAULT '{}'
                )
            """)
            db.execSQL("""
                CREATE TABLE weapon_modes (
                    id INTEGER PRIMARY KEY AUTOINCREMENT, weapon_id TEXT NOT NULL,
                    mode_order INTEGER DEFAULT 0, usage TEXT, req_str INTEGER DEFAULT 0,
                    hit_mod INTEGER DEFAULT 0, power_k INTEGER DEFAULT 10,
                    crit_c INTEGER DEFAULT 10, extra_db INTEGER DEFAULT 0, range_m TEXT
                )
            """)
            db.execSQL("""
                CREATE TABLE monsters (
                    id TEXT PRIMARY KEY, pack_id TEXT NOT NULL, category TEXT NOT NULL,
                    level INTEGER NOT NULL, name TEXT NOT NULL, ref_page TEXT,
                    intelligence TEXT, perception TEXT, reaction TEXT, taint INTEGER DEFAULT 0,
                    languages TEXT, habitat TEXT, notoriety INTEGER, weakness_val INTEGER,
                    weakness TEXT, initiative INTEGER, move_ground INTEGER, move_other TEXT,
                    vit_res_base INTEGER, vit_res_fixed INTEGER, mnd_res_base INTEGER,
                    mnd_res_fixed INTEGER, core_part TEXT DEFAULT '本体',
                    description TEXT, ext_json TEXT DEFAULT '{}'
                )
            """)
            db.execSQL("""
                CREATE TABLE monster_parts (
                    id INTEGER PRIMARY KEY AUTOINCREMENT, monster_id TEXT NOT NULL,
                    part_order INTEGER DEFAULT 0, part_name TEXT NOT NULL,
                    attack_method TEXT, hit_base INTEGER, hit_fixed INTEGER,
                    damage_expr TEXT, eva_base INTEGER, eva_fixed INTEGER,
                    def_point INTEGER DEFAULT 0, max_hp INTEGER DEFAULT 1, max_mp INTEGER DEFAULT 0
                )
            """)
            // 3. 戦闘セッション永続化テーブル
            db.execSQL("""
                CREATE TABLE combat_sessions (
                    session_id TEXT PRIMARY KEY,
                    title TEXT NOT NULL,
                    round_num INTEGER NOT NULL DEFAULT 1,
                    phase TEXT NOT NULL DEFAULT 'prep',
                    grid_width INTEGER NOT NULL DEFAULT 15,
                    grid_height INTEGER NOT NULL DEFAULT 15,
                    state_json TEXT NOT NULL,
                    updated_at INTEGER NOT NULL
                )
            """)
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    }
}
