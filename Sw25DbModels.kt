package com.example.sw25floating

data class SqlRace(
    val id: String,
    val name: String,
    val taint: Int,
    val diceA: String,
    val diceB: String,
    val diceC: String,
    val diceD: String,
    val diceE: String,
    val diceF: String,
    val languagesJson: String,
    val featuresJson: String
) {
    override fun toString(): String = name
}

data class SqlWeapon(
    val id: String,
    val name: String,
    val category: String,
    val rank: String,
    val usage: String,
    val reqStr: Int,
    val hit: Int,
    val k: Int,
    val c: Int,
    val db: Int,
    val price: Int?
) {
    override fun toString(): String = "$name ($usage) [$category/$rank] k$k @$c"
}

data class SqlArmor(
    val id: String,
    val name: String,
    val category: String,
    val rank: String,
    val reqStr: Int,
    val eva: Int,
    val def: Int,
    val price: Int?
) {
    override fun toString(): String = "$name [$category/$rank] 防$def 回$eva"
}

data class SqlMagic(
    val id: String,
    val name: String,
    val skillCategory: String,
    val level: Int,
    val mpCost: Int?,
    val k: Int?,
    val c: Int?,
    val rangeShape: String,
    val target: String,
    val resistance: String,
    val summary: String
) {
    override fun toString(): String = "$name ($skillCategory Lv.$level)"
}

data class DbMonsterPart(
    val name: String,
    val partCount: Int,
    val attack: String,
    val hitBase: Int?,
    val hitFixed: Int?,
    val dmg: String?,
    val evaBase: Int?,
    val evaFixed: Int?,
    val def: Int,
    val hp: Int?,
    val mp: Int,
    val isCore: Boolean
)

data class DbMonsterAbility(
    val partScope: String,
    val actionType: String,
    val name: String,
    val description: String
)

data class DbMonsterSpoil(
    val rollRange: String,
    val itemText: String
)

data class DbMonster(
    val id: String,
    val category: String,
    val level: Int,
    val name: String,
    val initiative: Int?,
    val notoriety: Int?,
    val weaknessVal: Int?,
    val weakness: String,
    val vitResBase: Int?,
    val mndResBase: Int?,
    val corePart: String,
    val extJson: String,
    val parts: List<DbMonsterPart>,
    val abilities: List<DbMonsterAbility> = emptyList(),
    val spoils: List<DbMonsterSpoil> = emptyList()
) {
    override fun toString(): String = "Lv.$level $name [$category]"
}
