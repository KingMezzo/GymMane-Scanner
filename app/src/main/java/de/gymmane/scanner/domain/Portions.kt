package de.gymmane.scanner.domain

/** Preset quantities always use the product's nutrition unit. Volumes never imply grams. */
enum class PortionKind(val label: String, val volume: Double? = null) {
    ORIGINAL("Ursprüngliche Portion"), STANDARD("Standardmenge"), CUSTOM("Eigene Menge"),
    TEASPOON("TL", 5.0), TABLESPOON("EL", 15.0), GLASS("Glas", 200.0), CUP("Tasse", 250.0),
    SLICE("Scheibe"), PIECE("Stück");

    val household: Boolean get() = this !in listOf(ORIGINAL, STANDARD, CUSTOM)
}

data class PortionPreset(val kind: PortionKind, val amount: Double?, val source: ServingSource,
    val estimated: Boolean = false)

data class ResolvedPortion(val kind: PortionKind, val amount: Double?, val source: ServingSource,
    val estimated: Boolean)

object Portions {
    private val household = PortionKind.entries.filter { it.household }
    private val spoonCategories = setOf("en:vegetable-oils", "en:honeys", "en:spices")
    private val sliceCategories = setOf("en:breads", "en:cheeses", "en:sausages")
    private val pieceCategories = setOf("en:cereal-bars", "en:energy-bars", "en:protein-bars", "en:fruits")
    private val drinkExclusions = setOf("en:beverage-preparations", "en:fruit-juice-concentrates",
        "en:milk-powders", "en:powdered-plant-milks")
    private val dryDrinks = setOf("en:coffees", "en:teas", "en:herbal-teas")

    fun suggested(product: Product): List<PortionKind> {
        val tags = product.categoryTags.toSet()
        return household.filter { kind -> when (kind) {
            PortionKind.TEASPOON, PortionKind.TABLESPOON -> tags.any { it in spoonCategories }
            PortionKind.GLASS, PortionKind.CUP -> "en:beverages" in tags && tags.none { it in drinkExclusions } &&
                (product.unit == QuantityUnit.ML || tags.none { it in dryDrinks })
            PortionKind.SLICE -> tags.any { it in sliceCategories }
            PortionKind.PIECE -> tags.any { it in sliceCategories || it in pieceCategories }
            else -> false
        } }
    }

    fun defaultKind(product: Product) = if (positive(product.servingAmount) != null)
        PortionKind.ORIGINAL else PortionKind.STANDARD

    fun options(product: Product): List<PortionPreset> {
        val suggested = suggested(product)
        val original = listOfNotNull(PortionPreset(PortionKind.ORIGINAL, positive(product.servingAmount),
            if (product.manual) ServingSource.USER else product.servingSource).takeIf {
            it.amount != null
        })
        val defaults = listOf(PortionKind.STANDARD, PortionKind.CUSTOM)
        val order = if (suggested.isEmpty()) defaults + household else suggested + defaults + household
        return original + order.distinct().map { kind ->
            val known = singleAmount(product, kind)
            when (kind) {
                PortionKind.STANDARD -> PortionPreset(kind, 100.0, ServingSource.STANDARD)
                PortionKind.CUSTOM -> PortionPreset(kind, null, ServingSource.USER)
                else -> if (known != null) PortionPreset(kind, known, product.servingSource)
                    else PortionPreset(kind, kind.volume?.takeIf { product.unit == QuantityUnit.ML },
                        ServingSource.PRESET, estimated = kind.volume != null)
            }
        }.filter { it.kind == PortionKind.CUSTOM || positive(it.amount) != null }
    }

    /** Strict count and complete name matching avoids interpreting arbitrary label fragments. */
    private fun singleAmount(product: Product, kind: PortionKind): Double? {
        val amount = positive(product.servingAmount) ?: return null
        if (!kind.household || product.servingSource == ServingSource.PACKAGING) return null
        val label = Serving.label(product.servingLabel) ?: return null
        val match = Regex("^(\\d+)\\s+(.+)$").matchEntire(label) ?: return null
        val count = match.groupValues[1].toDoubleOrNull()?.let(::positive) ?: return null
        val names = when (kind) {
            PortionKind.PIECE -> setOf("stück", "stücke", "piece", "pieces")
            PortionKind.SLICE -> setOf("scheibe", "scheiben", "slice", "slices")
            PortionKind.TEASPOON -> setOf("tl", "teelöffel", "tsp", "teaspoon", "teaspoons")
            PortionKind.TABLESPOON -> setOf("el", "esslöffel", "tbsp", "tablespoon", "tablespoons")
            PortionKind.GLASS -> setOf("glas", "gläser", "glass", "glasses")
            PortionKind.CUP -> setOf("tasse", "tassen", "cup", "cups")
            else -> emptySet()
        }
        if (match.groupValues[2].lowercase(java.util.Locale.ROOT) !in names) return null
        return positive(amount / count)
    }

    fun resolve(preset: PortionPreset, count: String = "1", perUnit: String? = null,
        custom: String = ""): ResolvedPortion {
        val own = perUnit != null
        val amount = when (preset.kind) {
            PortionKind.CUSTOM -> positive(parseNumber(custom))
            PortionKind.ORIGINAL, PortionKind.STANDARD -> preset.amount
            else -> {
                val quantity = positive(parseNumber(count))
                val unitAmount = if (own) positive(parseNumber(perUnit.orEmpty())) else preset.amount
                if (quantity == null || unitAmount == null) null else positive(quantity * unitAmount)
            }
        }
        return ResolvedPortion(preset.kind, amount, if (own) ServingSource.USER else preset.source,
            preset.estimated || (own && preset.kind.household))
    }

    fun nutrients(product: Product, portion: ResolvedPortion): Nutrients =
        if (portion.kind == PortionKind.ORIGINAL) product.nutrients(true, portion.amount)
        else portion.amount?.let { product.per100.scaled(it / 100.0) } ?: Nutrients()

    /** Exporting a selection cannot reassign the original OFF serving nutrient basis. */
    fun forExport(product: Product, portion: ResolvedPortion, label: String): Product? {
        val amount = positive(portion.amount) ?: return null
        if (!product.per100.canScale(amount / 100.0)) return null
        return product.copy(servingAmount = amount, servingLabel = label,
            servingSource = portion.source, perServing = Nutrients())
    }

    private fun positive(value: Double?): Double? = value?.takeIf { it.isFinite() && it > 0 }
}
