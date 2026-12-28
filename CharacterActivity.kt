package com.example.sw25floating

import android.net.Uri
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.util.UUID

class CharacterActivity : AppCompatActivity() {

    private var currentId: String = ""
    private var characters: List<CharacterSheet> = emptyList()

    private lateinit var tvCharListInfo: TextView
    private lateinit var tvDerivedStats: TextView
    private lateinit var spBuildMode: Spinner
    private lateinit var spBuildRace: Spinner
    private lateinit var spBuildRole: Spinner

    // 基本・パーソナル
    private lateinit var etGroup: EditText
    private lateinit var etTags: EditText
    private lateinit var etName: EditText
    private lateinit var etAka: EditText
    private lateinit var etAkaRuby: EditText
    private lateinit var etPlayer: EditText
    private lateinit var etExp: EditText
    private lateinit var etMoney: EditText
    private lateinit var etDeposit: EditText
    private lateinit var etDebt: EditText
    private lateinit var etHonor: EditText
    private lateinit var etDishonor: EditText
    private lateinit var etRank: EditText
    private lateinit var etRegNote: EditText
    private lateinit var etRace: EditText
    private lateinit var etRaceAbility: EditText
    private lateinit var etAge: EditText
    private lateinit var etGender: EditText
    private lateinit var etSin: EditText
    private lateinit var etBirth: EditText
    private lateinit var etFaith: EditText

    // 能力値
    private lateinit var etTec: EditText
    private lateinit var etPhy: EditText
    private lateinit var etSpi: EditText
    private lateinit var etA: EditText
    private lateinit var etB: EditText
    private lateinit var etC: EditText
    private lateinit var etD: EditText
    private lateinit var etE: EditText
    private lateinit var etF: EditText
    private lateinit var etGrowA: EditText
    private lateinit var etGrowB: EditText
    private lateinit var etGrowC: EditText
    private lateinit var etGrowD: EditText
    private lateinit var etGrowE: EditText
    private lateinit var etGrowF: EditText
    private lateinit var etAddA: EditText
    private lateinit var etAddB: EditText
    private lateinit var etAddC: EditText
    private lateinit var etAddD: EditText
    private lateinit var etAddE: EditText
    private lateinit var etAddF: EditText
    private lateinit var etVitResistAdd: EditText
    private lateinit var etMndResistAdd: EditText
    private lateinit var etHpAdd: EditText
    private lateinit var etMpAdd: EditText

    private val skillInputs = mutableMapOf<String, EditText>()

    private lateinit var etCommonClasses: EditText
    private lateinit var etCombatFeats: EditText
    private lateinit var etMysticArts: EditText
    private lateinit var etCrafts: EditText
    private lateinit var etLanguages: EditText
    private lateinit var etStatusEffects: EditText
    private lateinit var etItems: EditText
    private lateinit var etHonorItems: EditText
    private lateinit var etAppearanceMemo: EditText
    private lateinit var etSessionHistory: EditText

