package com.macerce.switchguard.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.R
import com.macerce.switchguard.core.HaForm

/** Seçim listelerinde bir satır: değer + gösterilen ad. */
internal data class HaChoice(val value: String, val label: String)

/**
 * Form alanlarının metinleri ve seçim kaynakları (kurulum adımı ya da servis için farklı çeviri anahtarları).
 * [entities]/[devices]/[areas]: varlık, cihaz ve alan seçicilerinin listesi.
 */
internal class HaFormContext(
    val label: (field: String, section: String?) -> String,
    val help: (field: String, section: String?) -> String?,
    val sectionLabel: (section: String) -> String,
    val optionLabel: (translationKey: String?, value: String, fallback: String?) -> String,
    val entities: (domains: List<String>) -> List<HaChoice>,
    val devices: () -> List<HaChoice>,
    val areas: () -> List<HaChoice>,
)

/** Alanları çizer; değerler [values]'da (düz anahtarlarla), hatalar [errors]'ta (alan → metin). */
@Composable
internal fun HaFormFields(
    fields: List<HaForm.Field>, values: SnapshotStateMap<String, Any?>, errors: Map<String, String>, ctx: HaFormContext,
    section: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (f in fields) HaField(f, values, errors, ctx, section)
    }
}

@Composable
private fun HaField(f: HaForm.Field, values: SnapshotStateMap<String, Any?>, errors: Map<String, String>, ctx: HaFormContext, section: String?) {
    val label = ctx.label(f.name, section) + if (f.required && f.kind !is HaForm.Kind.Bool) " *" else ""
    val help = ctx.help(f.name, section)
    val error = errors[f.name]
    val k = f.kind
    when (k) {
        is HaForm.Kind.Section -> {
            var open by remember { mutableStateOf(!k.collapsed) }
            Row(
                Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(8.dp)).clickable { open = !open }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(ctx.sectionLabel(f.name), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
            }
            if (open) HaFormFields(k.fields, values, errors, ctx, section = f.name)
            return
        }
        HaForm.Kind.Bool -> {
            val on = values[f.name] as? Boolean ?: (f.default as? Boolean) ?: false
            Row(
                Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(8.dp)).clickable { values[f.name] = !on }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.bodyLarge)
                    help?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Switch(on, { values[f.name] = it })
            }
            error?.let { ErrorLine(it) }
            return
        }
        is HaForm.Kind.Constant -> {
            Text("$label: ${k.value}", style = MaterialTheme.typography.bodyMedium)
            return
        }
        is HaForm.Kind.Select -> {
            val choices = k.options.map { HaChoice(it.value, ctx.optionLabel(k.translationKey, it.value, it.label)) }
            PickerField(label, help, error, choices, k.multiple, k.custom, values, f.name)
            return
        }
        is HaForm.Kind.EntityPick -> { PickerField(label, help, error, ctx.entities(k.domains), k.multiple, false, values, f.name); return }
        is HaForm.Kind.DevicePick -> { PickerField(label, help, error, ctx.devices(), k.multiple, false, values, f.name); return }
        is HaForm.Kind.AreaPick -> { PickerField(label, help, error, ctx.areas(), k.multiple, false, values, f.name); return }
        else -> Unit
    }
    // Metin girilen türler.
    val text = values[f.name]?.toString().orEmpty()
    val numeric = k is HaForm.Kind.Number || k is HaForm.Kind.ColorTemp
    val hint = when (k) {
        is HaForm.Kind.Number -> listOfNotNull(
            if (k.min != null && k.max != null) "${fmt(k.min)} – ${fmt(k.max)}" else null, k.unit,
        ).joinToString(" ").ifEmpty { null }
        is HaForm.Kind.ColorTemp -> "${k.min} – ${k.max} ${k.unit}"
        HaForm.Kind.Duration -> stringResource(R.string.ha_hint_duration)
        is HaForm.Kind.Clock -> k.format
        HaForm.Kind.ColorRgb -> stringResource(R.string.ha_hint_rgb)
        is HaForm.Kind.Raw -> stringResource(R.string.ha_hint_json)
        else -> null
    } ?: f.example?.let { stringResource(R.string.ha_hint_example, it) }
    val password = k is HaForm.Kind.Text && k.password
    val multiline = k is HaForm.Kind.Text && k.multiline
    OutlinedTextField(
        value = text, onValueChange = { values[f.name] = it }, label = { Text(label) },
        placeholder = hint?.let { { Text(it) } },
        singleLine = !multiline && k !is HaForm.Kind.Raw, minLines = if (multiline) 3 else 1,
        isError = error != null, modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = when {
                numeric -> KeyboardType.Decimal
                password -> KeyboardType.Password
                k is HaForm.Kind.Text && k.inputType == "email" -> KeyboardType.Email
                k is HaForm.Kind.Text && k.inputType == "url" -> KeyboardType.Uri
                else -> KeyboardType.Text
            },
        ),
        supportingText = (error ?: help)?.let { { Text(it) } },
    )
}

