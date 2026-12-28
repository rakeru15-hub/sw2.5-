package com.example.sw25floating

import android.content.Context
import org.json.JSONObject
import kotlin.random.Random

data class DiceRollStep(
    val index: Int,
    val die1: Int,
    val die2: Int,
    val damage: Int,
    val isCritical: Boolean
) {
    val sum: Int get() = die1 + die2
}

data class CalculationResult(
    val rating: Int,
    val criticalValue: Int,
    val damageBonus: Int,
    val steps: List<DiceRollStep>,
    val totalDamage: Int,
    val capped: Boolean = false
) {
    fun formatOutput(): String {
        val sb = StringBuilder()
        sb.append("k【").append(rating).append("】@【").append(criticalValue)
            .append("】db【").append(damageBonus).append("】\n")
        for (step in steps) {
            sb.append(step.index).append("回目(")
                .append(step.die1).append(",").append(step.die2).append(")\n")
        }
        sb.append("ダメージは").append(totalDamage)
        if (capped) {
            sb.append("（上限100回で停止）")
        }
        return sb.toString()
    }

    fun formatDetailLine(): String {
        val parts = steps.map { it.damage.toString() }.toMutableList()
        parts.add("${damageBonus}(db)")
        return parts.joinToString(" + ") + " = $totalDamage"
    }
}

class RatingCalculator(context: Context) {
    private val table: Map<Int, IntArray> = loadTable(context)

    private fun loadTable(context: Context): Map<Int, IntArray> {
        val jsonText = context.assets.open("sw25_rating_table.json")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val root = JSONObject(jsonText)
        val array = root.getJSONArray("table")
        val map = HashMap<Int, IntArray>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val rating = obj.getInt("rating")
            val dmgArray = obj.getJSONArray("damages")
            val damages = IntArray(dmgArray.length()) { idx -> dmgArray.getInt(idx) }
            map[rating] = damages
        }
        return map
    }

    fun lookupDamage(rating: Int, rollSum: Int): Int {
        val damages = table[rating]
            ?: throw IllegalArgumentException("威力は0〜100の間で入力してください")
        if (rollSum !in 2..12) {
            throw IllegalArgumentException("出目は2〜12である必要があります")
        }
        return damages[rollSum - 2]
    }

    fun calculate(
        rating: Int,
        criticalValue: Int,
        damageBonus: Int,
        random: Random = Random.Default
    ): CalculationResult {
        require(rating in 0..100) { "威力(k)は0〜100で入力してください" }
        require(criticalValue >= 3) { "クリティカル値(@)は3以上で入力してください" }

        val steps = mutableListOf<DiceRollStep>()
        var ratingDamageTotal = 0
        var count = 0
        var capped = false
        val maxRolls = 100

        while (true) {
            count++
            val d1 = random.nextInt(1, 7)
            val d2 = random.nextInt(1, 7)
            val sum = d1 + d2
            val dmg = lookupDamage(rating, sum)
            // SW2.5: 出目2は自動失敗（ダメージ0・クリティカルなし）。@以上でクリティカル。
            val isCrit = sum > 2 && sum >= criticalValue
            steps.add(DiceRollStep(count, d1, d2, dmg, isCrit))
            ratingDamageTotal += dmg

            if (!isCrit) break
            if (count >= maxRolls) {
                capped = true
                break
            }
        }

        val total = ratingDamageTotal + damageBonus
        return CalculationResult(
            rating = rating,
            criticalValue = criticalValue,
            damageBonus = damageBonus,
            steps = steps,
            totalDamage = total,
            capped = capped
        )
    }
}