    private lateinit var etWeaponName: AutoCompleteTextView
    private lateinit var etWeaponUsage: EditText
    private lateinit var etWeaponReqStr: EditText
    private lateinit var etWeaponHit: EditText
    private lateinit var etWeaponK: EditText
    private lateinit var etWeaponC: EditText
    private lateinit var etWeaponDb: EditText
    private lateinit var etWeaponCategory: EditText
    private lateinit var etWeaponNote: EditText
    private lateinit var etArmorName: AutoCompleteTextView
    private lateinit var etArmorCategory: EditText
    private lateinit var etArmorDef: EditText
    private lateinit var etArmorEva: EditText
    private lateinit var etAccessoriesText: EditText

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
            if (uri != null) {
                try {
                    val json = buildSheetFromUi().toJson().toString(2)
                    contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    Toast.makeText(this, "JSONをエクスポートしました", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "出力失敗: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                try {
                    val raw = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    if (!raw.isNullOrBlank()) {
                        val sheet = CharacterSheet.fromJson(JSONObject(raw))
                        characters = CharacterStore.upsert(this, sheet)
                        applySheetToUi(sheet)
                        refreshListInfo()
                        Toast.makeText(this, "「${sheet.characterName}」をインポートしました", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(this, "読込失敗: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_character)
        bindViews()
        GameDatabase.ensureLoaded(this)
        setupBuildSpinners()
        setupEquipmentDropdowns()

        characters = CharacterStore.loadAll(this)
        if (characters.isNotEmpty()) applySheetToUi(characters.first()) else applySheetToUi(CharacterSheet())
        refreshListInfo()

        findViewById<Button>(R.id.btn_run_auto_build).setOnClickListener { runAutoBuild() }
        findViewById<Button>(R.id.btn_recalc).setOnClickListener { updateDerivedStats(buildSheetFromUi()) }
        findViewById<Button>(R.id.btn_char_select).setOnClickListener { showCharacterPicker() }
        findViewById<Button>(R.id.btn_char_new).setOnClickListener {
            applySheetToUi(CharacterSheet(characterName = "新規キャラ"))
            Toast.makeText(this, "新規作成フォームを開きました", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btn_char_save).setOnClickListener {
            val sheet = buildSheetFromUi()
            characters = CharacterStore.upsert(this, sheet)
            refreshListInfo()
            updateDerivedStats(sheet)
            Toast.makeText(this, "「${sheet.characterName}」を保存しました", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btn_char_delete).setOnClickListener {
            if (currentId.isBlank()) return@setOnClickListener
            characters = CharacterStore.delete(this, currentId)
            if (characters.isNotEmpty()) applySheetToUi(characters.first()) else applySheetToUi(CharacterSheet())
            refreshListInfo()
            Toast.makeText(this, "削除しました", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btn_char_export).setOnClickListener {
            val name = etName.text.toString().trim().ifEmpty { "sw25_character" }
            exportLauncher.launch("${name}.json")
        }
        findViewById<Button>(R.id.btn_char_import).setOnClickListener {
            importLauncher.launch(arrayOf("application/json", "text/*"))
        }
        findViewById<Button>(R.id.btn_link_preset).setOnClickListener {
            val sheet = buildSheetFromUi()
            characters = CharacterStore.upsert(this, sheet)
            val weapon = sheet.weapons.first()
            val db = sheet.calcWeaponDb(weapon)
            val activeSlot = PresetStore.getActiveSlot(this)
            PresetStore.saveSlot(
                context = this,
                slot = activeSlot,
                name = "${sheet.characterName.take(4)}:${weapon.name.take(5)}",
                baseK = weapon.k,
                baseCritical = weapon.critical,
                baseDb = db,
                linkedCharacterId = sheet.id,
                linkedWeaponIndex = 0
            )
            Toast.makeText(
                this,
                "プリセット枠${activeSlot + 1}に紐付けました (k${weapon.k} @${weapon.critical} db$db)",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun setupBuildSpinners() {
        val modes = listOf(
            "① 能力値のみ（ダイス自動）",
            "② 能力値＋種族特徴・言語・穢れ",
            "③ おまかせ一括（技能・武器まで）"
        )
        spBuildMode.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, modes)

        val raceNames = CharacterDatabase.RACES.map { it.name }
        spBuildRace.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, raceNames)

        val roles = listOf("前衛戦士（ファイター）", "軽戦士（フェンサー）", "射手（シューター）", "魔法使い（ソーサラー）")
        spBuildRole.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, roles)
    }

    private fun setupEquipmentDropdowns() {
        // 武器：プルダウン表示＋手入力で部分一致検索
        val weaponAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            GameDatabase.weapons
        )
        etWeaponName.setAdapter(weaponAdapter)
        etWeaponName.threshold = 1
        etWeaponName.setOnClickListener { etWeaponName.showDropDown() }
        etWeaponName.setOnItemClickListener { parent, _, position, _ ->
            val w = parent.getItemAtPosition(position) as? DbWeapon ?: return@setOnItemClickListener
            etWeaponName.setText(w.name, false)
            etWeaponUsage.setText(w.usage)
            etWeaponReqStr.setText(w.reqStr.toString())
            etWeaponHit.setText(w.hit.toString())
            etWeaponK.setText(w.k.toString())
            etWeaponC.setText(w.c.toString())
            etWeaponDb.setText(w.db.toString())
            etWeaponCategory.setText(w.category)
            updateDerivedStats(buildSheetFromUi())
            Toast.makeText(this, "「${w.name}」の性能を反映しました", Toast.LENGTH_SHORT).show()
        }

        // 防具：プルダウン表示＋手入力で部分一致検索
        val armorAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            GameDatabase.armors
        )
        etArmorName.setAdapter(armorAdapter)
        etArmorName.threshold = 1
        etArmorName.setOnClickListener { etArmorName.showDropDown() }
        etArmorName.setOnItemClickListener { parent, _, position, _ ->
            val ar = parent.getItemAtPosition(position) as? DbArmor ?: return@setOnItemClickListener
            etArmorName.setText(ar.name, false)
            etArmorCategory.setText(ar.category)
            etArmorDef.setText(ar.def.toString())
            etArmorEva.setText(ar.eva.toString())
            Toast.makeText(this, "「${ar.name}」の性能を反映しました", Toast.LENGTH_SHORT).show()
        }
    }

    private fun runAutoBuild() {
        val mode = spBuildMode.selectedItemPosition
        val race = CharacterDatabase.RACES[spBuildRace.selectedItemPosition]
        val (tec, phy, spi) = CharacterDatabase.baseTecPhySpiFor(race.id)

        // ① 能力値ダイス自動ロール（すべてのモードで実行）
        etTec.setText(tec.toString())
        etPhy.setText(phy.toString())
        etSpi.setText(spi.toString())
        etA.setText(CharacterDatabase.rollDiceExpr(race.diceA).toString())
        etB.setText(CharacterDatabase.rollDiceExpr(race.diceB).toString())
        etC.setText(CharacterDatabase.rollDiceExpr(race.diceC).toString())
        etD.setText(CharacterDatabase.rollDiceExpr(race.diceD).toString())
        etE.setText(CharacterDatabase.rollDiceExpr(race.diceE).toString())
        etF.setText(CharacterDatabase.rollDiceExpr(race.diceF).toString())

        // ② 種族特徴・言語・穢れをセット
        if (mode >= 1) {
            etRace.setText(race.name)
            etRaceAbility.setText(race.features)
            etLanguages.setText(race.languages)
            etSin.setText(race.sin.toString())
        }

        // ③ おまかせ一括（技能・メイン武器までセット）
        if (mode >= 2) {
            val role = spBuildRole.selectedItem.toString()
            val preset = CharacterDatabase.buildPresetForRole(role)
            val weapon = preset.weapon
            skillInputs.values.forEach { it.setText("0") }
            preset.skills.forEach { (k, v) -> skillInputs[k]?.setText(v.toString()) }
            etWeaponName.setText(weapon.name, false)
            etWeaponUsage.setText(weapon.usage)
            etWeaponReqStr.setText(weapon.reqStr.toString())
            etWeaponK.setText(weapon.k.toString())
            etWeaponC.setText(weapon.critical.toString())
            etWeaponDb.setText(weapon.extraDb.toString())
            etWeaponCategory.setText(weapon.category)
        }

        val updated = buildSheetFromUi()
        updateDerivedStats(updated)
        Toast.makeText(this, "「${race.name}」でビルドを実行しました", Toast.LENGTH_SHORT).show()
    }

    private fun bindViews() {
        tvCharListInfo = findViewById(R.id.tv_char_list_info)
        tvDerivedStats = findViewById(R.id.tv_derived_stats)
        spBuildMode = findViewById(R.id.sp_build_mode)
        spBuildRace = findViewById(R.id.sp_build_race)
        spBuildRole = findViewById(R.id.sp_build_role)

        etGroup = findViewById(R.id.et_char_group)
        etTags = findViewById(R.id.et_char_tags)
        etName = findViewById(R.id.et_char_name)
        etAka = findViewById(R.id.et_char_aka)
        etAkaRuby = findViewById(R.id.et_char_aka_ruby)
        etPlayer = findViewById(R.id.et_char_player)
        etExp = findViewById(R.id.et_char_exp)
        etMoney = findViewById(R.id.et_char_money)
        etDeposit = findViewById(R.id.et_char_deposit)
        etDebt = findViewById(R.id.et_char_debt)
        etHonor = findViewById(R.id.et_char_honor)
        etDishonor = findViewById(R.id.et_char_dishonor)
        etRank = findViewById(R.id.et_char_rank)
        etRegNote = findViewById(R.id.et_char_reg_note)
        etRace = findViewById(R.id.et_char_race)
        etRaceAbility = findViewById(R.id.et_char_race_ability)
        etAge = findViewById(R.id.et_char_age)
        etGender = findViewById(R.id.et_char_gender)
        etSin = findViewById(R.id.et_char_sin)
        etBirth = findViewById(R.id.et_char_birth)
        etFaith = findViewById(R.id.et_char_faith)

        etTec = findViewById(R.id.et_stt_tec)
        etPhy = findViewById(R.id.et_stt_phy)
        etSpi = findViewById(R.id.et_stt_spi)
        etA = findViewById(R.id.et_stt_a)
        etB = findViewById(R.id.et_stt_b)
        etC = findViewById(R.id.et_stt_c)
        etD = findViewById(R.id.et_stt_d)
        etE = findViewById(R.id.et_stt_e)
        etF = findViewById(R.id.et_stt_f)
        etGrowA = findViewById(R.id.et_grow_a)
        etGrowB = findViewById(R.id.et_grow_b)
        etGrowC = findViewById(R.id.et_grow_c)
        etGrowD = findViewById(R.id.et_grow_d)
        etGrowE = findViewById(R.id.et_grow_e)
        etGrowF = findViewById(R.id.et_grow_f)
        etAddA = findViewById(R.id.et_add_a)
        etAddB = findViewById(R.id.et_add_b)
        etAddC = findViewById(R.id.et_add_c)
        etAddD = findViewById(R.id.et_add_d)
        etAddE = findViewById(R.id.et_add_e)
        etAddF = findViewById(R.id.et_add_f)
        etVitResistAdd = findViewById(R.id.et_vit_resist_add)
        etMndResistAdd = findViewById(R.id.et_mnd_resist_add)
        etHpAdd = findViewById(R.id.et_hp_add)
        etMpAdd = findViewById(R.id.et_mp_add)

        skillInputs["lvFig"] = findViewById(R.id.et_lv_fig)
        skillInputs["lvGra"] = findViewById(R.id.et_lv_gra)
        skillInputs["lvBat"] = findViewById(R.id.et_lv_bat)
        skillInputs["lvVit"] = findViewById(R.id.et_lv_vit)
        skillInputs["lvFen"] = findViewById(R.id.et_lv_fen)
        skillInputs["lvSho"] = findViewById(R.id.et_lv_sho)
        skillInputs["lvSor"] = findViewById(R.id.et_lv_sor)
        skillInputs["lvCon"] = findViewById(R.id.et_lv_con)
        skillInputs["lvPri"] = findViewById(R.id.et_lv_pri)
        skillInputs["lvMag"] = findViewById(R.id.et_lv_mag)
        skillInputs["lvFai"] = findViewById(R.id.et_lv_fai)
        skillInputs["lvDru"] = findViewById(R.id.et_lv_dru)
        skillInputs["lvDem"] = findViewById(R.id.et_lv_dem)
        skillInputs["lvAby"] = findViewById(R.id.et_lv_aby)
        skillInputs["lvBib"] = findViewById(R.id.et_lv_bib)
        skillInputs["lvWit"] = findViewById(R.id.et_lv_wit)
        skillInputs["lvSco"] = findViewById(R.id.et_lv_sco)
        skillInputs["lvRan"] = findViewById(R.id.et_lv_ran)
        skillInputs["lvSag"] = findViewById(R.id.et_lv_sag)
        skillInputs["lvEnh"] = findViewById(R.id.et_lv_enh)
        skillInputs["lvBar"] = findViewById(R.id.et_lv_bar)
        skillInputs["lvRid"] = findViewById(R.id.et_lv_rid)
        skillInputs["lvAlc"] = findViewById(R.id.et_lv_alc)
        skillInputs["lvGeo"] = findViewById(R.id.et_lv_geo)
        skillInputs["lvWar"] = findViewById(R.id.et_lv_war)
        skillInputs["lvDar"] = findViewById(R.id.et_lv_dar)
        skillInputs["lvPhy"] = findViewById(R.id.et_lv_phy)

        etCommonClasses = findViewById(R.id.et_common_classes)
        etCombatFeats = findViewById(R.id.et_combat_feats)
        etMysticArts = findViewById(R.id.et_mystic_arts)
        etCrafts = findViewById(R.id.et_crafts)
        etLanguages = findViewById(R.id.et_languages)
        etStatusEffects = findViewById(R.id.et_status_effects)
        etItems = findViewById(R.id.et_items)
        etHonorItems = findViewById(R.id.et_honor_items)
        etAppearanceMemo = findViewById(R.id.et_appearance_memo)
        etSessionHistory = findViewById(R.id.et_session_history)

        etWeaponName = findViewById(R.id.et_weapon_name)
        etWeaponUsage = findViewById(R.id.et_weapon_usage)
        etWeaponReqStr = findViewById(R.id.et_weapon_req_str)
        etWeaponHit = findViewById(R.id.et_weapon_hit)
        etWeaponK = findViewById(R.id.et_weapon_k)
        etWeaponC = findViewById(R.id.et_weapon_c)
        etWeaponDb = findViewById(R.id.et_weapon_db)
        etWeaponCategory = findViewById(R.id.et_weapon_category)
        etWeaponNote = findViewById(R.id.et_weapon_note)
        etArmorName = findViewById(R.id.et_armor_name)
        etArmorCategory = findViewById(R.id.et_armor_category)
        etArmorDef = findViewById(R.id.et_armor_def)
        etArmorEva = findViewById(R.id.et_armor_eva)
        etAccessoriesText = findViewById(R.id.et_accessories_text)
    }

    private fun refreshListInfo() {
        tvCharListInfo.text = "保存済みキャラ: ${characters.size}名"
    }

    private fun showCharacterPicker() {
        if (characters.isEmpty()) {
            Toast.makeText(this, "保存済みキャラクターがいません", Toast.LENGTH_SHORT).show()
            return
        }
        val names = characters.map { "${it.characterName}（Lv.${it.adventurerLevel()} / ${it.race}）" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("キャラクター選択")
            .setItems(names) { _, which -> applySheetToUi(characters[which]) }
            .show()
    }

    private fun applySheetToUi(s: CharacterSheet) {
        currentId = s.id
        etGroup.setText(s.group)
        etTags.setText(s.tags)
        etName.setText(s.characterName)
        etAka.setText(s.aka)
        etAkaRuby.setText(s.akaRuby)
        etPlayer.setText(s.playerName)
        etExp.setText(s.exp.toString())
        etMoney.setText(s.money.toString())
        etDeposit.setText(s.deposit.toString())
        etDebt.setText(s.debt.toString())
        etHonor.setText(s.honor.toString())
        etDishonor.setText(s.dishonor.toString())
        etRank.setText(s.adventurerRank)
        etRegNote.setText(s.regulationNote)
        etRace.setText(s.race)
        etRaceAbility.setText(s.raceAbility)
        etAge.setText(s.age)
        etGender.setText(s.gender)
        etSin.setText(s.sin.toString())
        etBirth.setText(s.birth)
        etFaith.setText(s.faith)

        etTec.setText(s.sttBaseTec.toString())
        etPhy.setText(s.sttBasePhy.toString())
        etSpi.setText(s.sttBaseSpi.toString())
        etA.setText(s.sttBaseA.toString())
        etB.setText(s.sttBaseB.toString())
        etC.setText(s.sttBaseC.toString())
        etD.setText(s.sttBaseD.toString())
        etE.setText(s.sttBaseE.toString())
        etF.setText(s.sttBaseF.toString())
        etGrowA.setText(s.sttGrowA.toString())
        etGrowB.setText(s.sttGrowB.toString())
        etGrowC.setText(s.sttGrowC.toString())
        etGrowD.setText(s.sttGrowD.toString())
        etGrowE.setText(s.sttGrowE.toString())
        etGrowF.setText(s.sttGrowF.toString())
        etAddA.setText(s.sttAddA.toString())
        etAddB.setText(s.sttAddB.toString())
        etAddC.setText(s.sttAddC.toString())
        etAddD.setText(s.sttAddD.toString())
        etAddE.setText(s.sttAddE.toString())
        etAddF.setText(s.sttAddF.toString())
        etVitResistAdd.setText(s.vitResistAdd.toString())
        etMndResistAdd.setText(s.mndResistAdd.toString())
        etHpAdd.setText(s.hpAdd.toString())
        etMpAdd.setText(s.mpAdd.toString())

        skillInputs.forEach { (key, editText) -> editText.setText(s.skillLevel(key).toString()) }

        etCommonClasses.setText(s.commonClassesText)
        etCombatFeats.setText(s.combatFeatsText)
        etMysticArts.setText(s.mysticArtsText)
        etCrafts.setText(s.craftsText)
        etLanguages.setText(s.languagesText)
        etStatusEffects.setText(s.statusEffectNote)
        etItems.setText(s.itemsText)
        etHonorItems.setText(s.honorItemsText)
        etAppearanceMemo.setText(s.appearanceMemo)
        etSessionHistory.setText(s.sessionHistoryText)

        val w = s.weapons.firstOrNull() ?: WeaponEntry()
        etWeaponName.setText(w.name, false)
        etWeaponUsage.setText(w.usage)
        etWeaponReqStr.setText(w.reqStr.toString())
        etWeaponHit.setText(w.hitMod.toString())
        etWeaponK.setText(w.k.toString())
        etWeaponC.setText(w.critical.toString())
        etWeaponDb.setText(w.extraDb.toString())
        etWeaponCategory.setText(w.category)
        etWeaponNote.setText(w.note)

        val ar = s.armors.firstOrNull() ?: ArmorEntry()
        etArmorName.setText(ar.name, false)
        etArmorCategory.setText(ar.category)
        etArmorDef.setText(ar.defPoint.toString())
        etArmorEva.setText(ar.evaMod.toString())

        etAccessoriesText.setText(
            s.accessories.joinToString("\n") { "${it.slot}: ${it.name}" + if (it.note.isNotBlank()) " (${it.note})" else "" }
        )
        updateDerivedStats(s)
    }

    private fun buildSheetFromUi(): CharacterSheet {
        fun EditText.num(): Int = text.toString().toIntOrNull() ?: 0
        fun EditText.str(): String = text.toString().trim()

        val skillsMap = mutableMapOf<String, Int>()
        skillInputs.forEach { (key, editText) ->
            val v = editText.num()
            if (v > 0) skillsMap[key] = v
        }

        val mainSkill = listOf("lvFig", "lvGra", "lvBat", "lvFen", "lvSho")
            .maxByOrNull { skillsMap[it] ?: 0 } ?: "lvFig"

        val weapon = WeaponEntry(
            name = etWeaponName.str().ifEmpty { "武器" },
            usage = etWeaponUsage.str().ifEmpty { "1H" },
            reqStr = etWeaponReqStr.num(),
            hitMod = etWeaponHit.num(),
            k = etWeaponK.num().coerceIn(0, 100),
            critical = etWeaponC.num().coerceAtLeast(3),
            extraDb = etWeaponDb.num(),
            category = etWeaponCategory.str().ifEmpty { "ソード" },
            skillKey = mainSkill,
            note = etWeaponNote.str()
        )
        val armor = ArmorEntry(
            name = etArmorName.str(),
            category = etArmorCategory.str().ifEmpty { "非金属鎧" },
            defPoint = etArmorDef.num(),
            evaMod = etArmorEva.num()
        )
        val accList = etAccessoriesText.str().lines()
            .filter { it.isNotBlank() }
            .map { line ->
                val parts = line.split(":", limit = 2)
                if (parts.size == 2) AccessoryEntry(parts[0].trim(), parts[1].trim())
                else AccessoryEntry("他", line.trim())
            }
            .ifEmpty { CharacterSheet.defaultAccessories() }

        return CharacterSheet(
            id = currentId.ifBlank { UUID.randomUUID().toString() },
            group = etGroup.str().ifEmpty { "pc" },
            tags = etTags.str(),
            characterName = etName.str().ifEmpty { "名称未入力" },
            aka = etAka.str(),
            akaRuby = etAkaRuby.str(),
            playerName = etPlayer.str(),
            exp = etExp.num().let { if (it == 0) 3000 else it },
            money = etMoney.num(),
            deposit = etDeposit.num(),
            debt = etDebt.num(),
            honor = etHonor.num(),
            dishonor = etDishonor.num(),
            adventurerRank = etRank.str(),
            regulationNote = etRegNote.str(),
            race = etRace.str().ifEmpty { "人間" },
            raceAbility = etRaceAbility.str(),
            age = etAge.str(),
            gender = etGender.str(),
            sin = etSin.num(),
            birth = etBirth.str(),
            faith = etFaith.str(),
            sttBaseTec = etTec.num(),
            sttBasePhy = etPhy.num(),
            sttBaseSpi = etSpi.num(),
            sttBaseA = etA.num(),
            sttBaseB = etB.num(),
            sttBaseC = etC.num(),
            sttBaseD = etD.num(),
            sttBaseE = etE.num(),
            sttBaseF = etF.num(),
            sttGrowA = etGrowA.num(),
            sttGrowB = etGrowB.num(),
            sttGrowC = etGrowC.num(),
            sttGrowD = etGrowD.num(),
            sttGrowE = etGrowE.num(),
            sttGrowF = etGrowF.num(),
            sttAddA = etAddA.num(),
            sttAddB = etAddB.num(),
            sttAddC = etAddC.num(),
            sttAddD = etAddD.num(),
            sttAddE = etAddE.num(),
            sttAddF = etAddF.num(),
            vitResistAdd = etVitResistAdd.num(),
            mndResistAdd = etMndResistAdd.num(),
            hpAdd = etHpAdd.num(),
            mpAdd = etMpAdd.num(),
            skills = skillsMap,
            commonClassesText = etCommonClasses.str(),
            combatFeatsText = etCombatFeats.str(),
            mysticArtsText = etMysticArts.str(),
            craftsText = etCrafts.str(),
            languagesText = etLanguages.str(),
            statusEffectNote = etStatusEffects.str(),
            itemsText = etItems.str(),
            honorItemsText = etHonorItems.str(),
            appearanceMemo = etAppearanceMemo.str(),
            sessionHistoryText = etSessionHistory.str(),
            weapons = listOf(weapon),
            armors = listOf(armor),
            accessories = accList
        )
    }

    private fun updateDerivedStats(s: CharacterSheet) {
        val w = s.weapons.first()
        tvDerivedStats.text =
            "冒険者Lv: ${s.adventurerLevel()}  |  HP: ${s.maxHp()}  |  MP: ${s.maxMp()}\n" +
                "生命抵抗: ${s.vitResist()}  |  精神抵抗: ${s.mndResist()}  |  魔物知識: ${s.monsterKnowledge()}  |  先制: ${s.initiative()}\n" +
                "器用:${s.dex()}(B+${s.dexB()}) 敏捷:${s.agi()}(B+${s.agiB()}) 筋力:${s.str()}(B+${s.strB()})\n" +
                "生命:${s.vit()}(B+${s.vitB()}) 知力:${s.intel()}(B+${s.intB()}) 精神:${s.mnd()}(B+${s.mndB()})\n" +
                "移動力: 制限${s.limitMove()}m / 通常${s.moveSpeed()}m / 全力${s.dashMove()}m\n" +
                "武器抽出 → k【${w.k}】 @【${w.critical}】 db【${s.calcWeaponDb(w)}】"
    }
}
