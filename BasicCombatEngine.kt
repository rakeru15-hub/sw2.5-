package com.example.sw25floating

import kotlin.math.ceil
import kotlin.math.max
import kotlin.random.Random

enum class BasicArea(val label: String) {
    ENEMY_BACK("敵軍後方エリア"),
    FRONTLINE("前線エリア"),
    ALLY_BACK("自軍後方エリア")
}

enum class MoveType(val label: String) {
    NONE("未選択"),
    LIMITED("制限移動"),
    NORMAL("通常移動"),
    FULL("全力移動")
}

enum class CombatPhase(val label: String) {
    SETUP("1. 編成"),
    PREP("2. 戦闘準備"),
    CHECK_KNOWLEDGE_INIT("3. 魔物知識・先制"),
    DEPLOY_FIRST("4. 初期配置（先攻）"),
    DEPLOY_SECOND("5. 初期配置（後攻）"),
    TURN_FIRST("先攻側ターン"),
    TURN_SECOND("後攻側ターン"),
    FINISHED("戦闘終了・戦利品")
}

data class UnitPart(
    val name: String,
    val attackMethod: String,
    val hitBase: Int,
    val hitFixed: Int,
    val damageExpr: String?,      // 魔物用 "2d+4" 等。PCはnull（武器威力表使用）
    val evaBase: Int,
    val evaFixed: Int,
    val defPoint: Int,
    val maxHp: Int,
    var currentHp: Int,
    val maxMp: Int,
    var currentMp: Int,
    val isCore: Boolean
) {
    val isDefeated: Boolean get() = currentHp <= 0
}

data class CombatUnit(
    val id: String,
    val isAlly: Boolean,
    val name: String,
    val level: Int,
    var area: BasicArea,
    val initiativeBase: Int,
    val knowledgeBase: Int,
    val notoriety: Int = 0,
    val weaknessVal: Int? = null,
    val weaknessText: String = "",
    val vitResBase: Int = 0,
    val mndResBase: Int = 0,
    val magicPower: Int = 0,
    val magicSkillLv: Int = 0,
    val weaponName: String = "武器",
    val weaponCategory: String = "ソード",
    val weaponK: Int = 10,
    val weaponC: Int = 10,
    val weaponDb: Int = 0,
    val attackKind: String = "melee", // "melee" | "shoot" | "throw" | "gun"
    val weaponRange: Int = 0,         // 0=接触/近接, 1=射程1, 2=射程2
    val hasTargeting: Boolean = false,
    val hasHawkEye: Boolean = false,
    val hasCoverFeat: Boolean = false,
    val isFencer: Boolean = false,
    val swordShards: Int = 0,
    val spoils: List<DbMonsterSpoil> = emptyList(),
    val parts: MutableList<UnitPart>,
    // 戦闘中の動的状態
    var knowledgeKnown: Boolean = false,
    var weaknessRevealed: Boolean = false,
    var hasActed: Boolean = false,
    var movedThisTurn: MoveType = MoveType.NONE,
    var fullMovePenalty: Boolean = false,       // 全力移動による回避-4
    var withdrawPrepared: Boolean = false,      // 乱戦エリアからの離脱準備（回避-4）
    var fullAttackActive: Boolean = false,      // 全力攻撃I（物理D+4 / 回避-2）
    var coverTargetId: String? = null,          // かばう対象ID
    var coverUsedThisRound: Boolean = false,
    var isProne: Boolean = false,               // 転倒
    var stoodUpPenalty: Boolean = false,        // 起き上がり手番の行動判定-2
    var bonusHit: Int = 0,                      // バフ（キャッツアイ等）
    var bonusDmg: Int = 0,                      // バフ（マッスルベアー等）
    var bonusDef: Int = 0,                      // バフ（ビートルスキン等）
    var excludedFromField: Boolean = false      // 復帰不能として戦場から除外
) {
    fun isDefeated(): Boolean {
        val cores = parts.filter { it.isCore }
        return if (cores.isNotEmpty()) cores.all { it.isDefeated } else parts.all { it.isDefeated }
    }

    fun isActiveOnField(): Boolean = !excludedFromField && !isDefeated()

    fun primaryPart(): UnitPart = parts.firstOrNull { !it.isDefeated } ?: parts.first()

    fun evaPenalty(): Int {
        var p = 0
        if (fullMovePenalty) p -= 4
        if (withdrawPrepared) p -= 4
        if (fullAttackActive) p -= 2
        if (stoodUpPenalty) p -= 2
        return p
    }

    fun hitPenalty(): Int = if (stoodUpPenalty) -2 else 0

    fun resetAtTurnStart() {
        fullMovePenalty = false
        fullAttackActive = false
        stoodUpPenalty = false
        coverTargetId = null
        coverUsedThisRound = false
        movedThisTurn = MoveType.NONE
    }

    fun hpSummary(): String {
        if (parts.size == 1) {
            val p = parts.first()
            return "HP ${p.currentHp}/${p.maxHp} MP ${p.currentMp}/${p.maxMp}"
        }
        return parts.joinToString(" / ") { "${it.name}:${it.currentHp}/${it.maxHp}" }
    }

    fun statusFlags(): String {
        val list = mutableListOf<String>()
        if (isDefeated()) list.add("気絶/撃破")
        if (hasActed && !isDefeated()) list.add("済")
        if (fullAttackActive) list.add("全力攻撃")
        if (fullMovePenalty) list.add("全力移動回避-4")
        if (withdrawPrepared) list.add("離脱準備")
        if (coverTargetId != null) list.add("かばう中")
        if (isProne) list.add("転倒")
        if (bonusHit != 0) list.add("命中+${bonusHit}")
        if (bonusDmg != 0) list.add("追加D+${bonusDmg}")
        if (bonusDef != 0) list.add("防護+${bonusDef}")
        if (!isAlly && weaknessRevealed) list.add("弱点看破")
        return if (list.isEmpty()) "" else " [${list.joinToString(",")}]"
    }
}

