package de.gymmane.scanner.domain

import java.math.BigDecimal
import java.math.RoundingMode

enum class QuantityUnit(val symbol: String) { G("g"), ML("ml") }

enum class ServingSource { UNKNOWN, OFF, PACKAGING, PRESET, STANDARD, USER }

data class Nutrients(
    val kcal: Double? = null,
    val protein: Double? = null,
    val carbs: Double? = null,
    val fat: Double? = null,
    val fiber: Double? = null,
    val sugar: Double? = null,
    val sodium: Double? = null,
    val salt: Double? = null,
    val saturated: Double? = null,
    val trans: Double? = null,
    val monounsaturated: Double? = null,
    val polyunsaturated: Double? = null,
    val cholesterol: Double? = null,
) {
    private fun values() = listOf(kcal, protein, carbs, fat, fiber, sugar, sodium,
        salt, saturated, trans, monounsaturated, polyunsaturated, cholesterol)

    fun scaled(factor: Double): Nutrients {
        fun scale(value: Double?): Double? = value?.takeIf { it.isFinite() && it >= 0 }
            ?.takeIf { factor.isFinite() && factor > 0 }?.times(factor)?.takeIf { it.isFinite() }
        return Nutrients(scale(kcal), scale(protein), scale(carbs), scale(fat), scale(fiber),
            scale(sugar), scale(sodium), scale(salt), scale(saturated), scale(trans),
            scale(monounsaturated), scale(polyunsaturated), scale(cholesterol))
    }

    fun canScale(factor: Double): Boolean = factor.isFinite() && factor > 0 &&
        values().all { it == null || (it.isFinite() && it >= 0 && (it * factor).isFinite()) }

    fun withFallback(other: Nutrients) = Nutrients(
        kcal ?: other.kcal, protein ?: other.protein, carbs ?: other.carbs,
        fat ?: other.fat, fiber ?: other.fiber, sugar ?: other.sugar, sodium ?: other.sodium,
        salt ?: other.salt, saturated ?: other.saturated, trans ?: other.trans,
        monounsaturated ?: other.monounsaturated, polyunsaturated ?: other.polyunsaturated,
        cholesterol ?: other.cholesterol,
    )
    val hasValues: Boolean get() = listOf(kcal, protein, carbs, fat, fiber, sugar, sodium,
        salt, saturated, trans, monounsaturated, polyunsaturated, cholesterol).any { it != null }
}

data class Product(
    val id: String,
    val barcode: String? = null,
    val name: String,
    val brand: String? = null,
    val category: String? = null,
    val imageUrl: String? = null,
    val localImage: String? = null,
    val servingLabel: String? = null,
    val servingAmount: Double? = null,
    val unit: QuantityUnit = QuantityUnit.G,
    val per100: Nutrients = Nutrients(),
    val perServing: Nutrients = Nutrients(),
    val manual: Boolean = false,
    val fetchedAt: Long = System.currentTimeMillis(),
    val nameKnown: Boolean = true,
    val servingSource: ServingSource = ServingSource.UNKNOWN,
    val categoryTags: List<String> = emptyList(),
) {
    fun nutrients(portion: Boolean, amount: Double? = servingAmount): Nutrients {
        if (!portion) return per100.scaled(1.0)
        if (amount == null) return perServing.scaled(1.0)
        if (!amount.isFinite() || amount <= 0) return Nutrients()
        val scaled = per100.scaled(amount / 100.0)
        return if (amount == servingAmount) scaled.withFallback(perServing.scaled(1.0)) else scaled
    }
}

/** Numeric clipboard values deliberately omit units and grouping separators. */
fun formatNumber(value: Double): String {
    if (!value.isFinite()) return "—"
    val decimal = BigDecimal.valueOf(value)
    val rounded = decimal.setScale(4, RoundingMode.HALF_UP)
    return (if (value != 0.0 && rounded.signum() == 0) decimal else rounded)
        .stripTrailingZeros().toPlainString().replace('.', ',')
}

fun parseNumber(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()
    ?.takeIf { it.isFinite() && it >= 0 }
