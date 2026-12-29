package com.example.sw25floating

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** 戦闘中の1部位ステータス（単部位も1要素で統一） */
data class CombatPartState(
    val partName: String,
    val attackMethod: String,
    val hitBase: Int?,
    val hitFixed: Int?,
    val damageExpr: String?,
    val evaBase: Int?,
    val evaFixed: Int?,
    val defPoint: Int,
    val maxHp: Int,
    val currentHp: Int,
    val maxMp: Int,
    val currentMp: Int,
    val isCore: Boolean = false
) {
    val isDefeated: Boolean get() = currentHp <= 0
}

/** 戦闘中に付与されるバフ・デバフ・宣言特技（既存の StatModifier と連動） */
data class CombatStatusEffect(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val sourceType: String = "buff", // "buff", "debuff", "feat", "art", "magic"
    val remainingRounds: Int = 1,    // -1 = 戦闘終了まで持続
    val modifiers: List<StatModifier> = emptyList()
)

/**
 * 戦闘の場に出ている1体分のアクター（PC / 魔物どちらでも統一管理）
 * 複数体召喚・剣のかけら強化・2mグリッド座標に対応
 */
data class CombatActor(
    val instanceId: String = UUID.randomUUID().toString(),
    val side: String,                 // "ally" | "enemy"
    val masterId: String,             // CharacterSheet.id or DbMonster.id
    val displayName: String,          // 例: "ゴブリンA", "ゴブリンB"
    val level: Int,
    val initiative: Int,
    val posX: Int = 0,                // 2m×2m グリッドX座標
    val posY: Int = 0,                // 2m×2m グリッドY座標
    val sizeGrid: Int = 1,            // 占有マス数（通常1、大型2〜）
    val swordShards: Int = 0,         // 剣のかけら個数（強化個体用）
    val vitResBase: Int = 0,
    val mndResBase: Int = 0,
    val hasActed: Boolean = false,
    val parts: List<CombatPartState>,
    val effects: List<CombatStatusEffect> = emptyList()
) {
    /** 剣のかけらによる生命・精神抵抗力ボーナス（SW2.5ルール準拠） */
    fun shardResistBonus(): Int = when {
        swordShards <= 0 -> 0
        swordShards <= 5 -> 1
        swordShards <= 10 -> 2
        swordShards <= 15 -> 3
        else -> 4
    }

    fun effectiveVitRes(): Int = vitResBase + shardResistBonus() + sumMod("vit_res")
    fun effectiveMndRes(): Int = mndResBase + shardResistBonus() + sumMod("mnd_res")

    fun sumMod(target: String): Int =
        effects.flatMap { it.modifiers }
            .filter { it.enabled && it.target == target }
            .sumOf { it.delta }

    /** コア部位が倒されているか、全部位がHP0以下なら戦闘不能 */
    fun isDefeated(): Boolean {
        val cores = parts.filter { it.isCore }
        return if (cores.isNotEmpty()) cores.all { it.isDefeated } else parts.all { it.isDefeated }
    }

    companion object {
        /** 魔物マスタから「複数体出現＋剣のかけら強化」済みインスタンスを生成 */
        fun spawnFromMonster(
            monster: DbMonster,
            suffix: String = "",
            swordShards: Int = 0,
            posX: Int = 0,
            posY: Int = 0
        ): CombatActor {
            val hpBonus = swordShards * 5
            val mpBonus = swordShards * 1
            val spawnedParts = monster.parts.map { p ->
                val isCore = p.name == monster.corePart || monster.parts.size == 1
                val mHp = (p.hp + hpBonus).coerceAtLeast(1)
                val mMp = (p.mp + mpBonus).coerceAtLeast(0)
                CombatPartState(
                    partName = p.name,
                    attackMethod = p.attack,
                    hitBase = p.hitBase,
                    hitFixed = p.hitFixed,
                    damageExpr = p.dmg,
                    evaBase = p.evaBase,
                    evaFixed = p.evaFixed,
                    defPoint = p.def,
                    maxHp = mHp,
                    currentHp = mHp,
                    maxMp = mMp,
                    currentMp = mMp,
                    isCore = isCore
                )
            }
            return CombatActor(
                side = "enemy",
                masterId = monster.id,
                displayName = if (suffix.isBlank()) monster.name else "${monster.name}$suffix",
                level = monster.level,
                initiative = monster.initiative,
                posX = posX,
                posY = posY,
                swordShards = swordShards,
                vitResBase = monster.vitResBase,
                mndResBase = monster.mndResBase,
                parts = spawnedParts
            )
        }
    }
}
