package com.example.sw25floating

import java.util.UUID

data class CombatPartState(
    val partName: String,
    val attackMethod: String,
    val hitBase: Int?,
    val hitFixed: Int?,
    val damageExpr: String?,
    val evaBase: Int?,
    val evaFixed: Int?,
    val defPoint: Int,
    val maxHp: Int?,
    val currentHp: Int?,
    val maxMp: Int,
    val currentMp: Int,
    val isCore: Boolean = false
) {
    val isDefeated: Boolean get() = maxHp != null && (currentHp ?: 0) <= 0
}

data class CombatStatusEffect(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val sourceType: String = "buff",
    val remainingRounds: Int = 1,
    val modifiers: List<StatModifier> = emptyList()
)

data class CombatActor(
    val instanceId: String = UUID.randomUUID().toString(),
    val side: String,
    val masterId: String,
    val displayName: String,
    val level: Int,
    val initiative: Int,
    val posX: Int = 0,
    val posY: Int = 0,
    val sizeGrid: Int = 1,
    val swordShards: Int = 0,
    val vitResBase: Int = 0,
    val mndResBase: Int = 0,
    val hasActed: Boolean = false,
    val parts: List<CombatPartState>,
    val effects: List<CombatStatusEffect> = emptyList()
) {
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

    fun isDefeated(): Boolean {
        val hpParts = parts.filter { it.maxHp != null }
        if (hpParts.isEmpty()) return false
        val cores = hpParts.filter { it.isCore }
        return if (cores.isNotEmpty()) cores.all { it.isDefeated } else hpParts.all { it.isDefeated }
    }

    companion object {
        fun spawnFromMonster(
            monster: DbMonster,
            suffix: String = "",
            swordShards: Int = 0,
            posX: Int = 0,
            posY: Int = 0
        ): CombatActor {
            val hpBonus = swordShards * 5
            val mpBonus = swordShards
            val spawned = monster.parts.flatMap { p ->
                val count = p.partCount.coerceAtLeast(1)
                (1..count).map { idx ->
                    val label = if (count > 1) "${p.name}$idx" else p.name
                    val mHp = p.hp?.let { (it + hpBonus).coerceAtLeast(1) }
                    val mMp = (p.mp + mpBonus).coerceAtLeast(0)
                    CombatPartState(
                        partName = label,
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
                        isCore = p.isCore
                    )
                }
            }
            return CombatActor(
                side = "enemy",
                masterId = monster.id,
                displayName = if (suffix.isBlank()) monster.name else "${monster.name}$suffix",
                level = monster.level,
                initiative = monster.initiative ?: 0,
                posX = posX,
                posY = posY,
                swordShards = swordShards,
                vitResBase = monster.vitResBase ?: 0,
                mndResBase = monster.mndResBase ?: 0,
                parts = spawned
            )
        }
    }
}
