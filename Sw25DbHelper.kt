package com.example.sw25floating

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.FileOutputStream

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

    fun loadRaces(): List<SqlRace> {
        val out = mutableListOf<SqlRace>()
        openMaster().rawQuery(
            """
            SELECT id, name, taint, COALESCE(dice_a,'2d'), COALESCE(dice_b,'2d'),
                   COALESCE(dice_c,'2d'), COALESCE(dice_d,'2d'), COALESCE(dice_e,'2d'),
                   COALESCE(dice_f,'2d'), initial_languages_json, features_json
            FROM races ORDER BY rowid
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    SqlRace(
                        id = c.getString(0),
                        name = c.getString(1),
                        taint = c.getInt(2),
                        diceA = c.getString(3),
                        diceB = c.getString(4),
                        diceC = c.getString(5),
                        diceD = c.getString(6),
                        diceE = c.getString(7),
                        diceF = c.getString(8),
                        languagesJson = c.getString(9),
                        featuresJson = c.getString(10)
                    )
                )
            }
        }
        return out
    }

    fun searchWeapons(query: String = "", limit: Int = 300): List<SqlWeapon> {
        val result = mutableListOf<SqlWeapon>()
        val like = "%${query.trim()}%"
        val sql = """
            SELECT w.id, w.name, w.sub_category, COALESCE(w.rank, ''), m.usage,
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
                        SqlWeapon(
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

    fun searchArmors(query: String = "", limit: Int = 200): List<SqlArmor> {
        val result = mutableListOf<SqlArmor>()
        val like = "%${query.trim()}%"
        val sql = """
            SELECT id, name, sub_category, COALESCE(rank, ''), req_str, eva_mod, def_point, price
            FROM armors
            WHERE name LIKE ? OR sub_category LIKE ?
            ORDER BY name
            LIMIT ?
        """.trimIndent()

        fun queryDb(db: SQLiteDatabase) {
            db.rawQuery(sql, arrayOf(like, like, limit.toString())).use { c ->
                while (c.moveToNext()) {
                    result.add(
                        SqlArmor(
                            id = c.getString(0),
                            name = c.getString(1),
                            category = c.getString(2),
                            rank = c.getString(3),
                            reqStr = c.getInt(4),
                            eva = c.getInt(5),
                            def = c.getInt(6),
                            price = if (c.isNull(7)) null else c.getInt(7)
                        )
                    )
                }
            }
        }
        queryDb(openMaster())
        queryDb(openRuntimeReadable())
        return result
    }

    fun searchMagics(query: String = "", onlyWithPower: Boolean = false): List<SqlMagic> {
        val result = mutableListOf<SqlMagic>()
        val like = "%${query.trim()}%"
        val powerClause = if (onlyWithPower) "AND power_k IS NOT NULL" else ""
        val sql = """
            SELECT id, name, skill_category, level, mp_cost, power_k, crit_c,
                   COALESCE(range_shape, ''), COALESCE(target, ''), COALESCE(resistance, ''), COALESCE(summary, '')
            FROM magics
            WHERE (name LIKE ? OR skill_category LIKE ?) $powerClause
            ORDER BY skill_category, level, name
        """.trimIndent()

        openMaster().rawQuery(sql, arrayOf(like, like)).use { c ->
            while (c.moveToNext()) {
                result.add(
                    SqlMagic(
                        id = c.getString(0),
                        name = c.getString(1),
                        skillCategory = c.getString(2),
                        level = c.getInt(3),
                        mpCost = if (c.isNull(4)) null else c.getInt(4),
                        k = if (c.isNull(5)) null else c.getInt(5),
                        c = if (c.isNull(6)) null else c.getInt(6),
                        rangeShape = c.getString(7),
                        target = c.getString(8),
                        resistance = c.getString(9),
                        summary = c.getString(10)
                    )
                )
            }
        }
        return result
    }

    fun searchMonsters(
        query: String = "",
        category: String = "",
        minLv: Int = 0,
        maxLv: Int = 30,
        includeDetails: Boolean = false
    ): List<DbMonster> {
        val list = mutableListOf<DbMonster>()
        val like = "%${query.trim()}%"
        val catArg = if (category.isBlank()) "%" else category
        val sql = """
            SELECT id, category, level, name, initiative, notoriety, weakness_val,
                   COALESCE(weakness, ''), vit_res_base, mnd_res_base, core_part, COALESCE(ext_json, '{}')
            FROM monsters
            WHERE (name LIKE ? OR category LIKE ?)
              AND category LIKE ?
              AND level BETWEEN ? AND ?
            ORDER BY level, name
        """.trimIndent()

        fun queryDb(db: SQLiteDatabase, isMaster: Boolean) {
            db.rawQuery(sql, arrayOf(like, like, catArg, minLv.toString(), maxLv.toString())).use { c ->
                while (c.moveToNext()) {
                    val mId = c.getString(0)
                    list.add(
                        DbMonster(
                            id = mId,
                            category = c.getString(1),
                            level = c.getInt(2),
                            name = c.getString(3),
                            initiative = if (c.isNull(4)) null else c.getInt(4),
                            notoriety = if (c.isNull(5)) null else c.getInt(5),
                            weaknessVal = if (c.isNull(6)) null else c.getInt(6),
                            weakness = c.getString(7),
                            vitResBase = if (c.isNull(8)) null else c.getInt(8),
                            mndResBase = if (c.isNull(9)) null else c.getInt(9),
                            corePart = c.getString(10),
                            extJson = c.getString(11),
                            parts = loadMonsterParts(db, mId),
                            abilities = if (includeDetails && isMaster) loadMonsterAbilities(db, mId) else emptyList(),
                            spoils = if (includeDetails && isMaster) loadMonsterSpoils(db, mId) else emptyList()
                        )
                    )
                }
            }
        }
        queryDb(openMaster(), true)
        queryDb(openRuntimeReadable(), false)
        return list
    }

    private fun loadMonsterParts(db: SQLiteDatabase, monsterId: String): List<DbMonsterPart> {
        val parts = mutableListOf<DbMonsterPart>()
        db.rawQuery(
            """
            SELECT part_name, part_count, COALESCE(attack_method, ''), hit_base, hit_fixed,
                   damage_expr, eva_base, eva_fixed, def_point, max_hp, max_mp, is_core
            FROM monster_parts WHERE monster_id = ? ORDER BY part_order
            """.trimIndent(),
            arrayOf(monsterId)
        ).use { c ->
            while (c.moveToNext()) {
                parts.add(
                    DbMonsterPart(
                        name = c.getString(0),
                        partCount = c.getInt(1),
                        attack = c.getString(2),
                        hitBase = if (c.isNull(3)) null else c.getInt(3),
                        hitFixed = if (c.isNull(4)) null else c.getInt(4),
                        dmg = if (c.isNull(5)) null else c.getString(5),
                        evaBase = if (c.isNull(6)) null else c.getInt(6),
                        evaFixed = if (c.isNull(7)) null else c.getInt(7),
                        def = c.getInt(8),
                        hp = if (c.isNull(9)) null else c.getInt(9),
                        mp = c.getInt(10),
                        isCore = c.getInt(11) == 1
                    )
                )
            }
        }
        return parts
    }

    private fun loadMonsterAbilities(db: SQLiteDatabase, monsterId: String): List<DbMonsterAbility> {
        val list = mutableListOf<DbMonsterAbility>()
        db.rawQuery(
            "SELECT part_scope, action_type, name, COALESCE(description, '') FROM monster_abilities WHERE monster_id = ? ORDER BY id",
            arrayOf(monsterId)
        ).use { c ->
            while (c.moveToNext()) {
                list.add(DbMonsterAbility(c.getString(0), c.getString(1), c.getString(2), c.getString(3)))
            }
        }
        return list
    }

    private fun loadMonsterSpoils(db: SQLiteDatabase, monsterId: String): List<DbMonsterSpoil> {
        val list = mutableListOf<DbMonsterSpoil>()
        db.rawQuery(
            "SELECT COALESCE(roll_range, ''), item_text FROM monster_spoils WHERE monster_id = ? ORDER BY spoil_order",
            arrayOf(monsterId)
        ).use { c ->
            while (c.moveToNext()) {
                list.add(DbMonsterSpoil(c.getString(0), c.getString(1)))
            }
        }
        return list
    }

    private class RuntimeDbHelper(context: Context) :
        SQLiteOpenHelper(context, "sw25_runtime.db", null, 1) {

        override fun onCreate(db: SQLiteDatabase) {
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
            db.execSQL("""
                CREATE TABLE weapons (
                    id TEXT PRIMARY KEY, pack_id TEXT NOT NULL, name TEXT NOT NULL,
                    sub_category TEXT NOT NULL, rank TEXT, price INTEGER,
                    is_magical INTEGER NOT NULL DEFAULT 0, weapon_types_json TEXT NOT NULL DEFAULT '[]',
                    description TEXT, ext_json TEXT NOT NULL DEFAULT '{}'
                )
            """)
            db.execSQL("""
                CREATE TABLE weapon_modes (
                    id INTEGER PRIMARY KEY AUTOINCREMENT, weapon_id TEXT NOT NULL,
                    mode_order INTEGER NOT NULL DEFAULT 0, usage TEXT NOT NULL,
                    req_str INTEGER NOT NULL DEFAULT 0, hit_mod INTEGER NOT NULL DEFAULT 0,
                    power_k INTEGER NOT NULL DEFAULT 0, crit_c INTEGER NOT NULL DEFAULT 10,
                    extra_db INTEGER NOT NULL DEFAULT 0, range_m TEXT, ext_json TEXT NOT NULL DEFAULT '{}'
                )
            """)
            db.execSQL("""
                CREATE TABLE armors (
                    id TEXT PRIMARY KEY, pack_id TEXT NOT NULL, name TEXT NOT NULL,
                    sub_category TEXT NOT NULL, rank TEXT, req_str INTEGER NOT NULL DEFAULT 0,
                    eva_mod INTEGER NOT NULL DEFAULT 0, def_point INTEGER NOT NULL DEFAULT 0,
                    price INTEGER, is_magical INTEGER NOT NULL DEFAULT 0,
                    notes_json TEXT NOT NULL DEFAULT '[]', description TEXT, ext_json TEXT NOT NULL DEFAULT '{}'
                )
            """)
            db.execSQL("""
                CREATE TABLE monsters (
                    id TEXT PRIMARY KEY, pack_id TEXT NOT NULL, category TEXT NOT NULL,
                    level INTEGER NOT NULL, name TEXT NOT NULL, ref_page TEXT,
                    intelligence TEXT, perception TEXT, reaction TEXT, taint INTEGER NOT NULL DEFAULT 0,
                    languages TEXT, habitat TEXT, notoriety INTEGER, weakness_val INTEGER,
                    weakness TEXT, initiative INTEGER, move_ground INTEGER, move_other TEXT,
                    vit_res_base INTEGER, vit_res_fixed INTEGER, mnd_res_base INTEGER,
                    mnd_res_fixed INTEGER, part_count_spec TEXT, core_part TEXT NOT NULL DEFAULT '本体',
                    description TEXT, ext_json TEXT NOT NULL DEFAULT '{}'
                )
            """)
            db.execSQL("""
                CREATE TABLE monster_parts (
                    id INTEGER PRIMARY KEY AUTOINCREMENT, monster_id TEXT NOT NULL,
                    part_order INTEGER NOT NULL DEFAULT 0, part_name TEXT NOT NULL,
                    part_count INTEGER NOT NULL DEFAULT 1, attack_method TEXT,
                    hit_base INTEGER, hit_fixed INTEGER, damage_expr TEXT,
                    eva_base INTEGER, eva_fixed INTEGER, def_point INTEGER NOT NULL DEFAULT 0,
                    max_hp INTEGER, max_mp INTEGER NOT NULL DEFAULT 0,
                    is_core INTEGER NOT NULL DEFAULT 0, ext_json TEXT NOT NULL DEFAULT '{}'
                )
            """)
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
