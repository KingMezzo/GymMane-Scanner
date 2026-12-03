package de.gymmane.scanner.ui

import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextAlign
import de.gymmane.scanner.i18n.T

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import de.gymmane.scanner.domain.*
import de.gymmane.scanner.ui.theme.*
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
fun ProductImage(product: Product, modifier: Modifier = Modifier) {
    val source = product.localImage?.let(::File)?.takeIf { it.exists() } ?: product.imageUrl
    val context = LocalContext.current
    val reducedMotion = LocalReducedMotion.current
    val request = remember(source, context, reducedMotion) {
        ImageRequest.Builder(context).data(source).apply {
            if (reducedMotion) crossfade(false) else crossfade(Motion.Enter)
        }.build()
    }
    Surface(modifier, color = Field, shape = RoundedCornerShape(24.dp)) {
        if (source != null) SubcomposeAsyncImage(model = request, contentDescription = T.format("Produktbild: %1\$s", product.name),
            contentScale = ContentScale.Fit, modifier = Modifier.padding(12.dp),
            loading = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) } },
            error = { MissingImage() })
        else MissingImage()
    }
}

@Composable
private fun MissingImage() {
    BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
        val roomy = maxHeight >= 96.dp
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(Icons.Outlined.Restaurant, if (roomy) null else T.text("Kein Bild"), tint = Apricot, modifier = Modifier.size(if (roomy) 30.dp else 24.dp))
            if (roomy) Text(T.text("Kein Bild"), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun ProductScreen(product: Product, cached: Boolean, loading: Boolean, error: String?, onCopy: (String, String) -> Unit, onRefresh: () -> Unit, onScan: () -> Unit, onEdit: () -> Unit, onSend: ((Product, Boolean) -> Unit)? = null) {
    var portion by rememberSaveable(product.id, product.fetchedAt) { mutableStateOf(false) }
    val presets = remember(product) { Portions.options(product) }
    var selectedKind by rememberSaveable(product.id, product.fetchedAt) { mutableStateOf(Portions.defaultKind(product).name) }
    var countText by rememberSaveable(product.id, product.fetchedAt) { mutableStateOf("1") }
    var perUnitInputs by rememberSaveable(product.id, product.fetchedAt) { mutableStateOf(hashMapOf<String, String>()) }
    var customText by rememberSaveable(product.id, product.fetchedAt) { mutableStateOf("") }
    var customName by rememberSaveable(product.id, product.fetchedAt) { mutableStateOf("") }
    var details by rememberSaveable(product.id) { mutableStateOf(false) }
    var expanded by rememberSaveable(product.id) { mutableStateOf(false) }
    val preset = presets.firstOrNull { it.kind.name == selectedKind }
        ?: presets.first { it.kind == PortionKind.STANDARD }
    val resolved = Portions.resolve(preset, countText, perUnitInputs[selectedKind], customText)
    val amount = resolved.amount
    val amountText = if (preset.kind == PortionKind.CUSTOM) customText else amount?.let(T::number).orEmpty()
    val servingText = portionName(product, preset.kind, countText, customName)
    val canPortion = amount != null || (preset.kind == PortionKind.ORIGINAL && product.perServing.hasValues)
    val errorVisibility = rememberMotionVisibility(error != null)
    val n = if (portion) Portions.nutrients(product, resolved) else product.nutrients(false)
    val exportLabel = if (resolved.estimated) T.format("%1\$s (ca.)", servingText) else servingText
    val selectedForSend = Portions.forExport(product, resolved, exportLabel)
    val canSend = !loading && selectedForSend != null
    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ProductImage(product, Modifier.size(84.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        product.brand?.let { SectionLabel(it) }
                        Text(product.name, style = MaterialTheme.typography.headlineSmall)
                        if (cached) Text(T.text("Offline gespeichert"), color = Sage, style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 4.dp).background(Sage.copy(alpha = .14f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                    FilledIconButton(onClick = { onCopy(T.text("Name"), product.name) }, modifier = Modifier.size(40.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Surface, contentColor = Muted)) {
                        Icon(Icons.Outlined.ContentCopy, T.text("Name kopieren"), modifier = Modifier.size(17.dp))
                    }
                }
            }
            if (errorVisibility.currentState || errorVisibility.targetState) item { MotionError(error, errorVisibility) }
            item {
                PortionPicker(product, presets, preset, resolved, servingText, countText,
                    perUnitInputs[selectedKind], customText,
                    onSelect = { selectedKind = it.name; countText = "1"; portion = true },
                    onCount = { countText = it.take(24) },
                    onPerUnit = { value -> perUnitInputs = HashMap(perUnitInputs).apply { put(selectedKind, value.take(24)) } },
                    onCustom = { customText = it.take(24); portion = true })
            }
            item { Text(T.text("Anzeige der Nährwerte"), color = Muted, style = MaterialTheme.typography.labelMedium) }
            item { PillSwitch(listOf(T.text("pro Portion"), "100 ${product.unit.symbol}"), if (portion) 0 else 1,
                { portion = it == 0 }, Modifier.fillMaxWidth(), { it != 0 || canPortion }) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CopyField("kcal", n.kcal?.let(T::number), onCopy, Modifier.weight(1f), unit = "kcal", large = true)
                        CopyField(T.text("Eiweiß"), n.protein?.let(T::number), onCopy, Modifier.weight(1f), color = Apricot, unit = "g", large = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CopyField(T.text("Kohlenhydrate"), n.carbs?.let(T::number), onCopy, Modifier.weight(1f), color = Gold, unit = "g", large = true)
                        CopyField(T.text("Fett"), n.fat?.let(T::number), onCopy, Modifier.weight(1f), color = Sage, unit = "g", large = true)
                    }
                }
            }
            item { ExpandRow(if (expanded) T.text("Weniger Nährwerte") else T.text("Weitere Nährwerte"), expanded, { expanded = !expanded }) }
            item {
                AnimatedVisibility(expanded, enter = Motion.enter(), exit = Motion.exit()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CopyField(T.text("Ballaststoffe"), n.fiber?.let(T::number), onCopy, Modifier.fillMaxWidth(), unit = "g")
                    CopyField(T.text("Zucker"), n.sugar?.let(T::number), onCopy, Modifier.fillMaxWidth(), unit = "g")
                    CopyField(T.text("Natrium"), n.sodium?.let(T::number), onCopy, Modifier.fillMaxWidth(), unit = "g")
                }
            }
            }
            item { ExpandRow(if (details) T.text("Details schließen") else T.text("Portion & Produktdetails"), details, { details = !details }) }
            item {
                AnimatedVisibility(details, enter = Motion.enter(), exit = Motion.exit()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppTextField(if (preset.kind == PortionKind.CUSTOM) customName else servingText, {
                        customName = it.take(100)
                        customText = amount?.let(T::number).orEmpty()
                        selectedKind = PortionKind.CUSTOM.name
                        portion = true
                    }, T.text("Bezeichnung, z. B. 1 Messlöffel"))
                    AppTextField(amountText, {
                        customText = it.take(24)
                        customName = ""
                        selectedKind = PortionKind.CUSTOM.name
                        portion = true
                    }, T.format("Portionsgröße in %1\$s", product.unit.symbol), numeric = true,
                        unit = product.unit.symbol, isError = amount == null)
                    CopyField(T.text("Portion"), servingText, onCopy, Modifier.fillMaxWidth())
                    CopyField(if (product.unit == QuantityUnit.G) T.text("Gramm") else T.text("Milliliter"), amount?.let(T::number), onCopy, Modifier.fillMaxWidth())
                    CopyField(T.text("Kategorie"), product.category, onCopy, Modifier.fillMaxWidth())
                    CopyField("Barcode", product.barcode, onCopy, Modifier.fillMaxWidth())
                    if (product.manual) TextButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(T.text("Eintrag bearbeiten"), style = MaterialTheme.typography.labelLarge)
                    }
                    else TextButton(onClick = onRefresh, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(if (loading) T.text("Wird aktualisiert …") else T.text("Daten aktualisieren"), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            }
            item { Text(if (product.manual) T.text("Manueller Eintrag") else "Open Food Facts · ODbL", color = Muted, style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        }
        if (onSend != null) Surface(color = Background) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp)) {
                if (amount != null) Text(
                    T.format("Gesendet wird: %1\$s · %2\$s %3\$s", exportLabel, T.number(amount), product.unit.symbol),
                    color = Muted, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 8.dp).testTag("send_portion"))
                PrimaryButton(T.text("An GymMane senden"), { selectedForSend?.let { onSend(it, false) } }, Modifier.fillMaxWidth(), enabled = canSend, icon = Icons.AutoMirrored.Outlined.Send)
                TextButton(onClick = { selectedForSend?.let { onSend(it, true) } }, enabled = canSend, modifier = Modifier.fillMaxWidth()) {
                    Text(T.text("Nur Nährwerte senden"), style = MaterialTheme.typography.labelLarge, color = Muted)
                }
            }
        }
    }
}
