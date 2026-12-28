package com.example.sw25floating

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlin.math.abs

class FloatingCalcService : Service() {

    companion object {
        const val CHANNEL_ID = "sw25_floating_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.example.sw25floating.ACTION_STOP"
        const val PREFS_NAME = "sw25_prefs"
        const val KEY_RATING = "rating"
        const val KEY_CRIT = "crit"
        const val KEY_DB = "db"
    }

    private lateinit var windowManager: WindowManager
    private lateinit var floatingView: View
    private lateinit var layoutParams: WindowManager.LayoutParams
    private lateinit var calculator: RatingCalculator

    private lateinit var expandedContainer: LinearLayout
    private lateinit var minimizedBubble: TextView
    private lateinit var dragHandle: View
    private lateinit var etRating: EditText
    private lateinit var etCrit: EditText
    private lateinit var etDb: EditText
    private lateinit var tvResult: TextView
    private lateinit var tvDetail: TextView
    private lateinit var presetButtons: List<TextView>

    private var presets: List<CalcPreset> = emptyList()
    private var activeSlot: Int = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        calculator = RatingCalculator(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        createNotificationChannel()
        startForegroundWithType()
        setupFloatingWindow()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::floatingView.isInitialized) {
            windowManager.removeView(floatingView)
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "SW2.5 フロート計算機",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "フロート計算機を表示中に常駐します"
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun startForegroundWithType() {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingCalcService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("SW2.5 フロート計算機")
            .setContentText("画面上に小窓を表示中です")
            .setContentIntent(openIntent)
            .addAction(0, "終了", stopIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    @SuppressLint("InflateParams", "ClickableViewAccessibility")
    private fun setupFloatingWindow() {
        floatingView = LayoutInflater.from(this).inflate(R.layout.layout_floating_calc, null)

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 220
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
        }

        expandedContainer = floatingView.findViewById(R.id.expanded_container)
        minimizedBubble = floatingView.findViewById(R.id.minimized_bubble)
        dragHandle = floatingView.findViewById(R.id.drag_handle)
        etRating = floatingView.findViewById(R.id.float_et_rating)
        etCrit = floatingView.findViewById(R.id.float_et_crit)
        etDb = floatingView.findViewById(R.id.float_et_db)
        tvResult = floatingView.findViewById(R.id.float_tv_result)
        tvDetail = floatingView.findViewById(R.id.float_tv_detail)

        presetButtons = listOf(
            floatingView.findViewById(R.id.float_preset_0),
            floatingView.findViewById(R.id.float_preset_1),
            floatingView.findViewById(R.id.float_preset_2),
            floatingView.findViewById(R.id.float_preset_3),
            floatingView.findViewById(R.id.float_preset_4),
            floatingView.findViewById(R.id.float_preset_5)
        )

        val btnMinimize: TextView = floatingView.findViewById(R.id.btn_minimize)
        val btnClose: TextView = floatingView.findViewById(R.id.btn_close)
        val btnRoll: Button = floatingView.findViewById(R.id.float_btn_calc)

        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        etRating.setText(prefs.getString(KEY_RATING, "25"))
        etCrit.setText(prefs.getString(KEY_CRIT, "5"))
        etDb.setText(prefs.getString(KEY_DB, "5"))

        reloadPresets()

        presetButtons.forEachIndexed { index, tv ->
            // タップ：プリセットを即座に読み込み
            tv.setOnClickListener {
                activeSlot = index
                PresetStore.setActiveSlot(this, index)
                val p = presets[index]
                if (!p.isEmpty) {
                    etRating.setText(p.effectiveK().toString())
                    etCrit.setText(p.effectiveCritical().toString())
                    etDb.setText(p.effectiveDb().toString())
                    tvDetail.text = "読込: ${p.displayTitle()}"
                } else {
                    tvDetail.text = "枠${index + 1}は未保存（長押しで上書き保存）"
                }
                refreshPresetUi()
            }

            // 長押し：現在の k/@/db をその枠に上書き保存
            tv.setOnLongClickListener {
                val k = etRating.text.toString().toIntOrNull()
                val c = etCrit.text.toString().toIntOrNull()
                val db = etDb.text.toString().toIntOrNull()
                if (k != null && c != null && db != null) {
                    activeSlot = index
                    val existing = presets[index]
                    presets = PresetStore.saveSlot(
                        context = this,
                        slot = index,
                        name = existing.displayTitle(),
                        baseK = k,
                        baseCritical = c,
                        baseDb = db,
                        modifiers = existing.modifiers
                    )
                    tvDetail.text = "保存: ${presets[index].displayTitle()} (k$k @$c db$db)"
                    refreshPresetUi()
                }
                true
            }
        }

        btnMinimize.setOnClickListener {
            setMinimized(true)
        }

        btnClose.setOnClickListener {
            stopSelf()
        }

        btnRoll.setOnClickListener {
            calculateAndDisplay()
        }

        attachDragListener(dragHandle, onClick = null)
        attachDragListener(minimizedBubble, onClick = {
            reloadPresets()
            setMinimized(false)
        })

        // EditTextタップ時にキーボードが上がるようフォーカス制御
        val focusEnabler = View.OnTouchListener { _, _ ->
            clearNotFocusableFlag()
            false
        }
        etRating.setOnTouchListener(focusEnabler)
        etCrit.setOnTouchListener(focusEnabler)
        etDb.setOnTouchListener(focusEnabler)

        floatingView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE) {
                setNotFocusableFlag()
            }
            false
        }

        windowManager.addView(floatingView, layoutParams)
    }

