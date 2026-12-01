package de.gymmane.scanner.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import de.gymmane.scanner.domain.*
import de.gymmane.scanner.i18n.T
import de.gymmane.scanner.ui.theme.*

internal fun portionName(product: Product, kind: PortionKind, count: String, customName: String): String = when (kind) {
    PortionKind.ORIGINAL -> T.text(Serving.label(product.servingLabel) ?: Serving.DEFAULT_NAME)
    PortionKind.STANDARD -> T.text(Serving.DEFAULT_NAME)
    PortionKind.CUSTOM -> Serving.label(customName) ?: T.text(Serving.DEFAULT_NAME)
    else -> {
        val number = parseNumber(count)?.takeIf { it > 0 }
        val key = if (number == 1.0) kind.label else when (kind) {
            PortionKind.GLASS -> "Gläser"
            PortionKind.CUP -> "Tassen"
            PortionKind.SLICE -> "Scheiben"
            PortionKind.PIECE -> "Stücke"
            else -> kind.label
        }
        listOfNotNull(number?.let(T::number), T.text(key)).joinToString(" ")
    }
}

@Composable
internal fun PortionPicker(product: Product, presets: List<PortionPreset>, preset: PortionPreset,
    resolved: ResolvedPortion, name: String, count: String, perUnit: String?, custom: String,
    onSelect: (PortionKind) -> Unit, onCount: (String) -> Unit, onPerUnit: (String) -> Unit,
    onCustom: (String) -> Unit) {
    var open by remember(product.id, product.fetchedAt) { mutableStateOf(false) }
    val source = when (resolved.source) {
        ServingSource.OFF -> "Aus Open Food Facts"
        ServingSource.PACKAGING -> "Aus OFF-Verpackungsangaben"
        ServingSource.PRESET -> "Preset · Schätzwert"
        ServingSource.STANDARD -> "Standardmenge"
        ServingSource.USER -> "Eigene Angabe"
        ServingSource.UNKNOWN -> "Herkunft unbekannt"
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            Surface(onClick = { open = true }, modifier = Modifier.fillMaxWidth().testTag("portion_selector"),
                color = Field, shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SectionLabel(T.text("Portion auswählen"))
                        Text(name + resolved.amount?.let {
                            " · " + (if (resolved.estimated) T.text("ca.") + " " else "") + T.number(it) + " " + product.unit.symbol
                        }.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                    }
                    Icon(Icons.Outlined.KeyboardArrowDown, null, tint = Muted)
                }
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Field) {
                presets.forEach { option ->
                    DropdownMenuItem(text = {
                        Text(when (option.kind) {
                            PortionKind.ORIGINAL -> T.format("Ursprüngliche Portion: %1\$s",
                                T.text(Serving.label(product.servingLabel) ?: Serving.DEFAULT_NAME))
                            PortionKind.STANDARD -> "100 " + product.unit.symbol
                            else -> T.text(option.kind.label)
                        })
                    }, onClick = { open = false; onSelect(option.kind) },
                        modifier = Modifier.testTag("portion_option_" + option.kind.name))
                }
            }
        }
        Text(T.text(source), color = Muted, style = MaterialTheme.typography.bodySmall)
        if (preset.kind.household) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(count, onCount, T.text("Anzahl"), Modifier.weight(0.35f), numeric = true,
                    isError = parseNumber(count)?.takeIf { it > 0 } == null)
                val input = perUnit ?: preset.amount?.let(T::number).orEmpty()
                AppTextField(input, onPerUnit, T.format("Menge je %1\$s", T.text(preset.kind.label)),
                    Modifier.weight(0.65f), numeric = true, unit = product.unit.symbol,
                    isError = parseNumber(input)?.takeIf { it > 0 } == null)
            }
        } else if (preset.kind == PortionKind.CUSTOM) {
            AppTextField(custom, onCustom, T.format("Menge in %1\$s", product.unit.symbol),
                numeric = true, unit = product.unit.symbol, isError = resolved.amount == null)
        }
        if (resolved.amount == null) {
            Text(T.text(if (preset.kind == PortionKind.ORIGINAL) "Portionsmenge unbekannt. Zum Senden eine Menge wählen."
                else "Menge ergänzen, um die Portion zu berechnen und zu senden."),
                color = Muted, style = MaterialTheme.typography.bodySmall)
        } else if (!product.per100.canScale(resolved.amount / 100.0)) {
            Text(T.text("Diese Menge kann nicht sicher berechnet werden. Bitte eine andere Menge wählen."),
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}
