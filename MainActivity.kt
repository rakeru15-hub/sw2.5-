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

        val prefs = getSharedPreferences(FloatingCalcService.PREFS_NAME, MODE_PRIVATE)
        etRating.setText(prefs.getString(FloatingCalcService.KEY_RATING, "25"))
        etCrit.setText(prefs.getString(FloatingCalcService.KEY_CRIT, "5"))
        etDb.setText(prefs.getString(FloatingCalcService.KEY_DB, "5"))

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

        btnCalc.setOnClickListener {
            runCalculation()
        }
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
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