class BasicCombatEngine(
    private val calculator: RatingCalculator,
    private val random: Random = Random.Default
) {
    val units = mutableListOf<CombatUnit>()
    val logs = mutableListOf<String>()

    var phase: CombatPhase = CombatPhase.SETUP
    var round: Int = 1
    var allyFirst: Boolean = true
    var useMonsterFixedValue: Boolean = true
    var bonusExpFromFumble: Int = 0
    var activeUnitId: String? = null

    fun log(msg: String) {
        logs.add(msg)
        if (logs.size > 300) logs.removeAt(0)
    }

    fun allies(): List<CombatUnit> = units.filter { it.isAlly }
    fun enemies(): List<CombatUnit> = units.filter { !it.isAlly }
    fun activeAllies(): List<CombatUnit> = units.filter { it.isAlly && it.isActiveOnField() }
    fun activeEnemies(): List<CombatUnit> = units.filter { !it.isAlly && it.isActiveOnField() }

    fun activeUnit(): CombatUnit? = units.find { it.id == activeUnitId }

    fun isMeleeArea(area: BasicArea): Boolean {
        val hasAlly = units.any { it.isAlly && it.isActiveOnField() && it.area == area }
        val hasEnemy = units.any { !it.isAlly && it.isActiveOnField() && it.area == area }
        return hasAlly && hasEnemy
    }

    fun areaDisplayName(area: BasicArea): String {
        val base = area.label
        return if (isMeleeArea(area)) base.replace("エリア", "乱戦エリア") else base
    }

    fun roll2d6(): Pair<Int, Int> = Pair(random.nextInt(1, 7), random.nextInt(1, 7))

    // =========================================================================
    // PC / 魔物 変換ファクトリ
    // =========================================================================
    fun addAllyFromSheet(sheet: CharacterSheet): CombatUnit {
        val w = sheet.weapons.firstOrNull() ?: WeaponEntry()
        val feats = sheet.combatFeatsText
        val meleeSkillLv = listOf("lvFig", "lvGra", "lvBat", "lvFen")
            .maxOfOrNull { sheet.skillLevel(it) } ?: 0
        val atkSkillLv = sheet.skillLevel(w.skillKey).let { if (it > 0) it else meleeSkillLv }
        val isGun = w.category.contains("ガン") || w.category.equals("Gun", true)
        val isShoot = isGun || w.category.contains("ボウ") || w.category.contains("クロスボウ") ||
            w.category.equals("Bow", true) || w.category.equals("Crossbow", true)
        val isThrow = w.category.contains("投擲") || w.category.equals("Throw", true) || w.usage.contains("投")
        val atkKind = when {
            isGun -> "gun"
            isShoot -> "shoot"
            isThrow -> "throw"
            else -> "melee"
        }
        val range = when (atkKind) {
            "shoot", "gun" -> 2
            "throw" -> 1
            else -> 0
        }
        val magicLv = listOf("lvSor", "lvCon", "lvPri", "lvMag", "lvFai", "lvDru", "lvDem")
            .maxOfOrNull { sheet.skillLevel(it) } ?: 0
        val magicPwr = if (magicLv > 0) magicLv + sheet.intB() else 0
        val totalDef = sheet.armors.sumOf { it.defPoint }
        val totalEvaMod = sheet.armors.sumOf { it.evaMod }
        val hitBase = atkSkillLv + sheet.dexB() + w.hitMod
        val evaBase = meleeSkillLv + sheet.agiB() + totalEvaMod
        val db = if (isGun) magicPwr else sheet.calcWeaponDb(w)
        val isFencer = w.skillKey == "lvFen"

        val unit = CombatUnit(
            id = "ally_${sheet.id}_${units.size}",
            isAlly = true,
            name = sheet.characterName,
            level = sheet.adventurerLevel(),
            area = if (atkKind == "melee") BasicArea.FRONTLINE else BasicArea.ALLY_BACK,
            initiativeBase = sheet.initiative(),
            knowledgeBase = sheet.monsterKnowledge(),
            vitResBase = sheet.vitResist(),
            mndResBase = sheet.mndResist(),
            magicPower = magicPwr,
            magicSkillLv = magicLv,
            weaponName = w.name,
            weaponCategory = w.category,
            weaponK = w.k,
            weaponC = w.critical,
            weaponDb = db,
            attackKind = atkKind,
            weaponRange = range,
            hasTargeting = feats.contains("ターゲッティング"),
            hasHawkEye = feats.contains("鷹の目"),
            hasCoverFeat = feats.contains("かばう"),
            isFencer = isFencer,
            parts = mutableListOf(
                UnitPart(
                    name = "本体",
                    attackMethod = w.name,
                    hitBase = hitBase,
                    hitFixed = hitBase + 7,
                    damageExpr = null,
                    evaBase = evaBase,
                    evaFixed = evaBase + 7,
                    defPoint = totalDef,
                    maxHp = sheet.maxHp().coerceAtLeast(1),
                    currentHp = sheet.maxHp().coerceAtLeast(1),
                    maxMp = sheet.maxMp().coerceAtLeast(0),
                    currentMp = sheet.maxMp().coerceAtLeast(0),
                    isCore = true
                )
            )
        )
        units.add(unit)
        return unit
    }

    fun addSamplePartyIfEmpty() {
        if (allies().isNotEmpty()) return
        val fighter = CharacterSheet(
            characterName = "ウォルフ(戦士)",
            race = "人間",
            sttBaseTec = 7, sttBasePhy = 9, sttBaseSpi = 6,
            sttBaseA = 8, sttBaseB = 6, sttBaseC = 9, sttBaseD = 8, sttBaseE = 6, sttBaseF = 6,
            skills = mapOf("lvFig" to 2, "lvSco" to 1),
            combatFeatsText = "《全力攻撃Ⅰ》",
            weapons = listOf(WeaponEntry(name = "バスタードソード", usage = "2H", k = 17, critical = 10, skillKey = "lvFig")),
            armors = listOf(ArmorEntry(name = "ハードレザー", defPoint = 4))
        )
        val mage = CharacterSheet(
            characterName = "リーナ(魔法使い)",
            race = "エルフ",
            sttBaseTec = 9, sttBasePhy = 5, sttBaseSpi = 10,
            sttBaseA = 6, sttBaseB = 6, sttBaseC = 5, sttBaseD = 6, sttBaseE = 10, sttBaseF = 8,
            skills = mapOf("lvSor" to 2, "lvSag" to 2),
            combatFeatsText = "《ターゲッティング》",
            weapons = listOf(WeaponEntry(name = "メイジスタッフ", usage = "2H", k = 10, critical = 12, skillKey = "lvSor")),
            armors = listOf(ArmorEntry(name = "ソフトレザー", defPoint = 3))
        )
        addAllyFromSheet(fighter)
        addAllyFromSheet(mage)
    }

    fun addEnemyFromMonster(monster: DbMonster, count: Int = 1, swordShards: Int = 0) {
        val shardBonusRes = when {
            swordShards <= 0 -> 0
            swordShards <= 5 -> 1
            swordShards <= 10 -> 2
            swordShards <= 15 -> 3
            else -> 4
        }
        val hpBonus = swordShards * 5
        val mpBonus = swordShards
        val existingSame = enemies().count { it.name.startsWith(monster.name) }

        repeat(count.coerceIn(1, 10)) { idx ->
            val labelIdx = existingSame + idx
            val suffix = if (count == 1 && existingSame == 0) "" else ('A' + (labelIdx % 26)).toString()
            val unitParts = monster.parts.flatMap { p ->
                val pCnt = p.partCount.coerceAtLeast(1)
                (1..pCnt).map { sub ->
                    val pName = if (pCnt > 1) "${p.name}$sub" else p.name
                    val mHp = ((p.hp ?: 15) + hpBonus).coerceAtLeast(1)
                    val mMp = (p.mp + mpBonus).coerceAtLeast(0)
                    val hb = p.hitBase ?: 0
                    val eb = p.evaBase ?: 0
                    UnitPart(
                        name = pName,
                        attackMethod = p.attack.ifBlank { "武器" },
                        hitBase = hb,
                        hitFixed = p.hitFixed ?: (hb + 7),
                        damageExpr = p.dmg ?: "2d",
                        evaBase = eb,
                        evaFixed = p.evaFixed ?: (eb + 7),
                        defPoint = p.def,
                        maxHp = mHp,
                        currentHp = mHp,
                        maxMp = mMp,
                        currentMp = mMp,
                        isCore = p.isCore
                    )
                }
            }.toMutableList()

            val isRanged = monster.parts.any {
                it.attack.contains("弓") || it.attack.contains("銃") || it.attack.contains("砲")
            }
            val unit = CombatUnit(
                id = "enemy_${monster.id}_${units.size}",
                isAlly = false,
                name = "${monster.name}$suffix",
                level = monster.level,
                area = if (isRanged) BasicArea.ENEMY_BACK else BasicArea.FRONTLINE,
                initiativeBase = monster.initiative ?: 10,
                knowledgeBase = 0,
                notoriety = monster.notoriety ?: 8,
                weaknessVal = monster.weaknessVal,
                weaknessText = monster.weakness,
                vitResBase = (monster.vitResBase ?: 0) + shardBonusRes,
                mndResBase = (monster.mndResBase ?: 0) + shardBonusRes,
                attackKind = if (isRanged) "shoot" else "melee",
                weaponRange = if (isRanged) 2 else 0,
                hasTargeting = monster.abilities.any { it.name.contains("ターゲッティング") },
                hasHawkEye = monster.abilities.any { it.name.contains("鷹の目") },
                swordShards = swordShards,
                spoils = monster.spoils,
                parts = unitParts
            )
            units.add(unit)
        }
    }

    // =========================================================================
    // 1. 戦闘開始処理
    // =========================================================================
    fun startCombatPreparation() {
        round = 1
        bonusExpFromFumble = 0
        phase = CombatPhase.PREP
        log("========== 戦闘開始 ==========")
        log("【1.1 陣営確認】味方 ${allies().size}名 vs 敵 ${enemies().size}体")
        log("【1.2 戦闘準備】必要なら補助動作（練技・かばう宣言等）を実行し、「魔物知識・先制へ」を押してください。")
    }

    fun runKnowledgeAndInitiative() {
        phase = CombatPhase.CHECK_KNOWLEDGE_INIT
        log("--- 【1.3 魔物知識判定】 ---")
        val bestSage = allies().maxByOrNull { it.knowledgeBase }
        if (bestSage != null) {
            val (d1, d2) = roll2d6()
            val sum = d1 + d2
            val achieved = if (sum == 2) 0 else bestSage.knowledgeBase + sum
            log("${bestSage.name}の魔物知識判定: 基準値${bestSage.knowledgeBase} + ($d1,$d2) = $achieved" +
                if (sum == 2) "【自動失敗！】" else if (sum == 12) "【自動成功！】" else "")
            for (e in enemies()) {
                val known = sum == 12 || (sum != 2 && achieved >= e.notoriety)
                val weak = e.weaknessVal != null && (sum == 12 || (sum != 2 && achieved >= e.weaknessVal))
                e.knowledgeKnown = known
                e.weaknessRevealed = weak
                val status = when {
                    weak -> "弱点看破！（${e.weaknessText}）"
                    known -> "正体判明（知名度${e.notoriety}）"
                    else -> "不明（知名度${e.notoriety}に届かず）"
                }
                log("  → ${e.name}: $status")
            }
        }

        log("--- 【1.4 先制判定】 ---")
        val bestScout = allies().maxByOrNull { it.initiativeBase }
        val enemyMaxInit = enemies().maxOfOrNull { it.initiativeBase } ?: 10
        if (bestScout != null) {
            val (d1, d2) = roll2d6()
            val sum = d1 + d2
            // PDFルール：先制判定は6ゾロ自動成功にならない（1ゾロ自動失敗は通常通り）
            val achieved = if (sum == 2) -99 else bestScout.initiativeBase + sum
            allyFirst = achieved >= enemyMaxInit
            val rollStr = if (sum == 2) "1ゾロ（自動失敗）" else "$achieved"
            log("${bestScout.name}の先制判定: 基準値${bestScout.initiativeBase} + ($d1,$d2) = $rollStr vs 敵先制値 $enemyMaxInit")
            log(if (allyFirst) "→ PC陣営が【先攻】を獲得！" else "→ 敵陣営が【先攻】を獲得！")
        }
        phase = CombatPhase.DEPLOY_FIRST
        if (!allyFirst) {
            // 敵先攻時は敵の初期配置を自動実行し、PC後攻配置へ進む
            autoDeployEnemies(isFirstSide = true, opponentFrontCount = 0)
            phase = CombatPhase.DEPLOY_SECOND
            val reqFront = requiredSecondSideFrontCount(enemies().count { it.area == BasicArea.FRONTLINE })
            log("【1.5 初期配置】敵前線 ${enemies().count { it.area == BasicArea.FRONTLINE }}体。後攻のPC陣営は最低 $reqFront 名を前線へ配置してください。")
        } else {
            log("【1.5 初期配置】先攻のPC陣営は前線・後方を自由に決定してください（前線0名も可）。")
        }
    }

    fun requiredSecondSideFrontCount(firstSideFrontCount: Int): Int {
        val minReq = if (firstSideFrontCount <= 0) 1 else ceil(firstSideFrontCount / 2.0).toInt()
        val avail = if (allyFirst) enemies().size else allies().size
        return minReq.coerceAtMost(avail)
    }

    private fun autoDeployEnemies(isFirstSide: Boolean, opponentFrontCount: Int) {
        val es = enemies()
        val req = if (isFirstSide) 0 else max(1, ceil(opponentFrontCount / 2.0).toInt()).coerceAtMost(es.size)
        for (e in es) {
            e.area = if (e.attackKind == "melee") BasicArea.FRONTLINE else BasicArea.ENEMY_BACK
        }
        var frontCnt = es.count { it.area == BasicArea.FRONTLINE }
        if (frontCnt < req) {
            for (e in es.filter { it.area != BasicArea.FRONTLINE }) {
                e.area = BasicArea.FRONTLINE
                frontCnt++
                if (frontCnt >= req) break
            }
        }
        log("敵陣営の初期配置完了（前線:${es.count { it.area == BasicArea.FRONTLINE }}体 / 後方:${es.count { it.area == BasicArea.ENEMY_BACK }}体）")
    }

    /** PC側の初期配置を確定し、第1ラウンドを開始 */
    fun confirmAllyDeployment(): String? {
        val allyFront = allies().count { it.area == BasicArea.FRONTLINE }
        if (!allyFirst) {
            val req = requiredSecondSideFrontCount(enemies().count { it.area == BasicArea.FRONTLINE })
            if (allyFront < req) {
                return "後攻側は最低 $req 名を前線エリアに配置する必要があります（現在 $allyFront 名）。"
            }
        } else {
            autoDeployEnemies(isFirstSide = false, opponentFrontCount = allyFront)
        }
        log("PC陣営の初期配置完了（前線:${allyFront}名 / 後方:${allies().count { it.area == BasicArea.ALLY_BACK }}名）")
        beginRound(1)
        return null
    }

    // =========================================================================
    // 2. ラウンド・手番進行
    // =========================================================================
    private fun beginRound(r: Int) {
        round = r
        units.forEach { it.hasActed = false }
        log("========== 第 $round ラウンド開始 ==========")
        phase = CombatPhase.TURN_FIRST
        val firstList = if (allyFirst) activeAllies() else activeEnemies()
        if (allyFirst) {
            selectActiveUnit(firstList.firstOrNull())
        } else {
            activeUnitId = firstList.firstOrNull()?.id
            log("敵陣営（先攻）の手番です。「敵ターンを実行」を押してください。")
        }
    }

    fun selectActiveUnit(unit: CombatUnit?) {
        activeUnitId = unit?.id
        if (unit != null) {
            unit.resetAtTurnStart()
            // PDFルール: 先攻1ラウンド目で初期配置が前線にいるキャラは通常移動扱い
            if (round == 1 && ((allyFirst && unit.isAlly) || (!allyFirst && !unit.isAlly)) && unit.area == BasicArea.FRONTLINE) {
                unit.movedThisTurn = MoveType.NORMAL
                log("▶ ${unit.name} の手番（先攻1R前衛のため通常移動扱い：魔法・射撃不可）")
            } else {
                log("▶ ${unit.name} の手番（現在地: ${areaDisplayName(unit.area)}）")
            }
        }
    }

    /** 移動可否と移動処理（基本戦闘ルール準拠） */
    fun moveUnit(unit: CombatUnit, moveType: MoveType, targetArea: BasicArea): String {
        if (unit.movedThisTurn != MoveType.NONE && !(round == 1 && unit.movedThisTurn == MoveType.NORMAL && targetArea == unit.area)) {
            return "この手番はすでに移動済みです。"
        }
        if (moveType == MoveType.LIMITED) {
            unit.movedThisTurn = MoveType.LIMITED
            log("  ${unit.name}: 制限移動（${areaDisplayName(unit.area)}に留まる）")
            return "OK"
        }

        val inMelee = isMeleeArea(unit.area)
        // 後方乱戦エリアの離脱不能ルール（突破された側）
        val isOwnBack = (unit.isAlly && unit.area == BasicArea.ALLY_BACK) || (!unit.isAlly && unit.area == BasicArea.ENEMY_BACK)
        if (inMelee && isOwnBack) {
            return "自軍後方乱戦エリア（背水の陣）からは離脱・移動できません。"
        }

        if (inMelee) {
            // 離脱準備済みか、味方人数が敵の2倍以上なら後退可
            val alliesHere = units.count { it.isAlly == unit.isAlly && it.isActiveOnField() && it.area == unit.area && it.id != unit.id }
            val enemiesHere = units.count { it.isAlly != unit.isAlly && it.isActiveOnField() && it.area == unit.area }
            val canFreeEscape = enemiesHere > 0 && alliesHere >= enemiesHere * 2
            if (!unit.withdrawPrepared && !canFreeEscape) {
                return "乱戦エリアからは移動できません（前手番に「離脱準備」を行うか、味方が敵の2倍以上必要）。"
            }
            // 後退方向のみ許可
            val retreatOk = if (unit.isAlly) {
                (unit.area == BasicArea.FRONTLINE && targetArea == BasicArea.ALLY_BACK) ||
                    (unit.area == BasicArea.ENEMY_BACK && targetArea != BasicArea.ENEMY_BACK)
            } else {
                (unit.area == BasicArea.FRONTLINE && targetArea == BasicArea.ENEMY_BACK) ||
                    (unit.area == BasicArea.ALLY_BACK && targetArea != BasicArea.ALLY_BACK)
            }
            if (!retreatOk) return "乱戦離脱は後退方向へのみ移動可能です。"
        }

        // 前線突破チェック（敵軍後方へ入るには前線に敵が0体）
        val enemyFrontExists = units.any { it.isAlly != unit.isAlly && it.isActiveOnField() && it.area == BasicArea.FRONTLINE }
        val enteringEnemyBack = (unit.isAlly && targetArea == BasicArea.ENEMY_BACK) || (!unit.isAlly && targetArea == BasicArea.ALLY_BACK)
        if (enteringEnemyBack && enemyFrontExists) {
            return "前線エリアに敵が残っているため、敵軍後方エリアへは進めません。"
        }

        val dist = kotlin.math.abs(unit.area.ordinal - targetArea.ordinal)
        if (moveType == MoveType.NORMAL && dist != 1) {
            return "通常移動は隣接エリア（1エリア分）のみ移動できます。"
        }
        if (moveType == MoveType.FULL) {
            if (dist != 2) return "全力移動は自軍後方↔敵軍後方（2エリア分）へ移動します。"
            if (enemyFrontExists) return "前線エリアに敵がいるため全力移動はできません。"
            unit.fullMovePenalty = true
            unit.hasActed = true // 全力移動時は主動作不可
        }

        unit.area = targetArea
        unit.withdrawPrepared = false
        unit.movedThisTurn = moveType
        log("  ${unit.name}: ${moveType.label} → ${areaDisplayName(targetArea)}" +
            if (moveType == MoveType.FULL) "（回避-4・主動作不可）" else "")
        return "OK"
    }

    // =========================================================================
    // 3. 補助動作（練技・宣言特技・起き上がり）
    // =========================================================================
    fun toggleFullAttack(unit: CombatUnit): String {
        unit.fullAttackActive = !unit.fullAttackActive
        val st = if (unit.fullAttackActive) "宣言（物理D+4 / 回避-2）" else "解除"
        log("  [宣言] ${unit.name}: 《全力攻撃Ⅰ》$st")
        return "OK"
    }

    fun standUp(unit: CombatUnit): String {
        if (!unit.isProne) return "転倒していません。"
        unit.isProne = false
        unit.stoodUpPenalty = true
        log("  [補助] ${unit.name}: 起き上がり（この手番の行動判定-2）")
        return "OK"
    }

    fun applyQuickBuff(unit: CombatUnit, buffName: String, mpCost: Int, hitDelta: Int, dmgDelta: Int, defDelta: Int): String {
        val part = unit.primaryPart()
        if (part.currentMp < mpCost) return "MPが不足しています（必要:$mpCost / 現在:${part.currentMp}）。"
        part.currentMp -= mpCost
        unit.bonusHit += hitDelta
        unit.bonusDmg += dmgDelta
        unit.bonusDef += defDelta
        log("  [補助] ${unit.name}: $buffName（MP-$mpCost）")
        return "OK"
    }

    fun declareCover(unit: CombatUnit, target: CombatUnit): String {
        unit.coverTargetId = target.id
        log("  [宣言] ${unit.name}: 《かばうⅠ》→ ${target.name}")
        return "OK"
    }

    fun prepareWithdraw(unit: CombatUnit): String {
        if (!isMeleeArea(unit.area)) return "乱戦エリア内にいません。"
        unit.withdrawPrepared = true
        unit.hasActed = true
        log("  [主動作] ${unit.name}: 乱戦エリアからの離脱準備（次手番まで回避-4）")
        return "OK"
    }

    // =========================================================================
    // 4. 射程・誤射チェック＋武器攻撃解決
    // =========================================================================
    fun canWeaponReach(attacker: CombatUnit, target: CombatUnit): String? {
        val dist = kotlin.math.abs(attacker.area.ordinal - target.area.ordinal)
        if (attacker.attackKind == "melee") {
            if (dist > 0) return "近接攻撃は同じエリア内の対象にしか届きません。"
            if (!isMeleeArea(attacker.area)) return "乱戦エリア内にいる必要があります。"
        } else {
            if (attacker.attackKind in listOf("shoot", "gun") && attacker.movedThisTurn == MoveType.NORMAL) {
                return "通常移動を行った手番は射撃攻撃できません（制限移動が必要）。"
            }
            if (dist > attacker.weaponRange) return "射程外です（射程:${attacker.weaponRange} / 距離:$dist）。"
            if (dist == 2) {
                val enemyFront = units.any { it.isAlly != attacker.isAlly && it.isActiveOnField() && it.area == BasicArea.FRONTLINE }
                if (enemyFront && !attacker.hasHawkEye) {
                    return "前線に敵がいるため、敵軍後方への射撃には《鷹の目》が必要です。"
                }
            }
        }
        return null
    }

    fun performWeaponAttack(attacker: CombatUnit, intendedTarget: CombatUnit, targetPartIdx: Int = 0): String {
        canWeaponReach(attacker, intendedTarget)?.let { return it }

        // 誤射チェック（乱戦エリア外→乱戦エリア内の遠隔攻撃でターゲッティング無し）
        var actualTarget = intendedTarget
        var actualPartIdx = targetPartIdx
        if (attacker.attackKind != "melee" && attacker.area != intendedTarget.area && isMeleeArea(intendedTarget.area) && !attacker.hasTargeting) {
            val pool = units.filter { it.isActiveOnField() && it.area == intendedTarget.area }
            if (pool.isNotEmpty()) {
                actualTarget = pool[random.nextInt(pool.size)]
                actualPartIdx = 0
                log("  ⚠ 誤射発生！（《ターゲッティング》なし）→ 無作為に ${actualTarget.name} へ！")
            }
        }

        // かばう判定（単体攻撃時、同エリアの味方がかばう宣言していれば肩代わり）
        val coverer = units.firstOrNull {
            it.isAlly == actualTarget.isAlly && it.isActiveOnField() && it.area == actualTarget.area &&
                it.coverTargetId == actualTarget.id && !it.coverUsedThisRound
        }
        if (coverer != null) {
            coverer.coverUsedThisRound = true
            actualTarget = coverer
            actualPartIdx = 0
            log("  🛡 ${coverer.name} が ${intendedTarget.name} をかばった！")
        }

        val atkPart = attacker.primaryPart()
        val defPart = actualTarget.parts.getOrNull(actualPartIdx)?.takeIf { !it.isDefeated } ?: actualTarget.primaryPart()

        // 命中力判定
        val hitMod = attacker.bonusHit + attacker.hitPenalty()
        val hitRoll: Pair<Int, Int>?
        val hitVal: Int
        val hitAutoSuccess: Boolean
        val hitAutoFail: Boolean
        if (!attacker.isAlly && useMonsterFixedValue) {
            hitRoll = null
            hitVal = atkPart.hitFixed + hitMod
            hitAutoSuccess = false
            hitAutoFail = false
        } else {
            val (d1, d2) = roll2d6()
            hitRoll = Pair(d1, d2)
            val s = d1 + d2
            hitAutoFail = (s == 2)
            hitAutoSuccess = (s == 12)
            hitVal = atkPart.hitBase + hitMod + s
            if (hitAutoFail && attacker.isAlly) bonusExpFromFumble += 50
        }

        val hitDesc = if (hitRoll == null) "固定値$hitVal" else "${atkPart.hitBase + hitMod}+(${hitRoll.first},${hitRoll.second})=$hitVal"
        log("⚔ ${attacker.name} → ${actualTarget.name}(${defPart.name}) へ ${atkPart.attackMethod} 攻撃！")

        if (hitAutoFail) {
            log("  命中判定: $hitDesc 【1ゾロ自動失敗！】" + if (attacker.isAlly) "（経験点+50）" else "")
            attacker.hasActed = true
            return "MISS"
        }

        // 回避力判定
        val evaMod = actualTarget.evaPenalty()
        val evaRoll: Pair<Int, Int>?
        val evaVal: Int
        val evaAutoSuccess: Boolean
        val evaAutoFail: Boolean
        if (!actualTarget.isAlly && useMonsterFixedValue) {
            evaRoll = null
            evaVal = defPart.evaFixed + evaMod
            evaAutoSuccess = false
            evaAutoFail = false
        } else {
            val (d1, d2) = roll2d6()
            evaRoll = Pair(d1, d2)
            val s = d1 + d2
            evaAutoFail = (s == 2)
            evaAutoSuccess = (s == 12)
            evaVal = defPart.evaBase + evaMod + s
            if (evaAutoFail && actualTarget.isAlly) bonusExpFromFumble += 50
        }

        val evaDesc = if (evaRoll == null) "固定値$evaVal" else "${defPart.evaBase + evaMod}+(${evaRoll.first},${evaRoll.second})=$evaVal"
        val isHit = when {
            evaAutoSuccess -> false
            hitAutoSuccess || evaAutoFail -> true
            else -> hitVal > evaVal
        }
        log("  命中[$hitDesc] vs 回避[$evaDesc] → ${if (isHit) "【命中！】" else "回避成功"}")

        if (!isHit) {
            attacker.hasActed = true
            return "MISS"
        }

        // ダメージ算出
        val isMagicDmg = attacker.attackKind == "gun"
        var rawDmg: Int
        if (attacker.isAlly) {
            val critVal = (attacker.weaponC - if (attacker.isFencer) 1 else 0).coerceAtLeast(8)
            val res = rollRatingTableForCombat(attacker.weaponK, critVal)
            if (res.firstRollFumble) {
                bonusExpFromFumble += 50
                log("  威力表 k${attacker.weaponK}@$critVal: 1回目(1,1) 【1ゾロ！ダメージ0・経験点+50】")
                attacker.hasActed = true
                return "FUMBLE"
            }
            val addD = attacker.weaponDb + attacker.bonusDmg
            rawDmg = res.ratingSum + addD
            log("  威力表 k${attacker.weaponK}@$critVal: ${res.rollLog} = ${res.ratingSum} + 追加D($addD) = 算出$rawDmg")
        } else {
            val (baseBonus, exprStr) = parseMonsterDmgExpr(atkPart.damageExpr ?: "2d")
            val (d1, d2) = roll2d6()
            rawDmg = d1 + d2 + baseBonus + attacker.bonusDmg
            log("  打撃点($exprStr): ($d1,$d2)+$baseBonus = 算出$rawDmg")
        }

        // 合算ダメージ（全力攻撃・弱点）
        var combined = rawDmg
        if (attacker.fullAttackActive && !isMagicDmg) {
            combined += 4
            log("  ＋《全力攻撃Ⅰ》+4 → 合算$combined")
        }
        if (!actualTarget.isAlly && actualTarget.weaknessRevealed) {
            val weakBonus = calcWeaknessBonus(actualTarget.weaknessText, isMagicDmg)
            if (weakBonus > 0) {
                combined += weakBonus
                log("  ＋弱点(${actualTarget.weaknessText})+$weakBonus → 合算$combined")
            }
        }

        // 適用ダメージ（物理なら防護点軽減）
        val defTotal = if (isMagicDmg) 0 else (defPart.defPoint + actualTarget.bonusDef)
        val applied = (combined - defTotal).coerceAtLeast(0)
        defPart.currentHp -= applied
        val dmgLabel = if (isMagicDmg) "魔法" else "物理"
        log("  ${dmgLabel}ダメージ: 合算$combined - 防護$defTotal = 【適用 $applied 点】→ ${actualTarget.name}(${defPart.name}) 残HP ${defPart.currentHp}/${defPart.maxHp}")

        handlePostDamage(actualTarget, defPart)
        attacker.hasActed = true
        return "HIT"
    }

    // =========================================================================
    // 5. 魔法行使（攻撃・回復）
    // =========================================================================
    fun castMagic(caster: CombatUnit, magic: SqlMagic, target: CombatUnit, targetPartIdx: Int = 0): String {
        if (caster.movedThisTurn == MoveType.NORMAL) {
            return "通常移動を行った手番は魔法を行使できません（制限移動が必要）。"
        }
        val mpCost = magic.mpCost ?: 0
        val cPart = caster.primaryPart()
        if (cPart.currentMp < mpCost) return "MPが足りません（消費:$mpCost / 残:${cPart.currentMp}）。"

        // 射程チェック
        val dist = kotlin.math.abs(caster.area.ordinal - target.area.ordinal)
        val magicRange = when {
            magic.rangeShape.contains("2(") || magic.rangeShape.startsWith("2") -> 2
            magic.rangeShape.contains("1(") || magic.rangeShape.startsWith("1") -> 1
            else -> 0
        }
        if (dist > magicRange && !magic.rangeShape.contains("術者")) {
            return "射程外です（${magic.rangeShape} / 距離:$dist）。"
        }

        // 誤射チェック（形状:射撃）
        var actualTarget = target
        if (magic.rangeShape.contains("射撃") && caster.area != target.area && isMeleeArea(target.area) && !caster.hasTargeting) {
            val pool = units.filter { it.isActiveOnField() && it.area == target.area }
            if (pool.isNotEmpty()) {
                actualTarget = pool[random.nextInt(pool.size)]
                log("  ⚠ 射撃魔法が誤射！ → ${actualTarget.name} へ！")
            }
        }

        cPart.currentMp -= mpCost
        val (d1, d2) = roll2d6()
        val sum = d1 + d2
        val castVal = caster.magicPower + caster.hitPenalty() + sum
        log("✨ ${caster.name} は【${magic.name}】を行使！(MP-$mpCost / 達成値:${caster.magicPower}+($d1,$d2)=$castVal)")
        if (sum == 2) {
            if (caster.isAlly) bonusExpFromFumble += 50
            log("  【1ゾロ自動失敗！】（経験点+50）")
            caster.hasActed = true
            return "FUMBLE"
        }

        val tPart = actualTarget.parts.getOrNull(targetPartIdx)?.takeIf { !it.isDefeated } ?: actualTarget.primaryPart()
        val isHeal = magic.summary.contains("回復") || magic.name.contains("ヒール") || magic.name.contains("キュア")

        if (isHeal) {
            val k = magic.k ?: 10
            val res = rollRatingTableForCombat(k, 13) // 回復は原則クリティカルなし
            val healAmt = if (res.firstRollFumble) 0 else res.ratingSum + caster.magicPower
            val before = tPart.currentHp
            tPart.currentHp = (tPart.currentHp + healAmt).coerceAtMost(tPart.maxHp)
            log("  回復量(k$k+魔力${caster.magicPower}): ${res.rollLog} → +$healAmt (HP $before → ${tPart.currentHp}/${tPart.maxHp})")
        } else if (magic.k != null) {
            // 抵抗判定（精神抵抗力）
            val resRoll = if (!actualTarget.isAlly && useMonsterFixedValue) null else roll2d6()
            val resVal = if (resRoll == null) actualTarget.mndResBase + 7 else actualTarget.mndResBase + resRoll.first + resRoll.second
            val resisted = (sum != 12) && (resVal >= castVal)
            val crit = (magic.c ?: 10).coerceAtLeast(8)
            val dmgRes = rollRatingTableForCombat(magic.k, crit)
            if (dmgRes.firstRollFumble) {
                if (caster.isAlly) bonusExpFromFumble += 50
                log("  威力表 k${magic.k}@$crit: 1ゾロ（ダメージ0・経験点+50）")
            } else {
                var dmg = dmgRes.ratingSum + caster.magicPower
                if (!actualTarget.isAlly && actualTarget.weaknessRevealed) {
                    dmg += calcWeaknessBonus(actualTarget.weaknessText, isMagic = true)
                }
                val finalDmg = when {
                    resisted && magic.resistance.contains("消滅") -> 0
                    resisted && magic.resistance.contains("半減") -> ceil(dmg / 2.0).toInt()
                    else -> dmg
                }
                tPart.currentHp -= finalDmg
                log("  抵抗判定($resVal): ${if (resisted) "抵抗成功(${magic.resistance})" else "抵抗失敗"} → 魔法ダメージ【$finalDmg 点】→ ${actualTarget.name}(${tPart.name}) 残HP ${tPart.currentHp}/${tPart.maxHp}")
                handlePostDamage(actualTarget, tPart)
            }
        } else {
            log("  効果適用: ${magic.summary}")
        }

        caster.hasActed = true
        return "OK"
    }

    // =========================================================================
    // 6. ダメージ後処理・ターン遷移・敵AI・戦利品
    // =========================================================================
    private fun handlePostDamage(target: CombatUnit, part: UnitPart) {
        if (part.isDefeated) {
            log("  💥 ${target.name} の[${part.name}]がHP0以下！")
            if (target.isDefeated()) {
                if (!target.isAlly) {
                    target.excludedFromField = true
                    log("  ★ ${target.name} を撃破した！")
                } else {
                    log("  ⚠ ${target.name} は気絶した！（生死判定が必要）")
                }
            }
        }
        checkCombatEnd()
    }

    fun finishCurrentUnitTurn() {
        val cur = activeUnit()
        if (cur != null) cur.hasActed = true
        if (checkCombatEnd()) return

        val isAllySideTurn = (phase == CombatPhase.TURN_FIRST && allyFirst) ||
            (phase == CombatPhase.TURN_SECOND && !allyFirst)
        val remaining = if (isAllySideTurn) {
            activeAllies().filter { !it.hasActed }
        } else {
            activeEnemies().filter { !it.hasActed }
        }

        if (remaining.isNotEmpty()) {
            if (isAllySideTurn) {
                selectActiveUnit(remaining.first())
            } else {
                activeUnitId = remaining.first().id
            }
            return
        }

        // 陣営ターン終了 → もう一方の陣営または次ラウンドへ
        if (phase == CombatPhase.TURN_FIRST) {
            phase = CombatPhase.TURN_SECOND
            val nextSideIsAlly = !allyFirst
            val nextList = if (nextSideIsAlly) activeAllies() else activeEnemies()
            if (nextSideIsAlly) {
                log("--- PC陣営（後攻）の手番 ---")
                selectActiveUnit(nextList.firstOrNull())
            } else {
                activeUnitId = nextList.firstOrNull()?.id
                log("--- 敵陣営（後攻）の手番（「敵ターンを実行」を押してください） ---")
            }
        } else {
            beginRound(round + 1)
        }
    }

    /** 敵陣営の全未行動ユニットを基本戦闘ルールに沿って自動行動させる */
    fun runEnemyTurnAuto() {
        val todo = activeEnemies().filter { !it.hasActed }
        if (todo.isEmpty()) {
            finishCurrentUnitTurn()
            return
        }
        for (enemy in todo) {
            if (checkCombatEnd()) return
            selectActiveUnit(enemy)

            // 移動判断：近接敵が前線にいて味方が前線にいなければ前線突破を狙う
            if (enemy.attackKind == "melee") {
                val allyInSame = activeAllies().any { it.area == enemy.area }
                if (!allyInSame) {
                    val nextArea = when (enemy.area) {
                        BasicArea.ENEMY_BACK -> BasicArea.FRONTLINE
                        BasicArea.FRONTLINE -> BasicArea.ALLY_BACK
                        BasicArea.ALLY_BACK -> BasicArea.ALLY_BACK
                    }
                    if (nextArea != enemy.area) {
                        moveUnit(enemy, MoveType.NORMAL, nextArea)
                    }
                }
            }

            // 攻撃対象選定
            val reachable = activeAllies().filter { canWeaponReach(enemy, it) == null }
            if (reachable.isNotEmpty()) {
                val target = reachable.minByOrNull { it.primaryPart().currentHp } ?: reachable.first()
                // 複数部位の魔物は各部位ごとに攻撃
                val activeParts = enemy.parts.filter { !it.isDefeated && it.attackMethod != "なし" }
                if (activeParts.size <= 1) {
                    performWeaponAttack(enemy, target, 0)
                } else {
                    for (p in activeParts) {
                        if (checkCombatEnd()) return
                        val t = activeAllies().firstOrNull { canWeaponReach(enemy, it) == null } ?: break
                        // 一時的に攻撃部位を先頭扱いにして解決
                        val idx = enemy.parts.indexOf(p)
                        if (idx > 0) {
                            enemy.parts.removeAt(idx)
                            enemy.parts.add(0, p)
                        }
                        performWeaponAttack(enemy, t, 0)
                    }
                }
            } else {
                log("  ${enemy.name}: 攻撃可能な対象がおらず待機。")
            }
            enemy.hasActed = true
        }
        finishCurrentUnitTurn()
    }

    fun checkCombatEnd(): Boolean {
        if (phase == CombatPhase.SETUP || phase == CombatPhase.FINISHED) return phase == CombatPhase.FINISHED
        if (activeEnemies().isEmpty()) {
            phase = CombatPhase.FINISHED
            log("========== 戦闘勝利！ ==========")
            rollSpoilsReport()
            return true
        }
        if (activeAllies().isEmpty()) {
            phase = CombatPhase.FINISHED
            log("========== PC陣営全滅… ==========")
            return true
        }
        return false
    }

    fun endCombatManually(reason: String) {
        phase = CombatPhase.FINISHED
        log("========== 戦闘終了（$reason） ==========")
        if (enemies().any { it.isDefeated() }) rollSpoilsReport()
    }

    private fun rollSpoilsReport() {
        log("--- 【5. 戦闘後処理：戦利品獲得】 ---")
        val defeatedEnemies = enemies().filter { it.isDefeated() }
        var totalShards = 0
        for (e in defeatedEnemies) {
            totalShards += e.swordShards
            val (d1, d2) = roll2d6()
            val sum = d1 + d2
            val autoItems = e.spoils.filter { it.rollRange.contains("自動") }.map { it.itemText }
            val rolledItem = e.spoils.firstOrNull { !it.rollRange.contains("自動") && matchesRollRange(it.rollRange, sum) }?.itemText ?: "なし"
            val autoStr = if (autoItems.isNotEmpty()) "自動:[${autoItems.joinToString(", ")}] / " else ""
            log("  ${e.name}: ${autoStr}2d6=($d1,$d2)=$sum → $rolledItem")
        }
        if (totalShards > 0) log("  獲得〈剣のかけら〉合計: ${totalShards}個")
        if (bonusExpFromFumble > 0) log("  1ゾロボーナス経験点: +${bonusExpFromFumble}点")
    }

    // =========================================================================
    // 内部ヘルパー
    // =========================================================================
    private data class CombatRatingResult(val ratingSum: Int, val firstRollFumble: Boolean, val rollLog: String)

    private fun rollRatingTableForCombat(rating: Int, criticalValue: Int): CombatRatingResult {
        val k = rating.coerceIn(0, 100)
        val c = criticalValue.coerceAtLeast(8)
        var total = 0
        val partsLog = mutableListOf<String>()
        var count = 0
        while (count < 100) {
            count++
            val (d1, d2) = roll2d6()
            val sum = d1 + d2
            if (sum == 2) {
                if (count == 1) return CombatRatingResult(0, true, "(1,1)")
                partsLog.add("(1,1)->0")
                break
            }
            val dmg = calculator.lookupDamage(k, sum)
            total += dmg
            val isCrit = sum >= c
            partsLog.add("($d1,$d2)->$dmg" + if (isCrit) "*" else "")
            if (!isCrit) break
        }
        return CombatRatingResult(total, false, partsLog.joinToString("+"))
    }

    private fun parseMonsterDmgExpr(expr: String): Pair<Int, String> {
        val clean = expr.replace(" ", "")
        val m = Regex("2d([+-]\\d+)?", RegexOption.IGNORE_CASE).find(clean)
        val bonus = m?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        return Pair(bonus, clean)
    }

    private fun calcWeaknessBonus(weakness: String, isMagic: Boolean): Int {
        val m = Regex("\\+(\\d+)").find(weakness) ?: return 0
        val v = m.groupValues[1].toIntOrNull() ?: 0
        return when {
            !isMagic && weakness.contains("物理") -> v
            isMagic && weakness.contains("魔法") -> v
            else -> 0
        }
    }

    private fun matchesRollRange(rangeStr: String, roll: Int): Boolean {
        val s = rangeStr.replace(" ", "").replace("~", "-")
        val parts = s.split("-")
        return when {
            parts.size == 2 && parts[0].toIntOrNull() != null && parts[1].isBlank() -> roll >= parts[0].toInt()
            parts.size == 2 && parts[0].toIntOrNull() != null && parts[1].toIntOrNull() != null ->
                roll in parts[0].toInt()..parts[1].toInt()
            s.toIntOrNull() != null -> roll == s.toInt()
            else -> false
        }
    }

    /** テキストだけで戦況を一望できるフォーマット */
    fun formatBattlefieldText(): String {
        val sb = StringBuilder()
        sb.append("【第${round}ラウンド】 ${phase.label}  ")
        sb.append(if (useMonsterFixedValue) "[魔物:固定値]" else "[魔物:2d6]")
        sb.append("\n")

        for (area in listOf(BasicArea.ENEMY_BACK, BasicArea.FRONTLINE, BasicArea.ALLY_BACK)) {
            val tag = if (isMeleeArea(area)) "★" else "・"
            sb.append("────────────────────\n")
            sb.append("$tag ${areaDisplayName(area)}\n")
            val inArea = units.filter { !it.excludedFromField && it.area == area }
            if (inArea.isEmpty()) {
                sb.append("  （なし）\n")
            } else {
                for (u in inArea) {
                    val mark = if (u.id == activeUnitId) "▶" else " "
                    val side = if (u.isAlly) "[味]" else "[敵]"
                    sb.append("$mark $side ${u.name}  ${u.hpSummary()}${u.statusFlags()}\n")
                }
            }
        }
        return sb.toString().trimEnd()
    }
}