@Composable
private fun ErrorLine(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)

private fun fmt(d: Double): String = if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()

/**
 * Seçim alanı: dokununca liste penceresi açılır (çok seçenekte arama kutusu). [multiple]: işaret kutuları; [custom]:
 * listede olmayan değer de yazılabilir.
 */
@Composable
private fun PickerField(
    label: String, help: String?, error: String?, choices: List<HaChoice>, multiple: Boolean, custom: Boolean,
    values: SnapshotStateMap<String, Any?>, key: String,
) {
    var open by remember { mutableStateOf(false) }
    val raw = values[key]
    val selected: List<String> = when (raw) {
        is List<*> -> raw.map { it.toString() }
        null -> emptyList()
        else -> listOf(raw.toString()).filter { it.isNotEmpty() }
    }
    val shown = when {
        selected.isEmpty() -> stringResource(R.string.ha_pick_none)
        selected.size == 1 -> choices.firstOrNull { it.value == selected[0] }?.label ?: selected[0]
        else -> stringResource(R.string.ha_selected_count, selected.size)
    }
    Column {
        Row(
            Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(8.dp)).clickable { open = true }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(shown, style = MaterialTheme.typography.bodyLarge)
            }
            Icon(Icons.Rounded.ArrowDropDown, null)
        }
        (error ?: help)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    if (open) PickerDialog(label, choices, selected, multiple, custom, onDismiss = { open = false }) { picked ->
        values[key] = if (multiple) picked else picked.firstOrNull()
        open = false
    }
}

@Composable
private fun PickerDialog(
    title: String, choices: List<HaChoice>, initial: List<String>, multiple: Boolean, custom: Boolean,
    onDismiss: () -> Unit, onDone: (List<String>) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(initial) }
    val q = query.trim().lowercase()
    val list = choices.filter { q.isEmpty() || it.label.lowercase().contains(q) || it.value.lowercase().contains(q) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (choices.size > 8 || custom) OutlinedTextField(
                    query, { query = it.take(60) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.ha_search)) },
                )
                if (custom && query.isNotBlank() && choices.none { it.value == query.trim() }) {
                    TextButton(onClick = { onDone(if (multiple) picked + query.trim() else listOf(query.trim())) }, modifier = Modifier.tvFocusRing()) {
                        Text(stringResource(R.string.ha_use_value, query.trim()))
                    }
                }
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(list, key = { it.value }) { c ->
                        val on = c.value in picked
                        Row(
                            Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(8.dp)).clickable {
                                if (multiple) picked = if (on) picked - c.value else picked + c.value else onDone(listOf(c.value))
                            }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (multiple) Checkbox(on, null) else RadioButton(on, null)
                            Column(Modifier.padding(start = 8.dp)) {
                                Text(c.label, style = MaterialTheme.typography.bodyLarge)
                                if (c.label != c.value) Text(c.value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (multiple) TextButton(onClick = { onDone(picked) }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_save)) }
            else if (!initial.isEmpty()) TextButton(onClick = { onDone(emptyList()) }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.ha_clear)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
    )
}
