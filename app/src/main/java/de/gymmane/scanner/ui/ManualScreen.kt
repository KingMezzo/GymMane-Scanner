package de.gymmane.scanner.ui

import de.gymmane.scanner.i18n.T

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.gymmane.scanner.domain.*
import de.gymmane.scanner.ui.theme.*
import java.util.UUID

@Composable
fun ManualScreen(editing: Product?, initialBarcode: String, loading: Boolean, error: String?, onSave: (Product) -> Unit, onCancel: () -> Unit, forSending: Boolean = false) {
    val key = editing?.id ?: "new"
    var showDetails by rememberSaveable(key) { mutableStateOf(false) }
    var name by rememberSaveable(key) { mutableStateOf(editing?.takeIf { it.nameKnown }?.let { if (forSending) GymManeImport.foodName(it) else it.name }.orEmpty()) }
    var category by rememberSaveable(key) { mutableStateOf(editing?.category.orEmpty()) }
    var barcode by rememberSaveable(key) { mutableStateOf(editing?.barcode ?: initialBarcode) }
    var serving by rememberSaveable(key) { mutableStateOf(editing?.let { T.text(Serving.name(it)) }.orEmpty()) }
    var amount by rememberSaveable(key) { mutableStateOf(editing?.servingAmount?.let(::editableNumber) ?: if (forSending) "100" else "") }
    var ml by rememberSaveable(key) { mutableStateOf(editing?.unit == QuantityUnit.ML) }
    val original = editing?.per100 ?: Nutrients()
    var kcal by rememberSaveable(key) { mutableStateOf(original.kcal?.let(::editableNumber).orEmpty()) }
    var protein by rememberSaveable(key) { mutableStateOf(original.protein?.let(::editableNumber).orEmpty()) }
    var carbs by rememberSaveable(key) { mutableStateOf(original.carbs?.let(::editableNumber).orEmpty()) }
    var fat by rememberSaveable(key) { mutableStateOf(original.fat?.let(::editableNumber).orEmpty()) }
    var fiber by rememberSaveable(key) { mutableStateOf(original.fiber?.let(::editableNumber).orEmpty()) }
    var sugar by rememberSaveable(key) { mutableStateOf(original.sugar?.let(::editableNumber).orEmpty()) }
    var sodium by rememberSaveable(key) { mutableStateOf(original.sodium?.let(::editableNumber).orEmpty()) }
    var formError by rememberSaveable(key) { mutableStateOf<String?>(null) }
    val errorVisibility = rememberMotionVisibility(formError != null || error != null)
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "editor_1") { EditorField(T.text("Name *"), name, { name = it.take(200) }, modifier = Modifier.animateItem(fadeInSpec = Motion.spec(), placementSpec = Motion.spec(Motion.Layout), fadeOutSpec = Motion.spec(Motion.Exit, true))) }
        item(key = "editor_2") {
            SectionLabel(T.text("Angaben vom Etikett"), color = Apricot)
            Spacer(Modifier.height(8.dp))
            PillSwitch(listOf(T.text("je 100 g"), T.text("je 100 ml")), if (ml) 1 else 0, { ml = it == 1 }, Modifier.fillMaxWidth())
        }
        item(key = "editor_3") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EditorField(T.text("Kalorien *"), kcal, { kcal = it.take(12) }, true, "kcal", modifier = Modifier.weight(1f))
                    EditorField(T.text("Eiweiß *"), protein, { protein = it.take(12) }, true, "g", Apricot, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EditorField(T.text("Kohlenhydrate *"), carbs, { carbs = it.take(12) }, true, "g", Gold, modifier = Modifier.weight(1f))
                    EditorField(T.text("Fett *"), fat, { fat = it.take(12) }, true, "g", Sage, modifier = Modifier.weight(1f))
                }
            }
        }
        item(key = "editor_4") { ExpandRow(if (showDetails) T.text("Weniger Angaben") else T.text("Optionale Angaben"), showDetails, { showDetails = !showDetails }) }
        if (showDetails) {
        item(key = "editor_5") { EditorField(T.text("Kategorie (optional)"), category, { category = it.take(100) }, modifier = Modifier.animateItem(fadeInSpec = Motion.spec(), placementSpec = Motion.spec(Motion.Layout), fadeOutSpec = Motion.spec(Motion.Exit, true))) }
        item(key = "editor_6") { EditorField(T.text("Barcode (optional)"), barcode, { barcode = it.filter(Char::isDigit).take(13) }, numeric = true, enabled = editing == null, modifier = Modifier.animateItem(fadeInSpec = Motion.spec(), placementSpec = Motion.spec(Motion.Layout), fadeOutSpec = Motion.spec(Motion.Exit, true))) }
        item(key = "editor_7") { SectionLabel(T.text("Portion (optional)"), modifier = Modifier.animateItem(fadeInSpec = Motion.spec(), placementSpec = Motion.spec(Motion.Layout), fadeOutSpec = Motion.spec(Motion.Exit, true))) }
        item(key = "editor_8") { EditorField(T.text("Bezeichnung, z. B. 1 Messlöffel"), serving, { serving = it.take(100) }, modifier = Modifier.animateItem(fadeInSpec = Motion.spec(), placementSpec = Motion.spec(Motion.Layout), fadeOutSpec = Motion.spec(Motion.Exit, true))) }
        item(key = "editor_9") {
            EditorField(T.text("Portionsgröße"), amount, {
                amount = it.take(12)
                if (editing != null && parseNumber(unroundedInput(amount, editing.servingAmount)) != editing.servingAmount &&
                    serving == T.text(Serving.name(editing))) {
                    serving = T.text(Serving.DEFAULT_NAME)
                }
            }, true, if (ml) "ml" else "g", modifier = Modifier.animateItem(fadeInSpec = Motion.spec(), placementSpec = Motion.spec(Motion.Layout), fadeOutSpec = Motion.spec(Motion.Exit, true)))
            if (parseNumber(amount)?.takeIf { it > 0 } == null) Text(T.text("Ohne Portionsmenge wird eine Bezugsportion von 100 g bzw. 100 ml geteilt."),
                color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        item(key = "editor_10") { SectionLabel(T.text("Weitere Nährwerte (optional)"), color = Apricot, modifier = Modifier.animateItem(fadeInSpec = Motion.spec(), placementSpec = Motion.spec(Motion.Layout), fadeOutSpec = Motion.spec(Motion.Exit, true))) }
        item(key = "editor_11") { EditorField(T.text("Ballaststoffe"), fiber, { fiber = it.take(12) }, true, "g", modifier = Modifier.animateItem(fadeInSpec = Motion.spec(), placementSpec = Motion.spec(Motion.Layout), fadeOutSpec = Motion.spec(Motion.Exit, true))) }
        item(key = "editor_12") { EditorField(T.text("Zucker"), sugar, { sugar = it.take(12) }, true, "g", modifier = Modifier.animateItem(fadeInSpec = Motion.spec(), placementSpec = Motion.spec(Motion.Layout), fadeOutSpec = Motion.spec(Motion.Exit, true))) }
        item(key = "editor_13") { EditorField(T.text("Natrium"), sodium, { sodium = it.take(12) }, true, "g", modifier = Modifier.animateItem(fadeInSpec = Motion.spec(), placementSpec = Motion.spec(Motion.Layout), fadeOutSpec = Motion.spec(Motion.Exit, true))) }
        item(key = "editor_14") { Text(T.text("Auch die optionalen Werte gelten je 100 ${if (ml) "ml" else "g"}. Natrium wird in Gramm erfasst, nicht in Milligramm. Leere optionale Felder bleiben unbekannt."), color = Muted, style = MaterialTheme.typography.bodySmall) }
        }
        if (errorVisibility.currentState || errorVisibility.targetState) item(key = "editor_15") { MotionError((formError ?: error)?.let(T::text), errorVisibility) }
        item(key = "editor_16") {
            PrimaryButton(if (loading) T.text("Wird gespeichert …") else if (forSending) T.text("Speichern und an GymMane senden") else T.text("Lebensmittel speichern"), {
                val kcalInput = unroundedInput(kcal, original.kcal)
                val proteinInput = unroundedInput(protein, original.protein)
                val carbsInput = unroundedInput(carbs, original.carbs)
                val fatInput = unroundedInput(fat, original.fat)
                val fiberInput = unroundedInput(fiber, original.fiber)
                val sugarInput = unroundedInput(sugar, original.sugar)
                val sodiumInput = unroundedInput(sodium, original.sodium)
                val amountInput = unroundedInput(amount, editing?.servingAmount)
                val values = listOf(kcalInput, proteinInput, carbsInput, fatInput, fiberInput, sugarInput, sodiumInput)
                formError = ManualEntry.validate(name, barcode, amountInput, values)
                if (formError == null) {
                    val normalized = Barcode.normalize(barcode)
                    val base = editing ?: Product(id = normalized ?: "manual:${UUID.randomUUID()}", name = name.trim())
                    onSave(base.copy(
                        barcode = normalized, name = name.trim(), category = category.trim().ifEmpty { null },
                        servingLabel = Serving.label(serving), servingAmount = parseNumber(amountInput),
                        unit = if (ml) QuantityUnit.ML else QuantityUnit.G,
                        per100 = original.copy(kcal = parseNumber(kcalInput), protein = parseNumber(proteinInput),
                            carbs = parseNumber(carbsInput), fat = parseNumber(fatInput),
                            fiber = parseNumber(fiberInput), sugar = parseNumber(sugarInput), sodium = parseNumber(sodiumInput)),
                        perServing = Nutrients(), servingSource = ServingSource.USER, manual = true, nameKnown = true, fetchedAt = System.currentTimeMillis()))
                }
            }, Modifier.fillMaxWidth().animateItem(fadeInSpec = Motion.spec(), placementSpec = Motion.spec(Motion.Layout), fadeOutSpec = Motion.spec(Motion.Exit, true)), enabled = !loading, icon = Icons.Outlined.Check)
        }
        item(key = "editor_17") { TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().animateItem(fadeInSpec = Motion.spec(), placementSpec = Motion.spec(Motion.Layout), fadeOutSpec = Motion.spec(Motion.Exit, true)), enabled = !loading) { Text(T.text("Abbrechen"), color = Muted, style = MaterialTheme.typography.labelLarge) } }
    }
}

@Composable
private fun EditorField(label: String, value: String, onValueChange: (String) -> Unit, numeric: Boolean = false, unit: String? = null, accent: androidx.compose.ui.graphics.Color = Muted, enabled: Boolean = true, modifier: Modifier = Modifier) {
    AppTextField(value, onValueChange, label, modifier, numeric, unit, accent, enabled)
}

private fun editableNumber(value: Double): String = if (value.isFinite() && value >= 0) T.number(value) else ""

private fun unroundedInput(text: String, original: Double?): String {
    if (original == null || text.isEmpty()) return text
    val initial = editableNumber(original)
    return if (text.replace(',', '.') == initial.replace(',', '.')) original.toString() else text
}
