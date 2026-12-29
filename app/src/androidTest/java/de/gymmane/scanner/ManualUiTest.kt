package de.gymmane.scanner

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.viewModelScope
import androidx.test.platform.app.InstrumentationRegistry
import de.gymmane.scanner.data.ProductStore
import de.gymmane.scanner.data.ScannerSettings
import de.gymmane.scanner.domain.Product
import de.gymmane.scanner.domain.Nutrients
import de.gymmane.scanner.domain.QuantityUnit
import de.gymmane.scanner.i18n.T
import de.gymmane.scanner.ui.ManualScreen
import de.gymmane.scanner.ui.ScannerApp
import de.gymmane.scanner.ui.ScannerViewModel
import de.gymmane.scanner.ui.theme.GymManeTheme
import kotlinx.coroutines.cancel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ManualUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun manualFormBuildsProductFromExplicitInputs() {
        var saved: Product? = null
        compose.setContent { GymManeTheme { ManualScreen(null, "", false, null, { saved = it }, {}) } }
        compose.onNodeWithText("Name *").performScrollTo().performTextInput("Manueller UI-Test")
        compose.onNodeWithText("Kalorien *").performScrollTo().performTextInput("100")
        compose.onNodeWithText("Eiweiß *").performScrollTo().performTextInput("2,5")
        compose.onNodeWithText("Kohlenhydrate *").performScrollTo().performTextInput("10")
        compose.onNodeWithText("Fett *").performScrollTo().performTextInput("0")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Lebensmittel speichern"))
        compose.onNodeWithText("Lebensmittel speichern").performClick()
        compose.runOnIdle {
            assertNotNull(saved)
            assertEquals("Manueller UI-Test", saved!!.name)
            assertTrue(saved!!.manual)
            assertEquals(2.5, saved!!.per100.protein!!, .001)
            assertEquals(0.0, saved!!.per100.fat!!, 0.0)
            assertNull(saved!!.per100.sodium)
            assertNull(saved!!.barcode)
        }
    }

    @Test fun settingsRoundTripKeepsUnsavedEdits() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val settings = ScannerSettings(context)
        val onboardingComplete = settings.onboardingComplete
        val food = Product("manual:test", name = "Saved name", manual = true)
        val store = object : ProductStore {
            override suspend fun history() = listOf(food)
            override suspend fun lookup(barcode: String, refresh: Boolean) = error("Unexpected lookup")
            override suspend fun save(product: Product) = Unit
            override suspend fun delete(product: Product) = Unit
        }
        val viewModel = ScannerViewModel(store, settings)
        try {
            settings.onboardingComplete = true
            T.configure(context, "en")
            viewModel.manual(food)
            compose.setContent { GymManeTheme { ScannerApp(viewModel, updates = null) } }

            compose.onNodeWithText("Name *").performTextReplacement("Unsaved name")
            compose.onNodeWithContentDescription("Settings").performClick()
            compose.onNodeWithText("Settings").assertIsDisplayed()
            compose.onNodeWithContentDescription("Back to scanner").performClick()

            compose.onNodeWithText("Edit food").assertIsDisplayed()
            compose.onNodeWithText("Unsaved name").assertIsDisplayed()
        } finally {
            viewModel.viewModelScope.cancel()
            T.configure(context, "de")
            settings.onboardingComplete = onboardingComplete
        }
    }

    @Test fun editingServingAmountDoesNotKeepAnOldWholeCanName() {
        var saved: Product? = null
        val product = Product("can", name = "Drink", servingLabel = "1 Dose", servingAmount = 500.0,
            unit = QuantityUnit.ML, manual = true, per100 = Nutrients(2.0, 0.0, .9, 0.0))
        compose.setContent { GymManeTheme { ManualScreen(product, "", false, null, { saved = it }, {}) } }
        compose.onNodeWithText("Optionale Angaben").performScrollTo().performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Portionsgröße"))
        compose.onNodeWithText("Portionsgröße").performTextReplacement("250")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Lebensmittel speichern"))
        compose.onNodeWithText("Lebensmittel speichern").performClick()
        compose.runOnIdle {
            assertEquals("1 Portion", saved!!.servingLabel)
            assertEquals(250.0, saved!!.servingAmount!!, 0.0)
            assertEquals(product.per100, saved!!.per100)
        }
    }
}
