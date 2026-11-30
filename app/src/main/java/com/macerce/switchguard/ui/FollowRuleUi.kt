package com.macerce.switchguard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.R
import com.macerce.switchguard.core.Automation
import com.macerce.switchguard.core.DeviceCategory
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.FollowOff
import com.macerce.switchguard.core.FollowRule
import com.macerce.switchguard.core.FollowSpec
import java.util.UUID

/** Kapatma gecikmesi / açık kalma süresi adımları (saniye); değere dokununca elle yazılır. */
private val FOLLOW_STEPS = listOf(0, 10, 30, 60, 120, 300, 600, 900, 1800, 3600, 7200, 10800, 21600, 43200, 86400)

/**
 * "Bağlı cihaz": bir cihaz açılınca diğerini de aç, kapanınca onu da kapat (isteğe bağlı gecikmeyle) ya da şu kadar
 * süre sonra kapat. Tek ekranda kurulur; kayıt sıradan bir kuraldır ([FollowRule]). [initial] null = yeni.
 * [onAdvanced]: kuralı tam düzenleyicide aç (koşul, saat aralığı eklemek için).
 */
@Composable
internal fun FollowRuleDialog(
    initial: Automation?,
    devices: List<DeviceSnapshot>,
    onDismiss: () -> Unit,
    onSave: (Automation) -> Unit,
    onDelete: (() -> Unit)? = null,
    onAdvanced: (() -> Unit)? = null,
) {
    val choices = remember(devices) { devices.filter { !DeviceCategory.isCategory(it.id) && !it.sensorOnly && it.switches.isNotEmpty() } }
    val start = remember(initial) { initial?.let(FollowRule::parse) }
    var source by rememberSaveable { mutableStateOf(start?.source ?: choices.firstOrNull()?.id.orEmpty()) }
    var sourceCh by rememberSaveable { mutableIntStateOf(start?.sourceChannel ?: 0) }
    var target by rememberSaveable { mutableStateOf(start?.target ?: choices.firstOrNull { it.id != source }?.id.orEmpty()) }
    var targetCh by rememberSaveable { mutableIntStateOf(start?.targetChannel ?: 0) }
    var turnOn by rememberSaveable { mutableStateOf(start?.turnOn ?: true) }
    var off by rememberSaveable { mutableStateOf(start?.off ?: FollowOff.WITH_SOURCE) }
    var offSec by rememberSaveable { mutableIntStateOf(start?.offSeconds ?: 0) }
    var onSec by rememberSaveable { mutableIntStateOf(if (start?.off == FollowOff.AFTER_ON) start.offSeconds else 600) }
    val src = choices.firstOrNull { it.id == source }
    val tgt = choices.firstOrNull { it.id == target }
    val spec = FollowSpec(
        source, sourceCh, target, targetCh, turnOn,
        if (!turnOn) FollowOff.WITH_SOURCE else off,
        when { !turnOn || off == FollowOff.WITH_SOURCE -> offSec; off == FollowOff.AFTER_ON -> onSec; else -> 0 },
    )

    val autoName = if (src != null && tgt != null) "${channelLabel(src, sourceCh, true)} → ${channelLabel(tgt, targetCh, true)}" else ""
    AdaptiveSheet(
        stringResource(R.string.follow_title),
        onDismiss,
        footer = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (onDelete != null) TextButton(modifier = Modifier.tvFocusRing(), onClick = onDelete) { Text(stringResource(R.string.action_delete)) }
                Spacer(Modifier.weight(1f))
                Button(
                    enabled = spec.valid && src != null && tgt != null,
                    modifier = Modifier.tvFocusRing(),
                    onClick = {
                        val name = initial?.name ?: autoName
                        onSave(FollowRule.build(spec, initial?.id ?: UUID.randomUUID().toString(), name, initial?.enabled ?: true))
                    },
                ) { Text(stringResource(R.string.action_save)) }
            }
        },
    ) {
        Text(stringResource(R.string.follow_desc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FieldLabel(stringResource(R.string.follow_source))
        DeviceChooser(choices, source) { source = it.id; sourceCh = it.switches.keys.minOrNull() ?: 0 }
        if (src != null && src.isMultiChannel) {
            Spacer(Modifier.padding(top = 8.dp))
            ChannelChooser(src, sourceCh) { sourceCh = it }
        }
        FieldLabel(stringResource(R.string.follow_target))
        DeviceChooser(choices, target) { target = it.id; targetCh = it.switches.keys.minOrNull() ?: 0 }
        if (tgt != null && tgt.isMultiChannel) {
            Spacer(Modifier.padding(top = 8.dp))
            ChannelChooser(tgt, targetCh) { targetCh = it }
        }
        ToggleLine(stringResource(R.string.follow_turn_on), turnOn) { turnOn = it }
        FieldLabel(stringResource(R.string.follow_off_label))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val options = if (turnOn) FollowOff.entries else listOf(FollowOff.WITH_SOURCE)
            options.forEach { o ->
                ChoicePill(
                    stringResource(when (o) {
                        FollowOff.WITH_SOURCE -> R.string.follow_off_with
                        FollowOff.AFTER_ON -> R.string.follow_off_after
                        FollowOff.NEVER -> R.string.follow_off_never
                    }),
                    (if (turnOn) off else FollowOff.WITH_SOURCE) == o,
                    { off = o },
                )
            }
        }
        when (spec.off) {
            FollowOff.WITH_SOURCE -> Stepper(
                stringResource(R.string.follow_off_delay), offSec, FOLLOW_STEPS, zeroLabel = stringResource(R.string.automation_now),
                format = { secondsLabel(it) }, unit = StepUnit.SECONDS,
            ) { offSec = it }
            FollowOff.AFTER_ON -> Stepper(
                stringResource(R.string.follow_on_time), onSec, FOLLOW_STEPS.filter { it > 0 },
                format = { secondsLabel(it) }, unit = StepUnit.SECONDS,
            ) { onSec = it }
            FollowOff.NEVER -> Unit
        }
        if (spec.source == spec.target && spec.sourceChannel == spec.targetChannel) {
            Text(stringResource(R.string.follow_same_device), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp))
        }
        if (onAdvanced != null) {
            TextButton(modifier = Modifier.padding(top = 8.dp).tvFocusRing(), onClick = onAdvanced) { Text(stringResource(R.string.follow_advanced)) }
        }
        Spacer(Modifier.width(1.dp))
    }
}
