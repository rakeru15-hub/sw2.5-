package com.example.sw25floating

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var calculator: RatingCalculator
    private lateinit var tvPermissionStatus: TextView
    private lateinit var btnOverlayPermission: Button
    private lateinit var btnStartFloating: Button
    private lateinit var btnStopFloating: Button
    private lateinit var etRating: EditText
    private lateinit var etCrit: EditText
    private lateinit var etDb: EditText
    private lateinit var btnCalc: Button
    private lateinit var tvResult: TextView
    private lateinit var tvDetail: TextView

    private lateinit var tvSelectedPreset: TextView
    private lateinit var presetButtons: List<Button>
    private lateinit var btnPresetSave: Button
    private lateinit var btnPresetRename: Button
    private lateinit var btnPresetDelete: Button

    private var presets: List<CalcPreset> = emptyList()
    private var activeSlot: Int = 0

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            startOverlayService()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        calculator = RatingCalculator(this)

        tvPermissionStatus = findViewById(R.id.tv_permission_status)
        btnOverlayPermission = findViewById(R.id.btn_overlay_permission)
        btnStartFloating = findViewById(R.id.btn_start_floating)
        btnStopFloating = findViewById(R.id.btn_stop_floating)
        etRating = findViewById(R.id.et_rating)
        etCrit = findViewById(R.id.et_crit)
        etDb = findViewById(R.id.et_db)
        btnCalc = findViewById(R.id.btn_calc)
        tvResult = findViewById(R.id.tv_result)
        tvDetail = findViewById(R.id.tv_detail)

        tvSelectedPreset = findViewById(R.id.tv_selected_preset)
        presetButtons = listOf(
            findViewById(R.id.btn_preset_0),
            findViewById(R.id.btn_preset_1),
            findViewById(R.id.btn_preset_2),
            findViewById(R.id.btn_preset_3),
            findViewById(R.id.btn_preset_4),
            findViewById(R.id.btn_preset_5)
        )
        btnPresetSave = findViewById(R.id.btn_preset_save)
        btnPresetRename = findViewById(R.id.btn_preset_rename)
        btnPresetDelete = findViewById(R.id.btn_preset_delete)

        val prefs = getSharedPreferences(FloatingCalcService.PREFS_NAME, MODE_PRIVATE)
        etRating.setText(prefs.getString(FloatingCalcService.KEY_RATING, "25"))
        etCrit.setText(prefs.getString(FloatingCalcService.KEY_CRIT, "5"))
        etDb.setText(prefs.getString(FloatingCalcService.KEY_DB, "5"))

        reloadPresets()

        presetButtons.forEachIndexed { index, button ->
            button.setOnClickListener {
                activeSlot = index
                PresetStore.setActiveSlot(this, index)
                val preset = presets[index]
                if (!preset.isEmpty) {
                    etRating.setText(preset.effectiveK().toString())
                    etCrit.setText(preset.effectiveCritical().toString())
                    etDb.setText(preset.effectiveDb().toString())
                    saveInputs()
                    Toast.makeText(this, "「${preset.displayTitle()}」を読込", Toast.LENGTH_SHORT).show()
                }
                refreshPresetUi()
            }
        }

        btnPresetSave.setOnClickListener {
            saveCurrentToActiveSlot()
        }

        btnPresetRename.setOnClickListener {
            showRenameDialog(activeSlot)
        }

        btnPresetDelete.setOnClickListener {
            val target = presets[activeSlot]
            if (target.isEmpty) {
                Toast.makeText(this, "この枠はすでに空です", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            AlertDialog.Builder(this)
                .setTitle("プリセット削除")
                .setMessage("「${target.displayTitle()}」を初期化しますか？")
                .setPositiveButton("削除") { _, _ ->
                    presets = PresetStore.deleteSlot(this, activeSlot)
                    refreshPresetUi()
                    Toast.makeText(this, "枠${activeSlot + 1}を初期化しました", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("キャンセル", null)
                .show()
        }

        btnOverlayPermission.setOnClickListener {
            openOverlayPermissionSettings()
        }

        btnStartFloating.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "先に「他のアプリの上に表示」を許可してください", Toast.LENGTH_SHORT).show()
                openOverlayPermissionSettings()
                return@setOnClickListener
            }
            saveInputs()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                startOverlayService()
            }
        }

        btnStopFloating.setOnClickListener {
            stopService(Intent(this, FloatingCalcService::class.java))
            Toast.makeText(this, "フロート表示を終了しました", Toast.LENGTH_SHORT).show()
        }

        val btnOpenCharacters: Button = findViewById(R.id.btn_open_characters)
        btnOpenCharacters.setOnClickListener {
            startActivity(Intent(this, CharacterActivity::class.java))
        }

        val btnOpenCombat: Button = findViewById(R.id.btn_open_combat)
        btnOpenCombat.setOnClickListener {
            startActivity(Intent(this, CombatActivity::class.java))
        }

        btnCalc.setOnClickListener {
            runCalculation()
        }
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
        reloadPresets()
    }

    private fun reloadPresets() {
        presets = PresetStore.loadAll(this)
        activeSlot = PresetStore.getActiveSlot(this)
        refreshPresetUi()
    }

    private fun refreshPresetUi() {
        presets.forEachIndexed { index, preset ->
            val btn = presetButtons[index]
            btn.text = preset.displayTitle()
            val bgColor = if (index == activeSlot) {
                ContextCompat.getColor(this, R.color.accent_blue)
            } else {
                ContextCompat.getColor(this, R.color.surface_input)
            }
            btn.setBackgroundColor(bgColor)
            btn.setTextColor(
                ContextCompat.getColor(
                    this,
                    if (index == activeSlot || !preset.isEmpty) R.color.text_primary else R.color.text_secondary
                )
            )
        }
        val current = presets.getOrNull(activeSlot)
        tvSelectedPreset.text = if (current == null || current.isEmpty) {
            "選択中: 枠${activeSlot + 1}（未保存）"
        } else {
            "選択中: ${current.displayTitle()}  [k${current.effectiveK()} @${current.effectiveCritical()} db${current.effectiveDb()}]"
        }
    }

    private fun saveCurrentToActiveSlot() {
        val k = etRating.text.toString().toIntOrNull()
        val c = etCrit.text.toString().toIntOrNull()
        val db = etDb.text.toString().toIntOrNull()
        if (k == null || c == null || db == null) {
            Toast.makeText(this, "数値を正しく入力してください", Toast.LENGTH_SHORT).show()
            return
        }
        val existing = presets[activeSlot]
        presets = PresetStore.saveSlot(
            context = this,
            slot = activeSlot,
            name = existing.displayTitle(),
            baseK = k,
            baseCritical = c,
            baseDb = db,
            modifiers = existing.modifiers
        )
        saveInputs()
        refreshPresetUi()
        Toast.makeText(this, "枠${activeSlot + 1}に保存しました", Toast.LENGTH_SHORT).show()
    }

    private fun showRenameDialog(slot: Int) {
        val current = presets[slot]
        val input = EditText(this).apply {
            setText(if (current.isEmpty) "" else current.name)
            hint = "例: ロングソード / ファイアボール"
            setSingleLine()
        }
        AlertDialog.Builder(this)
            .setTitle("枠${slot + 1}の名前変更")
            .setView(input)
            .setPositiveButton("決定") { _, _ ->
                presets = PresetStore.renameSlot(this, slot, input.text.toString())
                refreshPresetUi()
            }
            .setNegativeButton("キャンセル", null)
            .show()
    }

    private fun updatePermissionStatus() {
        val granted = Settings.canDrawOverlays(this)
        if (granted) {
            tvPermissionStatus.text = "他のアプリの上に表示：許可済み"
            tvPermissionStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_green))
            btnOverlayPermission.text = "権限設定を開く"
        } else {
            tvPermissionStatus.text = "他のアプリの上に表示：未許可"
            tvPermissionStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_amber))
            btnOverlayPermission.text = "オーバーレイ権限を許可する"
        }
    }

    private fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun startOverlayService() {
        val intent = Intent(this, FloatingCalcService::class.java)
        ContextCompat.startForegroundService(this, intent)
        Toast.makeText(this, "フロート表示を開始しました", Toast.LENGTH_SHORT).show()
    }

    private fun saveInputs() {
        getSharedPreferences(FloatingCalcService.PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putString(FloatingCalcService.KEY_RATING, etRating.text.toString())
            .putString(FloatingCalcService.KEY_CRIT, etCrit.text.toString())
            .putString(FloatingCalcService.KEY_DB, etDb.text.toString())
            .apply()
    }

    private fun runCalculation() {
        val k = etRating.text.toString().toIntOrNull()
        val c = etCrit.text.toString().toIntOrNull()
        val db = etDb.text.toString().toIntOrNull()

        if (k == null || c == null || db == null) {
            tvResult.text = "数値を入力してください"
            tvDetail.text = ""
            return
        }

        try {
            saveInputs()
            val result = calculator.calculate(k, c, db)
            tvResult.text = result.formatOutput()
            tvDetail.text = "内訳: ${result.formatDetailLine()}"
        } catch (e: IllegalArgumentException) {
            tvResult.text = e.message ?: "入力値エラー"
            tvDetail.text = ""
        }
    }
}
