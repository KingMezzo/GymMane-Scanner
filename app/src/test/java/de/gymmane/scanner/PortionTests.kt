package de.gymmane.scanner

import de.gymmane.scanner.data.ProductJson
import de.gymmane.scanner.domain.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PortionTests {
    private val food = Product("test", name = "Fixture", per100 = Nutrients(100.0, 4.0, 10.0, 2.0))
    private fun parsed(fields: String, nutrients: String = "") = ProductJson.fromApi(
        """{"status":1,"product":{$fields,"nutriments":{$nutrients}}}""", "123")
    private fun preset(product: Product, kind: PortionKind) = Portions.options(product).single { it.kind == kind }
    private fun portion(product: Product, kind: PortionKind, count: String = "1", perUnit: String? = null,
        custom: String = "") = Portions.resolve(preset(product, kind), count, perUnit, custom)

    @Test fun `missing serving only offers standard and custom offline`() {
        assertEquals(PortionKind.STANDARD, Portions.defaultKind(food))
        assertEquals(listOf(PortionKind.ORIGINAL, PortionKind.STANDARD, PortionKind.CUSTOM), Portions.options(food).map { it.kind })
        assertEquals(100.0, portion(food, PortionKind.STANDARD).amount!!, 0.0)
        for (invalid in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertNull(preset(food.copy(servingAmount = invalid), PortionKind.ORIGINAL).amount)
        }
    }

    @Test fun `liquid glass and teaspoon counts recalculate from the same base`() {
        val drink = food.copy(unit = QuantityUnit.ML, categoryTags = listOf("en:beverages"))
        val glass = portion(drink, PortionKind.GLASS)
        assertEquals(200.0, glass.amount!!, 0.0)
        assertEquals(8.0, Portions.nutrients(drink, glass).protein!!, 0.0)
        val two = portion(drink, PortionKind.GLASS, count = "2")
        assertEquals(16.0, Portions.nutrients(drink, two).protein!!, 0.0)
        val oil = drink.copy(categoryTags = listOf("en:vegetable-oils"))
        val spoons = portion(oil, PortionKind.TEASPOON, count = "2")
        assertEquals(10.0, spoons.amount!!, 0.0)
        assertTrue(spoons.estimated)
        assertEquals(250.0, preset(drink, PortionKind.CUP).amount!!, 0.0)
        assertEquals(15.0, preset(oil, PortionKind.TABLESPOON).amount!!, 0.0)
    }

    @Test fun `only relevant liquid presets appear after the original OFF tile`() {
        val liquid = food.copy(unit = QuantityUnit.ML)
        assertEquals(listOf(PortionKind.ORIGINAL, PortionKind.STANDARD, PortionKind.CUSTOM),
            Portions.options(liquid).map { it.kind })
        val drink = liquid.copy(categoryTags = listOf("en:beverages"))
        assertEquals(listOf(PortionKind.ORIGINAL, PortionKind.GLASS, PortionKind.CUP,
            PortionKind.STANDARD, PortionKind.CUSTOM), Portions.options(drink).map { it.kind })
        assertNull(preset(drink, PortionKind.ORIGINAL).amount)
    }

    @Test fun `gram based honey hides spoons instead of requiring a density guess`() {
        val honey = food.copy(categoryTags = listOf("en:honeys"))
        assertEquals(listOf(PortionKind.ORIGINAL, PortionKind.STANDARD, PortionKind.CUSTOM), Portions.options(honey).map { it.kind })
        val own = portion(honey, PortionKind.CUSTOM, custom = "14")
        assertEquals(14.0, own.amount!!, 0.0)
        assertEquals(0.56, Portions.nutrients(honey, own).protein!!, .00001)
    }

    @Test fun `OFF count derives individual pieces while preserving the original serving`() {
        val p = parsed(""""serving_size":"2 Stück (30 g)"""", """"proteins_100g":4""")
        assertEquals(PortionKind.ORIGINAL, Portions.defaultKind(p))
        assertEquals(30.0, portion(p, PortionKind.ORIGINAL).amount!!, 0.0)
        assertEquals(15.0, preset(p, PortionKind.PIECE).amount!!, 0.0)
        val three = portion(p, PortionKind.PIECE, count = "3")
        assertEquals(45.0, three.amount!!, 0.0)
        assertEquals(1.8, Portions.nutrients(p, three).protein!!, .00001)
        assertEquals(ServingSource.OFF, three.source)
        assertFalse(three.estimated)
        assertEquals(30.0, p.servingAmount!!, 0.0)
    }

    @Test fun `explicit household weights beat generic volumes without changing units`() {
        val p = parsed(""""serving_size":"2 EL (30 g)"""")
        assertEquals(QuantityUnit.G, p.unit)
        assertEquals(15.0, preset(p, PortionKind.TABLESPOON).amount!!, 0.0)
        assertFalse(Portions.options(p).any { it.kind == PortionKind.TEASPOON })
        val english = p.copy(servingLabel = "2 slices")
        assertEquals(15.0, preset(english, PortionKind.SLICE).amount!!, 0.0)
        assertFalse(Portions.options(p.copy(servingLabel = "1/2 EL")).any { it.kind == PortionKind.TABLESPOON })
    }

    @Test fun `category groups order exact IDs and combine suggestions without duplicates`() {
        val spoons = listOf(PortionKind.TEASPOON, PortionKind.TABLESPOON)
        for (tag in listOf("en:vegetable-oils", "en:honeys", "en:spices")) {
            assertEquals(spoons, Portions.suggested(food.copy(categoryTags = listOf(tag))))
        }
        for (tag in listOf("en:breads", "en:cheeses", "en:sausages")) {
            assertEquals(listOf(PortionKind.SLICE, PortionKind.PIECE), Portions.suggested(food.copy(categoryTags = listOf(tag))))
        }
        for (tag in listOf("en:cereal-bars", "en:energy-bars", "en:protein-bars", "en:fruits")) {
            assertEquals(listOf(PortionKind.PIECE), Portions.suggested(food.copy(categoryTags = listOf(tag))))
        }
        val combined = food.copy(categoryTags = listOf("en:breads", "en:honeys", "en:honeys"))
        assertEquals(spoons + listOf(PortionKind.SLICE, PortionKind.PIECE), Portions.suggested(combined))
        assertTrue(Portions.suggested(food.copy(name = "Honey", categoryTags = listOf("en:snacks", "en:honeys-other"))).isEmpty())
    }

    @Test fun `dry tea powder and concentrates do not get drink suggestions`() {
        for (tag in listOf("en:beverage-preparations", "en:fruit-juice-concentrates", "en:milk-powders", "en:teas", "en:coffees")) {
            assertTrue(Portions.suggested(food.copy(categoryTags = listOf("en:beverages", tag))).isEmpty())
        }
        val tea = food.copy(unit = QuantityUnit.ML, categoryTags = listOf("en:beverages", "en:teas"))
        assertEquals(listOf(PortionKind.GLASS, PortionKind.CUP), Portions.suggested(tea))
    }

    @Test fun `structured OFF amount conflicting with text cannot derive base values`() {
        val p = parsed(""""serving_size":"30 g","serving_quantity":60,"serving_quantity_unit":"g"""",
            """"proteins_serving":6""")
        assertNull(p.servingAmount)
        assertNull(p.per100.protein)
        assertEquals(6.0, p.perServing.protein!!, 0.0)
        val units = parsed(""""serving_size":"30 g","serving_quantity":30,"serving_quantity_unit":"ml"""")
        assertNull(units.servingAmount)
        val ambiguous = parsed(""""serving_size":"30 g / 40 ml","serving_quantity":30""")
        assertNull(ambiguous.servingAmount)
        val multipack = parsed(""""serving_size":"2 x 60 g","serving_quantity":120""")
        assertNull(multipack.servingAmount)
    }

    @Test fun `packaging fallback retains a distinct source and is not a serving nutrition basis`() {
        val fields = """"product_quantity":500,"product_quantity_unit":"ml","packagings":[{"shape":"en:can","number_of_units":1}]"""
        val p = parsed(fields)
        assertEquals(ServingSource.PACKAGING, p.servingSource)
        assertEquals(500.0, p.servingAmount!!, 0.0)
        val unknown = parsed(fields, """"proteins_serving":6""")
        assertNull(unknown.servingAmount)
        assertNull(unknown.per100.protein)
    }

    @Test fun `unknown original serving never lends nutrients to custom or standard amounts`() {
        val p = parsed(""""serving_size":"1 Stück"""", """"proteins_serving":6""")
        assertEquals(PortionKind.STANDARD, Portions.defaultKind(p))
        assertNull(preset(p, PortionKind.ORIGINAL).amount)
        assertEquals(6.0, p.nutrients(true).protein!!, 0.0)
        assertFalse(Portions.nutrients(p, portion(p, PortionKind.STANDARD)).hasValues)
        val own = portion(p, PortionKind.CUSTOM, custom = "200")
        assertNull(Portions.nutrients(p, own).protein)
        val selected = Portions.forExport(p, own, "Own")!!
        assertNull(selected.per100.protein)
        assertFalse(selected.perServing.hasValues)
    }

    @Test fun `known original basis survives selection and exports base values and new amount`() {
        val p = parsed(""""product_name":"Fixture","serving_size":"150 g"""",
            """"energy-kcal_serving":90,"proteins_serving":6,"carbohydrates_serving":12,"fat_serving":3""")
        val own = portion(p, PortionKind.CUSTOM, custom = "200")
        assertEquals(8.0, Portions.nutrients(p, own).protein!!, .00001)
        val selected = Portions.forExport(p, own, "Custom")!!
        val exported = JSONObject(GymManeImport.serialize(selected)).getJSONObject("food")
        assertEquals(200.0, exported.getDouble("grams"), 0.0)
        assertEquals(4.0, exported.getJSONObject("per100").getDouble("protein"), .00001)
        assertEquals(150.0, p.servingAmount!!, 0.0)
        assertEquals(6.0, p.perServing.protein!!, 0.0)
        assertFalse(selected.perServing.hasValues)
    }

    @Test fun `invalid and overflowing counts or mappings cannot export or retain old nutrients`() {
        for (text in listOf("", "0", "-1", "NaN", "Infinity", "bad")) {
            val p = Portions.resolve(PortionPreset(PortionKind.SLICE, 30.0, ServingSource.OFF), count = text)
            assertNull(p.amount)
            assertFalse(Portions.nutrients(food, p).hasValues)
            assertNull(Portions.forExport(food, p, "Slice"))
            assertNull(Portions.resolve(PortionPreset(PortionKind.SLICE, 30.0, ServingSource.OFF), perUnit = text).amount)
        }
        assertNull(Portions.resolve(PortionPreset(PortionKind.PIECE, 1e308, ServingSource.OFF), count = "1e308").amount)
        val large = food.copy(per100 = Nutrients(kcal = 1e308))
        val own = portion(large, PortionKind.CUSTOM, custom = "1000")
        assertNull(Portions.nutrients(large, own).kcal)
        assertNull(Portions.forExport(large, own, "Own"))
        assertFalse(large.per100.scaled(Double.POSITIVE_INFINITY).hasValues)
        assertEquals("—", formatNumber(Double.NaN))
        assertEquals("0,0000001", formatNumber(0.0000001))
    }

    @Test fun `partial nutrients stay unknown and real zero survives all scales`() {
        val partial = food.copy(per100 = Nutrients(protein = 0.0, sugar = 2.0, salt = .5))
        val n = Portions.nutrients(partial, portion(partial, PortionKind.CUSTOM, custom = "200"))
        assertEquals(0.0, n.protein!!, 0.0)
        assertEquals(4.0, n.sugar!!, 0.0)
        assertEquals(1.0, n.salt!!, 0.0)
        assertNull(n.kcal)
        assertNull(n.fiber)
    }

    @Test fun `cache roundtrip preserves categories source and original basis with legacy defaults`() {
        val p = parsed(""""serving_size":"2 Stück (30 g)","categories_tags":["en:cereal-bars","en:snacks"],"categories_hierarchy":["en:cereal-bars","en:plant-based-foods"]""",
            """"proteins_serving":6""")
        assertEquals(p, ProductJson.decode(ProductJson.encode(p)))
        assertEquals(listOf("en:cereal-bars", "en:snacks", "en:plant-based-foods"), p.categoryTags)
        val legacy = JSONObject(ProductJson.encode(p)).apply { remove("servingSource"); remove("categoryTags") }
        val cached = ProductJson.decode(legacy.toString())
        assertEquals(ServingSource.UNKNOWN, cached.servingSource)
        assertTrue(cached.categoryTags.isEmpty())
        assertEquals(30.0, cached.servingAmount!!, 0.0)
        assertTrue(Portions.options(cached).any { it.kind == PortionKind.CUSTOM })
    }
}
