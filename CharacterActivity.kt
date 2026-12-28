package com.example.sw25floating

import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject

class CharacterActivity : AppCompatActivity() {

    private var currentId: String = ""
    private var characters: List<CharacterSheet> = emptyList()

    private lateinit var tvCharListInfo: TextView
    private lateinit var tvDerivedStats: TextView

    private lateinit var etName: EditText
    private lateinit var etRace: EditText
    private lateinit var etPlayer: EditText
    private lateinit var etTec: EditText
    private lateinit var etPhy: EditText
    private lateinit var etSpi: EditText
    private lateinit var etA: EditText
    private lateinit var etB: EditText
    private lateinit var etC: EditText
    private lateinit var etD: EditText
    private lateinit var etE: EditText
    private lateinit var etF: EditText
    private lateinit var etLvFig: EditText
    private lateinit var etLvGra: EditText
    private lateinit var etLvFen: EditText
    private lateinit var etLvSho: EditText
    private lateinit var etLvSor: EditText
    private lateinit var etLvSco: EditText
    private lateinit var etWeaponName: EditText
    private lateinit var etWeaponK: EditText
    private lateinit var etWeaponC: EditText
    private lateinit var etWeaponDb: EditText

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

        tvCharListInfo = findViewById(R.id.tv_char_list_info)
        tvDerivedStats = findViewById(R.id.tv_derived_stats)

        etName = findViewById(R.id.et_char_name)
        etRace = findViewById(R.id.et_char_race)
        etPlayer = findViewById(R.id.et_char_player)
        etTec = findViewById(R.id.et_stt_tec)
        etPhy = findViewById(R.id.et_stt_phy)
        etSpi = findViewById(R.id.et_stt_spi)
        etA = findViewById(R.id.et_stt_a)
        etB = findViewById(R.id.et_stt_b)
        etC = findViewById(R.id.et_stt_c)
        etD = findViewById(R.id.et_stt_d)
        etE = findViewById(R.id.et_stt_e)
        etF = findViewById(R.id.et_stt_f)
        etLvFig = findViewById(R.id.et_lv_fig)
        etLvGra = findViewById(R.id.et_lv_gra)
        etLvFen = findViewById(R.id.et_lv_fen)
        etLvSho = findViewById(R.id.et_lv_sho)
        etLvSor = findViewById(R.id.et_lv_sor)
        etLvSco = findViewById(R.id.et_lv_sco)
        etWeaponName = findViewById(R.id.et_weapon_name)
        etWeaponK = findViewById(R.id.et_weapon_k)
        etWeaponC = findViewById(R.id.et_weapon_c)
        etWeaponDb = findViewById(R.id.et_weapon_db)

        characters = CharacterStore.loadAll(this)
        if (characters.isNotEmpty()) {
            applySheetToUi(characters.first())
        } else {
            applySheetToUi(CharacterSheet())
        }
        refreshListInfo()

        findViewById<Button>(R.id.btn_char_select).setOnClickListener { showCharacterPicker() }
        findViewById<Button>(R.id.btn_char_new).setOnClickListener {
            val fresh = CharacterSheet(characterName = "新規キャラ")
            applySheetToUi(fresh)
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
            .setItems(names) { _, which ->
                applySheetToUi(characters[which])
            }
            .show()
    }

    private fun applySheetToUi(s: CharacterSheet) {
        currentId = s.id
        etName.setText(s.characterName)
        etRace.setText(s.race)
        etPlayer.setText(s.playerName)
        etTec.setText(s.sttBaseTec.toString())
        etPhy.setText(s.sttBasePhy.toString())
        etSpi.setText(s.sttBaseSpi.toString())
        etA.setText(s.sttBaseA.toString())
        etB.setText(s.sttBaseB.toString())
        etC.setText(s.sttBaseC.toString())
        etD.setText(s.sttBaseD.toString())
        etE.setText(s.sttBaseE.toString())
        etF.setText(s.sttBaseF.toString())
        etLvFig.setText(s.skillLevel("lvFig").toString())
        etLvGra.setText(s.skillLevel("lvGra").toString())
        etLvFen.setText(s.skillLevel("lvFen").toString())
        etLvSho.setText(s.skillLevel("lvSho").toString())
        etLvSor.setText(s.skillLevel("lvSor").toString())
        etLvSco.setText(s.skillLevel("lvSco").toString())
        val w = s.weapons.firstOrNull() ?: WeaponEntry()
        etWeaponName.setText(w.name)
        etWeaponK.setText(w.k.toString())
        etWeaponC.setText(w.critical.toString())
        etWeaponDb.setText(w.extraDb.toString())
        updateDerivedStats(s)
    }

    private fun buildSheetFromUi(): CharacterSheet {
        fun EditText.num(): Int = text.toString().toIntOrNull() ?: 0
        val skills = mutableMapOf<String, Int>()
        if (etLvFig.num() > 0) skills["lvFig"] = etLvFig.num()
        if (etLvGra.num() > 0) skills["lvGra"] = etLvGra.num()
        if (etLvFen.num() > 0) skills["lvFen"] = etLvFen.num()
        if (etLvSho.num() > 0) skills["lvSho"] = etLvSho.num()
        if (etLvSor.num() > 0) skills["lvSor"] = etLvSor.num()
        if (etLvSco.num() > 0) skills["lvSco"] = etLvSco.num()

        val mainSkill = when {
            etLvFig.num() >= maxOf(etLvGra.num(), etLvFen.num(), etLvSho.num()) -> "lvFig"
            etLvGra.num() >= maxOf(etLvFen.num(), etLvSho.num()) -> "lvGra"
            etLvFen.num() >= etLvSho.num() -> "lvFen"
            else -> "lvSho"
        }

        val weapon = WeaponEntry(
            name = etWeaponName.text.toString().trim().ifEmpty { "武器" },
            skillKey = mainSkill,
            k = etWeaponK.num().coerceIn(0, 100),
            critical = etWeaponC.num().coerceAtLeast(3),
            extraDb = etWeaponDb.num()
        )

        return CharacterSheet(
            id = currentId.ifBlank { java.util.UUID.randomUUID().toString() },
            characterName = etName.text.toString().trim().ifEmpty { "名称未入力" },
            race = etRace.text.toString().trim().ifEmpty { "人間" },
            playerName = etPlayer.text.toString().trim(),
            sttBaseTec = etTec.num(),
            sttBasePhy = etPhy.num(),
            sttBaseSpi = etSpi.num(),
            sttBaseA = etA.num(),
            sttBaseB = etB.num(),
            sttBaseC = etC.num(),
            sttBaseD = etD.num(),
            sttBaseE = etE.num(),
            sttBaseF = etF.num(),
            skills = skills,
            weapons = listOf(weapon)
        )
    }

    private fun updateDerivedStats(s: CharacterSheet) {
        val w = s.weapons.first()
        tvDerivedStats.text =
            "冒険者Lv:${s.adventurerLevel()}  HP:${s.maxHp()}  MP:${s.maxMp()}  生命抵抗:${s.vitResist()}  精神抵抗:${s.mndResist()}\n" +
                "器:${s.dex()}(+${s.dexB()}) 敏:${s.agi()}(+${s.agiB()}) 筋:${s.str()}(+${s.strB()}) 生:${s.vit()}(+${s.vitB()}) 知:${s.intel()}(+${s.intB()}) 精:${s.mnd()}(+${s.mndB()})\n" +
                "武器抽出値 → k【${w.k}】@【${w.critical}】db【${s.calcWeaponDb(w)}】"
    }
}
