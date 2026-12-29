package de.gymmane.scanner

import androidx.lifecycle.viewModelScope
import de.gymmane.scanner.data.*
import de.gymmane.scanner.domain.*
import de.gymmane.scanner.ui.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class SendFlowTest {
    private val dispatcher = StandardTestDispatcher()
    private val valid = Product("4006381333931", barcode = "4006381333931", name = "Testlebensmittel",
        per100 = Nutrients(100.0, 1.0, 10.0, 3.0))
    private val prefs = object : AutoSendSettings { override var autoSend = false }
    private var result = valid
    private val store = object : ProductStore {
        override suspend fun history() = listOf(result)
        override suspend fun lookup(barcode: String, refresh: Boolean) = ProductResult(result, cached = true)
        override suspend fun save(product: Product) { result = product }
        override suspend fun delete(product: Product) = Unit
    }
    private lateinit var vm: ScannerViewModel
    @Before fun setup() { Dispatchers.setMain(dispatcher); vm = ScannerViewModel(store, prefs) }
    @After fun cleanup() { vm.viewModelScope.cancel(); Dispatchers.resetMain() }

    @Test fun `default off scan does not queue a handoff`() = runTest(dispatcher) {
        vm.lookup(valid.id); advanceUntilIdle()
        assertEquals(Screen.PRODUCT, vm.state.value.screen)
        assertNull(vm.state.value.pendingSend)
        vm.back()
        assertEquals(Screen.SCAN, vm.state.value.screen)
    }

    @Test fun `auto on scan queues one handoff even for a cached product`() = runTest(dispatcher) {
        vm.setAutoSend(true); vm.lookup(valid.id); advanceUntilIdle()
        val event = vm.state.value.pendingSend!!
        assertTrue(prefs.autoSend)
        assertNotNull(vm.consumeSend(event.id))
        assertNull(vm.consumeSend(event.id))
        assertNull(vm.state.value.pendingSend)
    }

    @Test fun `refreshing a history product preserves the return to history and does not send`() = runTest(dispatcher) {
        vm.setAutoSend(true)
        vm.navigate(Screen.HISTORY)
        vm.open(valid)
        advanceUntilIdle()
        assertNull(vm.state.value.pendingSend)
        vm.lookup(valid.id, refresh = true)
        advanceUntilIdle()
        assertNull(vm.state.value.pendingSend)
        vm.navigate(Screen.SETTINGS)
        vm.back(Screen.PRODUCT)
        assertEquals(Screen.PRODUCT, vm.state.value.screen)
        vm.back()
        assertEquals(Screen.HISTORY, vm.state.value.screen)
    }

    @Test fun `saving edits to a history product preserves the return to history`() = runTest(dispatcher) {
        vm.navigate(Screen.HISTORY)
        vm.open(valid)
        advanceUntilIdle()
        vm.manual(valid)
        vm.save(valid.copy(name = "Updated"))
        advanceUntilIdle()
        assertEquals(Screen.PRODUCT, vm.state.value.screen)
        vm.back()
        assertEquals(Screen.HISTORY, vm.state.value.screen)
    }

    @Test fun `manual send works with auto off and leaving cancels unconsumed handoff`() = runTest(dispatcher) {
        vm.send(valid)
        assertNotNull(vm.state.value.pendingSend)
        vm.navigate(Screen.HISTORY)
        assertNull(vm.state.value.pendingSend)
    }

    @Test fun `settings preserves a food being edited until the form is closed`() = runTest(dispatcher) {
        vm.manual(valid)
        vm.navigate(Screen.SETTINGS)
        vm.navigate(Screen.MANUAL)

        assertEquals(Screen.MANUAL, vm.state.value.screen)
        assertEquals(valid, vm.state.value.editing)

        vm.navigate(Screen.SCAN)
        vm.manual()
        assertNull(vm.state.value.editing)
    }

    @Test fun `missing data blocks clipboard handoff until user edits and saves`() = runTest(dispatcher) {
        result = valid.copy(per100 = valid.per100.copy(protein = null))
        vm.setAutoSend(true); vm.lookup(valid.id); advanceUntilIdle()
        assertNull(vm.state.value.pendingSend)
        assertNotNull(vm.state.value.correction)
        assertTrue(vm.state.value.correctionError!!.contains("Eiweiß"))
        vm.editForSending()
        assertEquals(Screen.MANUAL, vm.state.value.screen)
        assertTrue(vm.state.value.editingForSend)
        vm.save(valid.copy(manual = true)); advanceUntilIdle()
        assertNotNull(vm.state.value.pendingSend)
        assertEquals(Screen.PRODUCT, vm.state.value.screen)
    }

    @Test fun `quick correction preserves base nutrition and selected amount`() = runTest(dispatcher) {
        vm.send(valid.copy(per100 = valid.per100.copy(protein = null)), quick = true)
        vm.editForSending()
        vm.navigate(Screen.SETTINGS)
        vm.navigate(Screen.MANUAL)
        vm.save(valid.copy(servingAmount = 30.0)); advanceUntilIdle()
        val root = org.json.JSONObject(vm.state.value.pendingSend!!.json)
        assertEquals("quick", root.getString("mode"))
        val food = root.getJSONObject("food")
        assertEquals(30.0, food.getDouble("grams"), 0.0)
        assertFalse(food.has("macros"))
        assertEquals(100.0, food.getJSONObject("per100").getDouble("kcal"), .00001)
        vm.consumeSend(vm.state.value.pendingSend!!.id)
        vm.send(valid.copy(name = ""))
        vm.editForSending()
        vm.save(valid.copy(servingAmount = 30.0)); advanceUntilIdle()
        val normal = org.json.JSONObject(vm.state.value.pendingSend!!.json)
        assertFalse(normal.has("mode"))
        assertEquals(30.0, normal.getJSONObject("food").getDouble("grams"), 0.0)
    }

    @Test fun `canceling correction never sends or changes product`() = runTest(dispatcher) {
        vm.send(valid.copy(name = "")); vm.dismissCorrection(); advanceUntilIdle()
        assertNull(vm.state.value.pendingSend)
        assertNull(vm.state.value.correction)
        assertEquals(valid, result)
    }

    @Test fun `saved preference is used by a new viewmodel without sending on startup`() = runTest(dispatcher) {
        vm.setAutoSend(true)
        vm.viewModelScope.cancel()
        vm = ScannerViewModel(store, prefs)
        advanceUntilIdle()
        assertTrue(vm.state.value.autoSend)
        assertNull(vm.state.value.pendingSend)
    }
}
