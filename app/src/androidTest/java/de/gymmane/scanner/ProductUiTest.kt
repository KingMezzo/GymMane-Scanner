package de.gymmane.scanner

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.test.platform.app.InstrumentationRegistry
import de.gymmane.scanner.data.ProductJson
import de.gymmane.scanner.domain.*
import de.gymmane.scanner.ui.ManualScreen
import de.gymmane.scanner.ui.ProductScreen
import de.gymmane.scanner.ui.theme.GymManeTheme
import de.gymmane.scanner.i18n.T
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ProductUiTest {
    @get:Rule val compose = createComposeRule()

    @Before fun configureLanguage() {
        T.configure(InstrumentationRegistry.getInstrumentation().targetContext, "de")
    }

    private fun choose(kind: PortionKind) {
        compose.onNodeWithTag("portion_option_" + kind.name).performScrollTo().performClick()
    }

    @Test fun tilesKeepBaseNutritionAndExportSelectedProductPortion() {
        var copied = ""
        var sent: Product? = null
        val p = Product("drink", name = "Fixture", unit = QuantityUnit.ML,
            servingAmount = 150.0, servingLabel = "1 Glas", servingSource = ServingSource.OFF,
            categoryTags = listOf("en:beverages"), per100 = Nutrients(100.0, 4.0, 10.0, 2.0))
        compose.setContent { GymManeTheme {
            ProductScreen(p, true, false, null, { _, value -> copied = value }, {}, {}, {}, { selected, _ -> sent = selected })
        } }
        compose.onNodeWithTag("portion_option_ORIGINAL").assertIsSelected()
        compose.onNodeWithTag("portion_option_TEASPOON").assertDoesNotExist()
        choose(PortionKind.GLASS)
        compose.onNodeWithTag("portion_option_GLASS").assertIsSelected()
        compose.onNodeWithText("Anzahl").performScrollTo().performTextReplacement("2")
        compose.onNodeWithContentDescription("Eiweiß kopieren").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("4", copied) }
        compose.onNodeWithText("An GymMane senden").performClick()
        compose.runOnIdle {
            assertEquals(300.0, sent!!.servingAmount!!, 0.0)
            assertEquals(p.per100, sent!!.per100)
        }
    }

    @Test fun unknownOriginalTileAndQuickAddRequireSelectedAmount() {
        val restoration = StateRestorationTester(compose)
        var sent: Product? = null
        var quick = false
        val p = Product("honey", name = "Fixture", categoryTags = listOf("en:honeys"),
            per100 = Nutrients(100.0, 4.0, 10.0, 2.0))
        restoration.setContent { GymManeTheme {
            ProductScreen(p, true, false, null, { _, _ -> }, {}, {}, {}, { selected, mode -> sent = selected; quick = mode })
        } }
        compose.onNodeWithTag("portion_option_ORIGINAL").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("portion_option_TEASPOON").assertDoesNotExist()
        choose(PortionKind.CUSTOM)
        compose.onNodeWithText("Menge in g").performScrollTo().performTextReplacement("30")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("portion_option_CUSTOM").assertIsSelected()
        compose.onNodeWithTag("send_portion").assertDoesNotExist()
        compose.onNodeWithText("Menge in g").performScrollTo().performTextClearance()
        compose.onNodeWithText("An GymMane senden").assertIsNotEnabled()
        compose.onNodeWithText("Schnell eintragen").assertIsNotEnabled()
        compose.onNodeWithText("Menge in g").performScrollTo().performTextReplacement("30")
        compose.onNodeWithText("Schnell eintragen").performClick()
        compose.runOnIdle { assertTrue(quick); assertEquals(30.0, sent!!.servingAmount!!, 0.0) }
    }

    @Test fun missingValuesCannotBeCopied() {
        val p = Product("test", name = "Fixture", per100 = Nutrients(kcal = 0.0))
        compose.setContent { GymManeTheme { ProductScreen(p, true, false, null, { _, _ -> }, {}, {}, {}) } }
        compose.onNodeWithContentDescription("Eiweiß kopieren").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithContentDescription("kcal kopieren").performScrollTo().assertIsEnabled()
    }

    @Test fun tilesAndFixedNutritionLabelAreLocalized() {
        T.configure(InstrumentationRegistry.getInstrumentation().targetContext, "en")
        val p = Product("drink", name = "Fixture", unit = QuantityUnit.ML, categoryTags = listOf("en:beverages"))
        compose.setContent { GymManeTheme { ProductScreen(p, true, false, null, { _, _ -> }, {}, {}, {}) } }
        choose(PortionKind.GLASS)
        compose.onNodeWithText("1 glass · Preset · estimate").assertExists()
        compose.onNodeWithText("NUTRITION PER 100 ML").performScrollTo().assertExists()
    }
    @Test fun cachedProductWithoutNameUsesEnglishFallback() {
        T.configure(InstrumentationRegistry.getInstrumentation().targetContext, "en")
        val fetched = ProductJson.fromApi("""{"status":1,"product":{}}""", "2999999999991")
        val cached = ProductJson.decode(ProductJson.encode(fetched))
        compose.setContent { GymManeTheme { ProductScreen(cached, true, false, null, { _, _ -> }, {}, {}, {}) } }

        compose.onNodeWithText("Product 2999999999991").assertIsDisplayed()
    }

    @Test fun calculatedValuesAreRoundedInEditorAndKeepPrecisionWhenUnchanged() {
        T.configure(InstrumentationRegistry.getInstrumentation().targetContext, "en")
        val product = Product("calculated", name = "Fixture", per100 = Nutrients(418.181818181818, 1.0, 2.0, 3.0))
        var saved: Product? = null
        compose.setContent { GymManeTheme { ManualScreen(product, "", false, null, { saved = it }, {}) } }

        compose.onNodeWithText("418.1818").assertIsDisplayed()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Save food"))
        compose.onNodeWithText("Save food").performClick()
        compose.runOnIdle {
            assertEquals(product.per100, saved!!.per100)
        }
    }

    @Test fun originalPortionHasFullRowAndQuickExports500mlWithBaseValues() {
        var payload = ""
        val p = Product("energy", name = "Fixture", unit = QuantityUnit.ML,
            servingAmount = 500.0, servingSource = ServingSource.OFF,
            per100 = Nutrients(10.0, 1.0, 2.0, 0.0))
        compose.setContent { GymManeTheme {
            ProductScreen(p, false, false, null, { _, _ -> }, {}, {}, {},
                { selected, quick -> payload = GymManeImport.serialize(selected, quick) })
        } }
        val original = compose.onNodeWithTag("portion_option_ORIGINAL").fetchSemanticsNode().boundsInRoot
        val standard = compose.onNodeWithTag("portion_option_STANDARD").fetchSemanticsNode().boundsInRoot
        compose.runOnIdle {
            assertTrue(original.width > standard.width * 2)
            assertTrue(original.bottom <= standard.top)
        }
        compose.onNodeWithText("OFF-Portion").assertDoesNotExist()
        compose.onNodeWithText("Schnell eintragen").performClick()
        compose.runOnIdle {
            val food = org.json.JSONObject(payload).getJSONObject("food")
            assertEquals(500.0, food.getDouble("grams"), 0.0)
            assertFalse(food.has("macros"))
            assertEquals(10.0, food.getJSONObject("per100").getDouble("kcal"), 0.0)
        }
        choose(PortionKind.STANDARD)
        compose.onNodeWithText("Schnell eintragen").performClick()
        compose.runOnIdle {
            val food = org.json.JSONObject(payload).getJSONObject("food")
            assertEquals(100.0, food.getDouble("grams"), 0.0)
            assertEquals(10.0, food.getJSONObject("per100").getDouble("kcal"), 0.0)
        }
    }
}
