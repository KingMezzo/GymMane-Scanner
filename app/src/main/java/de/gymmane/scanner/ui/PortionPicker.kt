package de.gymmane.scanner.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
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
    resolved: ResolvedPortion, name: String, count: String, custom: String,
    onSelect: (PortionKind) -> Unit, onCount: (String) -> Unit,
    onCustom: (String) -> Unit) {
    val source = when (resolved.source) {
        ServingSource.OFF -> "Aus Open Food Facts"
        ServingSource.PACKAGING -> "Aus OFF-Verpackungsangaben"
        ServingSource.PRESET -> "Preset · Schätzwert"
        ServingSource.STANDARD -> "Standardmenge"
        ServingSource.USER -> "Eigene Angabe"
        ServingSource.UNKNOWN -> "Herkunft unbekannt"
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(T.text("Portion auswählen"))
        val rows = presets.filter { it.kind == PortionKind.ORIGINAL }.map { listOf(it) } +
            presets.filter { it.kind != PortionKind.ORIGINAL }.chunked(3)
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { option ->
                    val active = option.kind == preset.kind
                    val enabled = option.amount != null || option.kind == PortionKind.CUSTOM
                    val icon = when (option.kind) {
                        PortionKind.ORIGINAL -> Icons.Outlined.Inventory2
                        PortionKind.STANDARD -> Icons.Outlined.Straighten
                        PortionKind.CUSTOM -> Icons.Outlined.Edit
                        PortionKind.TEASPOON, PortionKind.TABLESPOON -> Icons.Outlined.Restaurant
                        PortionKind.GLASS -> Icons.Outlined.LocalDrink
                        PortionKind.CUP -> Icons.Outlined.Coffee
                        PortionKind.SLICE -> Icons.Outlined.BreakfastDining
                        PortionKind.PIECE -> Icons.Outlined.Cookie
                    }
                    Surface(onClick = { onSelect(option.kind) }, enabled = enabled,
                        modifier = Modifier.weight(1f).semantics { selected = active }
                            .testTag("portion_option_" + option.kind.name),
                        color = if (active) Apricot.copy(alpha = .14f) else Field,
                        border = if (active) BorderStroke(1.dp, Apricot) else null,
                        shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.heightIn(min = 80.dp).padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Icon(icon, null, Modifier.size(20.dp), tint = if (active) Apricot else Muted)
                            Text(T.text(if (option.kind == PortionKind.ORIGINAL)
                                Serving.DEFAULT_NAME else option.kind.label),
                                style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                            if (option.kind != PortionKind.CUSTOM) Text(option.amount?.let {
                                (if (option.estimated) T.text("ca.") + " " else "") + T.number(it) + " " + product.unit.symbol
                            } ?: T.text("Nicht angegeben"), color = Muted,
                                style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                            if (active) Text(name + " · " + T.text(source), color = Muted,
                                style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                        }
                    }
                }
                repeat(if (row.first().kind == PortionKind.ORIGINAL) 0 else 3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (preset.kind.household) {
            AppTextField(count, onCount, T.text("Anzahl"), Modifier.width(120.dp), numeric = true,
                isError = parseNumber(count)?.takeIf { it > 0 } == null)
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
