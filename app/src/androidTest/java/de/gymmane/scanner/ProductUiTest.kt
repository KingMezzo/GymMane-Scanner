package de.gymmane.scanner

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import de.gymmane.scanner.domain.*
import de.gymmane.scanner.ui.ProductScreen
import de.gymmane.scanner.ui.theme.GymManeTheme
import org.junit.Assert.*
import org.junit.Before
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.test.junit4.StateRestorationTester
import de.gymmane.scanner.i18n.T
import org.junit.Rule
import org.junit.Test

class ProductUiTest {
    @get:Rule val compose = createComposeRule()

    @Before fun configureLanguage() {
        T.configure(InstrumentationRegistry.getInstrumentation().targetContext, "de")
    }

    private fun choose(kind: PortionKind) {
        compose.onNodeWithTag("portion_selector").performScrollTo().performClick()
        compose.onNodeWithTag("portion_option_" + kind.name).performScrollTo().performClick()
    }

    @Test fun copiesExactNumbersAndRecalculatesPortion() {
        var copied = ""
        val fixture = Product("test", name = "UI-Testeintrag", servingAmount = 30.0, servingLabel = "1 Portion · 30 g",
            per100 = Nutrients(kcal = 400.0, protein = 80.0, carbs = 10.0, fat = 5.0))
        compose.setContent { GymManeTheme { ProductScreen(fixture, true, false, null, { _, value -> copied = value }, {}, {}, {}) } }
        compose.onNodeWithContentDescription("Eiweiß kopieren").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("80", copied) }
        compose.onNodeWithText("pro Portion").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Eiweiß kopieren").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("24", copied) }
        compose.onNodeWithContentDescription("kcal kopieren").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("120", copied) }
    }

    @Test fun missingValuesCannotBeCopied() {
        val fixture = Product("test", name = "Unvollständiger Testeintrag", per100 = Nutrients(kcal = 0.0))
        compose.setContent { GymManeTheme { ProductScreen(fixture, true, false, null, { _, _ -> }, {}, {}, {}) } }
        compose.onNodeWithContentDescription("Eiweiß kopieren").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithContentDescription("kcal kopieren").performScrollTo().assertIsEnabled()
    }
    @Test fun glassPresetCountAndInvalidAmountUpdateValuesAndSendState() {
        var copied = ""
        val p = Product("drink", name = "Fixture", unit = QuantityUnit.ML,
            categoryTags = listOf("en:beverages"), per100 = Nutrients(100.0, 4.0, 10.0, 2.0))
        compose.setContent { GymManeTheme {
            ProductScreen(p, true, false, null, { _, value -> copied = value }, {}, {}, {}, { _, _ -> })
        } }
        choose(PortionKind.GLASS)
        compose.onNodeWithText("Preset · Schätzwert").assertExists()
        compose.onNodeWithContentDescription("Eiweiß kopieren").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("8", copied) }
        compose.onNodeWithText("Anzahl").performScrollTo().performTextReplacement("2")
        compose.onNodeWithContentDescription("Eiweiß kopieren").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("16", copied) }
        compose.onNodeWithText("Anzahl").performScrollTo().performTextReplacement("0")
        compose.onNodeWithContentDescription("Eiweiß kopieren").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("An GymMane senden").assertIsNotEnabled()
        choose(PortionKind.STANDARD)
        compose.onNodeWithContentDescription("Eiweiß kopieren").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("4", copied) }
        compose.onNodeWithText("An GymMane senden").assertIsEnabled()
    }

    @Test fun missingPresetsAreHiddenAndCustomAmountSurvivesRestoration() {
        val restoration = StateRestorationTester(compose)
        var sent: Product? = null
        var quick = false
        val p = Product("honey", name = "Fixture", categoryTags = listOf("en:honeys"),
            per100 = Nutrients(100.0, 4.0, 10.0, 2.0))
        restoration.setContent { GymManeTheme {
            ProductScreen(p, true, false, null, { _, _ -> }, {}, {}, {}, { selected, mode -> sent = selected; quick = mode })
        } }
        compose.onNodeWithTag("portion_selector").performScrollTo().performClick()
        compose.onNodeWithTag("portion_option_TEASPOON").assertDoesNotExist()
        compose.onNodeWithTag("portion_option_SLICE").assertDoesNotExist()
        compose.onNodeWithTag("portion_option_CUSTOM").performClick()
        compose.onNodeWithText("Menge in g").performScrollTo().performTextReplacement("30")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("send_portion").assertTextContains("30 g", substring = true)
        compose.onNodeWithText("100 g").performScrollTo().performClick()
        compose.onNodeWithTag("send_portion").assertTextContains("30 g", substring = true)
        compose.onNodeWithText("Schnell eintragen").performClick()
        compose.runOnIdle {
            assertTrue(quick)
            assertEquals(30.0, sent!!.servingAmount!!, 0.0)
            assertEquals(ServingSource.USER, sent!!.servingSource)
            assertEquals(p.per100, sent!!.per100)
        }
    }

    @Test fun originalNutrientsWithoutWeightCannotBeReusedForCustomAmount() {
        val p = Product("unknown", name = "Fixture", servingLabel = "1 Stück",
            servingSource = ServingSource.OFF, perServing = Nutrients(protein = 6.0))
        compose.setContent { GymManeTheme { ProductScreen(p, true, false, null, { _, _ -> }, {}, {}, {}) } }
        compose.onNodeWithTag("portion_selector").performScrollTo().performClick()
        compose.onNodeWithTag("portion_option_ORIGINAL").assertDoesNotExist()
        compose.onNodeWithTag("portion_option_STANDARD").performClick()
        choose(PortionKind.CUSTOM)
        compose.onNodeWithText("Menge in g").performScrollTo().performTextReplacement("200")
        compose.onNodeWithContentDescription("Eiweiß kopieren").performScrollTo().assertIsNotEnabled()
    }

    @Test fun presetsAndSourceAreLocalizedInEnglish() {
        T.configure(InstrumentationRegistry.getInstrumentation().targetContext, "en")
        val p = Product("drink", name = "Fixture", unit = QuantityUnit.ML)
        compose.setContent { GymManeTheme { ProductScreen(p, true, false, null, { _, _ -> }, {}, {}, {}) } }
        choose(PortionKind.TEASPOON)
        compose.onNodeWithText("Preset · estimate").assertExists()
        compose.onNodeWithText("Amount per tsp").assertExists()
    }
}
