package com.example.sw25floating

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class CombatActivity : AppCompatActivity() {

    private lateinit var engine: BasicCombatEngine
    private lateinit var dbHelper: Sw25DbHelper

    private lateinit var tvBattlefield: TextView
    private lateinit var tvCombatLog: TextView
    private lateinit var svCombatLog: ScrollView
    private lateinit var tvTurnPrompt: TextView

    // フェイズ別コマンドパネル
    private lateinit var panelSetup: LinearLayout
    private lateinit var panelPrep: LinearLayout
    private lateinit var panelDeploy: LinearLayout
    private lateinit var panelAllyCommand: LinearLayout
    private lateinit var panelEnemyCommand: LinearLayout
    private lateinit var panelFinished: LinearLayout
    private lateinit var btnToggleFixed: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_combat)

        dbHelper = Sw25DbHelper(this)
        engine = BasicCombatEngine(RatingCalculator(this))

        bindViews()
        setupListeners()
        initDefaultRoster()
        refreshUi()
    }

    private fun bindViews() {
        tvBattlefield = findViewById(R.id.tv_combat_field)
        tvCombatLog = findViewById(R.id.tv_combat_log)
        svCombatLog = findViewById(R.id.sv_combat_log)
        tvTurnPrompt = findViewById(R.id.tv_turn_prompt)

        panelSetup = findViewById(R.id.panel_setup)
        panelPrep = findViewById(R.id.panel_prep)
        panelDeploy = findViewById(R.id.panel_deploy)
        panelAllyCommand = findViewById(R.id.panel_ally_command)
        panelEnemyCommand = findViewById(R.id.panel_enemy_command)
        panelFinished = findViewById(R.id.panel_finished)
        btnToggleFixed = findViewById(R.id.btn_toggle_monster_fixed)
    }

    private fun initDefaultRoster() {
        val savedPcs = CharacterStore.loadAll(this)
        if (savedPcs.isNotEmpty()) {
            savedPcs.take(4).forEach { engine.addAllyFromSheet(it) }
        } else {
            engine.addSamplePartyIfEmpty()
        }
        engine.log("編成フェイズ：味方PCと敵魔物を追加して「戦闘開始」を押してください。")
    }

    private fun setupListeners() {
        findViewById<Button>(R.id.btn_combat_back).setOnClickListener { finish() }

        btnToggleFixed.setOnClickListener {
            engine.useMonsterFixedValue = !engine.useMonsterFixedValue
            refreshUi()
        }

        // --- SETUP ---
        findViewById<Button>(R.id.btn_add_ally).setOnClickListener { showAddAllyDialog() }
        findViewById<Button>(R.id.btn_add_enemy).setOnClickListener { showAddEnemyDialog() }
        findViewById<Button>(R.id.btn_clear_roster).setOnClickListener {
            engine.units.clear()
            engine.logs.clear()
            engine.phase = CombatPhase.SETUP
            initDefaultRoster()
            refreshUi()
        }
        findViewById<Button>(R.id.btn_start_battle).setOnClickListener {
            if (engine.allies().isEmpty() || engine.enemies().isEmpty()) {
                Toast.makeText(this, "味方と敵をそれぞれ1体以上追加してください", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            engine.startCombatPreparation()
            refreshUi()
        }

        // --- PREP ---
        findViewById<Button>(R.id.btn_prep_cover).setOnClickListener { showPrepCoverDialog() }
        findViewById<Button>(R.id.btn_prep_buff).setOnClickListener { showPrepBuffDialog() }
        findViewById<Button>(R.id.btn_run_checks).setOnClickListener {
            engine.runKnowledgeAndInitiative()
            refreshUi()
        }

        // --- DEPLOY ---
        findViewById<Button>(R.id.btn_toggle_deploy).setOnClickListener { showDeployToggleDialog() }
        findViewById<Button>(R.id.btn_confirm_deploy).setOnClickListener {
            val err = engine.confirmAllyDeployment()
            if (err != null) Toast.makeText(this, err, Toast.LENGTH_LONG).show()
            refreshUi()
        }

        // --- ALLY COMMAND (コマンド式RPG) ---
        findViewById<Button>(R.id.btn_cmd_switch_actor).setOnClickListener { showSwitchAllyDialog() }
        findViewById<Button>(R.id.btn_cmd_move).setOnClickListener { showMoveDialog() }
        findViewById<Button>(R.id.btn_cmd_attack).setOnClickListener { showAttackDialog() }
        findViewById<Button>(R.id.btn_cmd_magic).setOnClickListener { showMagicDialog() }
        findViewById<Button>(R.id.btn_cmd_sub).setOnClickListener { showSubActionDialog() }
        findViewById<Button>(R.id.btn_cmd_withdraw).setOnClickListener {
            val u = engine.activeUnit() ?: return@setOnClickListener
            val res = engine.prepareWithdraw(u)
            if (res != "OK") Toast.makeText(this, res, Toast.LENGTH_SHORT).show()
            else engine.finishCurrentUnitTurn()
            refreshUi()
        }
        findViewById<Button>(R.id.btn_cmd_wait).setOnClickListener {
            val u = engine.activeUnit() ?: return@setOnClickListener
            engine.log("  ${u.name}: 待機（手番終了）")
            engine.finishCurrentUnitTurn()
            refreshUi()
        }
        findViewById<Button>(R.id.btn_cmd_retreat).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("戦闘を終了しますか？")
                .setItems(arrayOf("撤退・逃走で終了", "敵降伏・勝利扱いで終了")) { _, which ->
                    engine.endCombatManually(if (which == 0) "撤退" else "終了")
                    refreshUi()
                }.show()
        }

        // --- ENEMY COMMAND ---
        findViewById<Button>(R.id.btn_run_enemy_turn).setOnClickListener {
            engine.runEnemyTurnAuto()
            refreshUi()
        }

        // --- FINISHED ---
        findViewById<Button>(R.id.btn_new_battle).setOnClickListener {
            engine.units.clear()
            engine.logs.clear()
            engine.phase = CombatPhase.SETUP
            initDefaultRoster()
            refreshUi()
        }
    }

    // =========================================================================
    // ダイアログ群
    // =========================================================================
    private fun showAddAllyDialog() {
        val saved = CharacterStore.loadAll(this)
        if (saved.isEmpty()) {
            engine.addSamplePartyIfEmpty()
            Toast.makeText(this, "保存キャラがないためサンプルパーティを追加しました", Toast.LENGTH_SHORT).show()
            refreshUi()
            return
        }
        val names = saved.map { "${it.characterName} (Lv.${it.adventurerLevel()} / ${it.race})" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("味方PCを追加")
            .setItems(names) { _, which ->
                engine.addAllyFromSheet(saved[which])
                engine.log("味方追加: ${saved[which].characterName}")
                refreshUi()
            }.show()
    }

    private fun showAddEnemyDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 10)
        }
        val etSearch = EditText(this).apply { hint = "魔物名で検索（空欄でLv1〜5一覧）" }
        val etCount = EditText(this).apply { hint = "出現数（例: 2）"; setText("1"); inputType = android.text.InputType.TYPE_CLASS_NUMBER }
        val etShards = EditText(this).apply { hint = "剣のかけら個数（例: 0）"; setText("0"); inputType = android.text.InputType.TYPE_CLASS_NUMBER }
        box.addView(etSearch); box.addView(etCount); box.addView(etShards)

        AlertDialog.Builder(this)
            .setTitle("敵魔物を検索・追加")
            .setView(box)
            .setPositiveButton("検索") { _, _ ->
                val q = etSearch.text.toString().trim()
                val cnt = etCount.text.toString().toIntOrNull()?.coerceIn(1, 10) ?: 1
                val shards = etShards.text.toString().toIntOrNull()?.coerceIn(0, 30) ?: 0
                val monsters = try {
                    if (q.isBlank()) dbHelper.searchMonsters(minLv = 1, maxLv = 5, includeDetails = true)
                    else dbHelper.searchMonsters(query = q, includeDetails = true)
                } catch (_: Exception) {
                    fallbackMonsters()
                }
                if (monsters.isEmpty()) {
                    Toast.makeText(this, "該当する魔物が見つかりません", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val labels = monsters.take(40).map {
                    "Lv.${it.level} ${it.name} [${it.category}] (${it.parts.size}部位)"
                }.toTypedArray()
                AlertDialog.Builder(this)
                    .setTitle("追加する魔物を選択（${cnt}体 / かけら${shards}個）")
                    .setItems(labels) { _, which ->
                        val chosen = monsters[which]
                        engine.addEnemyFromMonster(chosen, cnt, shards)
                        engine.log("敵追加: ${chosen.name} ×${cnt}体" + if (shards > 0) "（剣のかけら${shards}個）" else "")
                        refreshUi()
                    }.show()
            }
            .setNegativeButton("キャンセル", null)
            .show()
    }

    private fun showPrepCoverDialog() {
        val allies = engine.allies()
        val names = allies.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("かばうを実行する味方")
            .setItems(names) { _, aIdx ->
                val actor = allies[aIdx]
                val others = allies.filter { it.id != actor.id }
                if (others.isEmpty()) return@setItems
                AlertDialog.Builder(this)
                    .setTitle("${actor.name} がかばう対象")
                    .setItems(others.map { it.name }.toTypedArray()) { _, tIdx ->
                        engine.declareCover(actor, others[tIdx])
                        refreshUi()
                    }.show()
            }.show()
    }

    private fun showPrepBuffDialog() {
        val allies = engine.allies()
        AlertDialog.Builder(this)
            .setTitle("戦闘準備（補助・練技）を行う味方")
            .setItems(allies.map { it.name }.toTypedArray()) { _, idx ->
                showBuffMenuFor(allies[idx])
            }.show()
    }

    private fun showDeployToggleDialog() {
        val allies = engine.allies()
        val labels = allies.map { "${it.name} : 現在【${it.area.label}】" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("タップして前線／後方を切替")
            .setItems(labels) { _, idx ->
                val u = allies[idx]
                u.area = if (u.area == BasicArea.FRONTLINE) BasicArea.ALLY_BACK else BasicArea.FRONTLINE
                refreshUi()
            }.show()
    }

    private fun showSwitchAllyDialog() {
        val avail = engine.activeAllies().filter { !it.hasActed }
        if (avail.isEmpty()) return
        AlertDialog.Builder(this)
            .setTitle("行動する味方を選択（同陣営内は任意順）")
            .setItems(avail.map { "${it.name} [${it.area.label}] ${it.hpSummary()}" }.toTypedArray()) { _, idx ->
                engine.selectActiveUnit(avail[idx])
                refreshUi()
            }.show()
    }

    private fun showMoveDialog() {
        val u = engine.activeUnit() ?: return
        val options = mutableListOf<Pair<String, () -> String>>()
        options.add("制限移動（${u.area.label}に留まる）" to { engine.moveUnit(u, MoveType.LIMITED, u.area) })
        if (u.area == BasicArea.ALLY_BACK) {
            options.add("通常移動 → 前線エリア（魔法・射撃不可）" to { engine.moveUnit(u, MoveType.NORMAL, BasicArea.FRONTLINE) })
            options.add("全力移動 → 敵軍後方エリア（回避-4・主動作不可）" to { engine.moveUnit(u, MoveType.FULL, BasicArea.ENEMY_BACK) })
        } else if (u.area == BasicArea.FRONTLINE) {
            options.add("通常移動 → 敵軍後方エリア（前線突破時のみ）" to { engine.moveUnit(u, MoveType.NORMAL, BasicArea.ENEMY_BACK) })
            options.add("通常移動 → 自軍後方エリア（後退）" to { engine.moveUnit(u, MoveType.NORMAL, BasicArea.ALLY_BACK) })
        } else if (u.area == BasicArea.ENEMY_BACK) {
            options.add("通常移動 → 前線エリア（後退）" to { engine.moveUnit(u, MoveType.NORMAL, BasicArea.FRONTLINE) })
            options.add("全力移動 → 自軍後方エリア（回避-4・主動作不可）" to { engine.moveUnit(u, MoveType.FULL, BasicArea.ALLY_BACK) })
        }
        AlertDialog.Builder(this)
            .setTitle("${u.name} の移動を選択")
            .setItems(options.map { it.first }.toTypedArray()) { _, which ->
                val res = options[which].second.invoke()
                if (res != "OK") Toast.makeText(this, res, Toast.LENGTH_LONG).show()
                else if (u.hasActed) engine.finishCurrentUnitTurn()
                refreshUi()
            }.show()
    }

    private fun showAttackDialog() {
        val u = engine.activeUnit() ?: return
        val enemies = engine.activeEnemies()
        if (enemies.isEmpty()) return
        val labels = enemies.map {
            val reach = if (engine.canWeaponReach(u, it) == null) "○" else "×射程外"
            "$reach ${it.name} [${it.area.label}] ${it.hpSummary()}"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("${u.name} の攻撃対象（${u.weaponName} k${u.weaponK}@${u.weaponC}）")
            .setItems(labels) { _, which ->
                val target = enemies[which]
                val liveParts = target.parts.mapIndexedNotNull { i, p -> if (!p.isDefeated) Pair(i, p) else null }
                if (liveParts.size <= 1) {
                    val res = engine.performWeaponAttack(u, target, liveParts.firstOrNull()?.first ?: 0)
                    if (res !in listOf("HIT", "MISS", "FUMBLE")) {
                        Toast.makeText(this, res, Toast.LENGTH_LONG).show()
                    } else if (engine.phase != CombatPhase.FINISHED) {
                        engine.finishCurrentUnitTurn()
                    }
                    refreshUi()
                } else {
                    AlertDialog.Builder(this)
                        .setTitle("${target.name} の狙う部位")
                        .setItems(liveParts.map { "${it.second.name} (HP ${it.second.currentHp}/${it.second.maxHp})" }.toTypedArray()) { _, pIdx ->
                            val res = engine.performWeaponAttack(u, target, liveParts[pIdx].first)
                            if (res !in listOf("HIT", "MISS", "FUMBLE")) {
                                Toast.makeText(this, res, Toast.LENGTH_LONG).show()
                            } else if (engine.phase != CombatPhase.FINISHED) {
                                engine.finishCurrentUnitTurn()
                            }
                            refreshUi()
                        }.show()
                }
            }.show()
    }

    private fun showMagicDialog() {
        val u = engine.activeUnit() ?: return
        if (u.magicPower <= 0) {
            Toast.makeText(this, "${u.name} は魔法使い系技能を習得していません", Toast.LENGTH_SHORT).show()
            return
        }
        val et = EditText(this).apply { hint = "魔法名で検索（空欄で攻撃・回復魔法一覧）" }
        AlertDialog.Builder(this)
            .setTitle("${u.name} の魔法行使（魔力:${u.magicPower} / 残MP:${u.primaryPart().currentMp}）")
            .setView(et)
            .setPositiveButton("一覧表示") { _, _ ->
                val q = et.text.toString().trim()
                val magics = try {
                    dbHelper.searchMagics(query = q, onlyWithPower = q.isBlank())
                        .filter { it.level <= u.magicSkillLv.coerceAtLeast(1) }
                        .ifEmpty { dbHelper.searchMagics(query = q, onlyWithPower = q.isBlank()).take(30) }
                } catch (_: Exception) {
                    listOf(
                        DbMagic("m_eb", "エネルギー・ボルト", "真語魔法", 1, 5, 10, 10, "2(30m)/射撃", "1体", "半減", "威力10ダメージ"),
                        DbMagic("m_ch", "キュア・ウーンズ", "神聖魔法", 2, 3, 10, null, "1(10m)/起点指定", "1体", "任意", "威力10で回復")
                    )
                }
                if (magics.isEmpty()) {
                    Toast.makeText(this, "該当する魔法が見つかりません", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val mLabels = magics.take(35).map {
                    "Lv.${it.level} ${it.name} (MP${it.mpCost ?: 0}) ${it.summary}"
                }.toTypedArray()
                AlertDialog.Builder(this)
                    .setTitle("行使する魔法を選択")
                    .setItems(mLabels) { _, mIdx ->
                        val magic = magics[mIdx]
                        val isHeal = magic.summary.contains("回復") || magic.name.contains("ヒール") || magic.name.contains("キュア")
                        val candidates = if (isHeal) engine.allies() else engine.activeEnemies()
                        if (candidates.isEmpty()) return@setItems
                        AlertDialog.Builder(this)
                            .setTitle("【${magic.name}】の対象を選択")
                            .setItems(candidates.map { "${it.name} [${it.area.label}] ${it.hpSummary()}" }.toTypedArray()) { _, tIdx ->
                                val res = engine.castMagic(u, magic, candidates[tIdx])
                                if (res !in listOf("OK", "FUMBLE")) {
                                    Toast.makeText(this, res, Toast.LENGTH_LONG).show()
                                } else if (engine.phase != CombatPhase.FINISHED) {
                                    engine.finishCurrentUnitTurn()
                                }
                                refreshUi()
                            }.show()
                    }.show()
            }
            .setNegativeButton("キャンセル", null)
            .show()
    }

    private fun showSubActionDialog() {
        val u = engine.activeUnit() ?: return
        showBuffMenuFor(u)
    }

    private fun showBuffMenuFor(u: CombatUnit) {
        val items = arrayOf(
            "《全力攻撃Ⅰ》切替（物理D+4 / 回避-2）",
            "《かばうⅠ》宣言（味方1人を庇う）",
            "練技【キャッツアイ】（MP3 / 命中+1）",
            "練技【マッスルベアー】（MP3 / 追加D+2）",
            "練技【ビートルスキン】（MP3 / 防護点+2）",
            "起き上がり（転倒解除・手番中判定-2）"
        )
        AlertDialog.Builder(this)
            .setTitle("${u.name} の補助・宣言動作")
            .setItems(items) { _, which ->
                val res = when (which) {
                    0 -> engine.toggleFullAttack(u)
                    1 -> {
                        val others = engine.allies().filter { it.id != u.id }
                        if (others.isNotEmpty()) {
                            AlertDialog.Builder(this)
                                .setTitle("かばう対象")
                                .setItems(others.map { it.name }.toTypedArray()) { _, tIdx ->
                                    engine.declareCover(u, others[tIdx])
                                    refreshUi()
                                }.show()
                        }
                        "OK"
                    }
                    2 -> engine.applyQuickBuff(u, "【キャッツアイ】", 3, hitDelta = 1, dmgDelta = 0, defDelta = 0)
                    3 -> engine.applyQuickBuff(u, "【マッスルベアー】", 3, hitDelta = 0, dmgDelta = 2, defDelta = 0)
                    4 -> engine.applyQuickBuff(u, "【ビートルスキン】", 3, hitDelta = 0, dmgDelta = 0, defDelta = 2)
                    5 -> engine.standUp(u)
                    else -> "OK"
                }
                if (res != "OK") Toast.makeText(this, res, Toast.LENGTH_SHORT).show()
                refreshUi()
            }.show()
    }

    private fun refreshUi() {
        tvBattlefield.text = engine.formatBattlefieldText()
        tvCombatLog.text = engine.logs.joinToString("\n")
        svCombatLog.post { svCombatLog.fullScroll(View.FOCUS_DOWN) }
        btnToggleFixed.text = if (engine.useMonsterFixedValue) "敵判定: 固定値" else "敵判定: 2d6"

        panelSetup.visibility = View.GONE
        panelPrep.visibility = View.GONE
        panelDeploy.visibility = View.GONE
        panelAllyCommand.visibility = View.GONE
        panelEnemyCommand.visibility = View.GONE
        panelFinished.visibility = View.GONE

        when (engine.phase) {
            CombatPhase.SETUP -> {
                panelSetup.visibility = View.VISIBLE
                tvTurnPrompt.text = "編成中：味方${engine.allies().size}名 / 敵${engine.enemies().size}体"
            }
            CombatPhase.PREP -> {
                panelPrep.visibility = View.VISIBLE
                tvTurnPrompt.text = "戦闘準備：補助動作・宣言後、判定へ進んでください"
            }
            CombatPhase.CHECK_KNOWLEDGE_INIT, CombatPhase.DEPLOY_FIRST, CombatPhase.DEPLOY_SECOND -> {
                panelDeploy.visibility = View.VISIBLE
                tvTurnPrompt.text = if (engine.allyFirst) "初期配置（PC先攻）：自由に前線／後方を決定" else "初期配置（PC後攻）：規定数以上を前線に配置"
            }
            CombatPhase.TURN_FIRST, CombatPhase.TURN_SECOND -> {
                val isAllyTurn = (engine.phase == CombatPhase.TURN_FIRST && engine.allyFirst) ||
                    (engine.phase == CombatPhase.TURN_SECOND && !engine.allyFirst)
                if (isAllyTurn) {
                    panelAllyCommand.visibility = View.VISIBLE
                    val u = engine.activeUnit()
                    tvTurnPrompt.text = if (u != null) "▶ ${u.name} のコマンドを選択（移動:${u.movedThisTurn.label}）" else "行動する味方を選択"
                } else {
                    panelEnemyCommand.visibility = View.VISIBLE
                    tvTurnPrompt.text = "▶ 敵陣営のターンです"
                }
            }
            CombatPhase.FINISHED -> {
                panelFinished.visibility = View.VISIBLE
                tvTurnPrompt.text = "戦闘終了：ログの戦利品を確認してください"
            }
        }
    }

    private fun fallbackMonsters(): List<DbMonster> = listOf(
        DbMonster(
            id = "fb_goblin", category = "蛮族", level = 2, name = "ゴブリン",
            initiative = 11, notoriety = 5, weaknessVal = 10, weakness = "魔法ダメージ+2点",
            vitResBase = 3, mndResBase = 3, corePart = "本体", extJson = "{}",
            parts = listOf(DbMonsterPart("本体", 1, "武器", 3, 10, "2d+2", 3, 10, 2, 16, 12, true)),
            spoils = listOf(DbMonsterSpoil("2-3", "粗末な武器(10G)"), DbMonsterSpoil("4-9", "武器(30G)"), DbMonsterSpoil("10-", "意匠を凝らした武器(150G)"))
        ),
        DbMonster(
            id = "fb_bandit", category = "人族", level = 2, name = "匪賊の雑兵",
            initiative = 9, notoriety = 5, weaknessVal = null, weakness = "なし",
            vitResBase = 4, mndResBase = 3, corePart = "本体", extJson = "{}",
            parts = listOf(DbMonsterPart("本体", 1, "武器", 4, 11, "2d+2", 3, 10, 3, 20, 10, true)),
            spoils = listOf(DbMonsterSpoil("2-6", "なし"), DbMonsterSpoil("7-10", "銀貨袋(50G)"), DbMonsterSpoil("11-", "銀貨袋(50G)×1d"))
        )
    )
}