    private fun reloadPresets() {
        presets = PresetStore.loadAll(this)
        activeSlot = PresetStore.getActiveSlot(this)
        refreshPresetUi()
    }

    private fun refreshPresetUi() {
        presets.forEachIndexed { index, preset ->
            val tv = presetButtons[index]
            tv.text = preset.displayTitle()
            tv.setBackgroundColor(
                ContextCompat.getColor(
                    this,
                    if (index == activeSlot) R.color.accent_blue else R.color.surface_input
                )
            )
            tv.setTextColor(
                ContextCompat.getColor(
                    this,
                    if (index == activeSlot || !preset.isEmpty) R.color.text_primary else R.color.text_secondary
                )
            )
        }
    }

    private fun setMinimized(minimize: Boolean) {
        if (minimize) {
            setNotFocusableFlag()
            expandedContainer.visibility = View.GONE
            minimizedBubble.visibility = View.VISIBLE
        } else {
            minimizedBubble.visibility = View.GONE
            expandedContainer.visibility = View.VISIBLE
        }
        windowManager.updateViewLayout(floatingView, layoutParams)
    }

    private fun clearNotFocusableFlag() {
        val newFlags = layoutParams.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        if (newFlags != layoutParams.flags) {
            layoutParams.flags = newFlags
            windowManager.updateViewLayout(floatingView, layoutParams)
        }
    }

    private fun setNotFocusableFlag() {
        val newFlags = layoutParams.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        if (newFlags != layoutParams.flags) {
            layoutParams.flags = newFlags
            windowManager.updateViewLayout(floatingView, layoutParams)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragListener(target: View, onClick: (() -> Unit)?) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        target.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = layoutParams.x
                    initialY = layoutParams.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 6 || abs(dy) > 6) {
                        moved = true
                    }
                    layoutParams.x = initialX + dx
                    layoutParams.y = initialY + dy
                    windowManager.updateViewLayout(floatingView, layoutParams)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        onClick?.invoke()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun calculateAndDisplay() {
        val kText = etRating.text.toString()
        val cText = etCrit.text.toString()
        val dbText = etDb.text.toString()
        val k = kText.toIntOrNull()
        val c = cText.toIntOrNull()
        val db = dbText.toIntOrNull()

        if (k == null || c == null || db == null) {
            tvResult.text = "数値を入力してください"
            tvDetail.text = ""
            return
        }

        try {
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putString(KEY_RATING, kText)
                .putString(KEY_CRIT, cText)
                .putString(KEY_DB, dbText)
                .apply()

            val result = calculator.calculate(k, c, db)
            tvResult.text = result.formatOutput()
            tvDetail.text = result.formatDetailLine()
        } catch (e: IllegalArgumentException) {
            tvResult.text = e.message ?: "入力値エラー"
            tvDetail.text = ""
        }
    }
}
