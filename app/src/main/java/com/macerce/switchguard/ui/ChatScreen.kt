package com.macerce.switchguard.ui

import com.macerce.switchguard.ui.theme.nextGlass
import com.macerce.switchguard.ui.theme.TabularStyle
import com.macerce.switchguard.ui.theme.LocalNextColors
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.GlassIconButton
import com.macerce.switchguard.ui.theme.AmbientBackdrop
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import com.macerce.switchguard.ui.theme.Brand
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.FilledIconButton
import android.app.Activity
import android.content.ActivityNotFoundException
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.macerce.switchguard.R
import com.macerce.switchguard.core.ActiveWindow
import com.macerce.switchguard.core.ChatCommand
import com.macerce.switchguard.core.ChatTemplate
import com.macerce.switchguard.core.DeviceGroup
import com.macerce.switchguard.core.Trigger
import com.macerce.switchguard.core.TriggerKind
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.service.ChatRunner
import com.macerce.switchguard.service.Speaker
import com.macerce.switchguard.ui.theme.raisedOnTile
import com.macerce.switchguard.ui.theme.tileColor
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.launch

/** Yanıtın altında gösterilen düğme. */
private enum class ChatAction { SET_LOCATION }

/** Sohbet satırı: kullanıcının yazdığı / söylediği ya da uygulamanın yanıtı. */
private data class ChatLine(
    val mine: Boolean,
    val text: String,
    val at: Long = System.currentTimeMillis(),
    val action: ChatAction? = null,
    /** [action] tamamlanınca yeniden gönderilecek komut (ör. konum seçilince "Kaç derece?"). */
    val retry: String? = null,
)

/** Mesaj cümle gibi görünsün: "kaç derece" → "Kaç derece" (Türkçede i → İ). */
private fun sentence(text: String, locale: Locale): String = text.replaceFirstChar { it.titlecase(locale) }

/** Ekran kapanıp açılınca konuşma kaybolmasın (uygulama açık kaldıkça). */
private val lines = mutableStateListOf<ChatLine>()

/** Uygulama içi sohbet: yazarak ya da mikrofona söyleyerek cihazları yönetme; altta hazır şablonlar (en çok kullanılan başta). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val templates = remember(version) { ChatRunner.templates(context) }
    val scope = rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ChatTemplate?>(null) }
    val listState = rememberLazyListState()
    val notUnderstood = stringResource(R.string.chat_not_understood)
    val chatTitle = stringResource(R.string.chat_title)
    val noVoice = stringResource(R.string.chat_voice_unavailable)
    val locale = LocalConfiguration.current.locales[0]
    var locationFor by remember { mutableStateOf<String?>(null) }
    var speak by remember { mutableStateOf(store.chatSpeak) }
    DisposableEffect(Unit) { onDispose { Speaker.stop() } }

    // Sesle komut: Android'in konuşma tanıma penceresi (uygulama mikrofon izni istemez); söylenen cümle doğrudan gönderilir.
    var onHeard by remember { mutableStateOf<(String) -> Unit>({}) }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull { it.isNotBlank() }?.let { onHeard(it) }
    }
    fun listen() {
        Speaker.stop()
        try {
            voice.launch(Speaker.listenIntent(context))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, noVoice, Toast.LENGTH_LONG).show()
        }
    }

    fun send(text: String, spoken: Boolean = false) {
        val t = text.trim()
        if (t.isEmpty() || busy) return
        lines += ChatLine(true, sentence(t, locale))
        input = ""
        busy = true
        scope.launch {
            val intent = ChatCommand.parse(t)
            val reply = runCatching { ChatRunner.reply(context, t, chatTitle) }.getOrElse { ChatRunner.Reply("⚠️ " + it.message.orEmpty()) }
            val answer = reply?.text ?: notUnderstood
            // Konum yoksa sıcaklık yanıtının altında doğrudan konum seçme düğmesi.
            val needsLocation = intent == ChatCommand.Intent.Temperature && (store.latitude == null || store.longitude == null)
            lines += ChatLine(false, answer, action = if (needsLocation) ChatAction.SET_LOCATION else null, retry = if (needsLocation) t else null)
            busy = false
            // Sesli komutun yanıtı okunur; yanıt bir soruysa ("Hangi kanal?") okuma bitince mikrofon yeniden açılır.
            if (spoken && speak) Speaker.say(context, answer) { if (reply?.ask == true) listen() }
            else if (spoken && reply?.ask == true) listen()
        }
    }
    onHeard = { send(it, spoken = true) }
    // Sona kaydır: hoş geldin + satırlar + (varsa) "yanıt hazırlanıyor".
    LaunchedEffect(lines.size, busy) { listState.animateScrollToItem(lines.size + if (busy) 1 else 0) }

    Box(Modifier.fillMaxSize()) {
    AmbientBackdrop()
    Column(Modifier.fillMaxSize().imePadding()) {
        AppTopBar(
            title = stringResource(R.string.chat_title),
            small = true,
            navigationIcon = { BackButton(onBack) },
            actions = {
                GlassIconButton(
                    onClick = {
                        speak = !speak
                        store.chatSpeak = speak
                        if (!speak) Speaker.stop()
                    },
                    contentDescription = stringResource(if (speak) R.string.chat_speak_on else R.string.chat_speak_off),
                    icon = if (speak) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    active = speak,
                    modifier = Modifier.padding(end = if (lines.isNotEmpty()) 6.dp else 8.dp),
                )
                if (lines.isNotEmpty()) GlassIconButton(
                    onClick = { lines.clear() },
                    contentDescription = stringResource(R.string.chat_clear),
                    icon = Icons.Rounded.DeleteSweep,
                    modifier = Modifier.padding(end = 8.dp),
                )
            },
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                val welcome = stringResource(R.string.chat_welcome)
                Bubble(remember(welcome) { ChatLine(false, welcome) })
            }
            items(lines) { line -> Bubble(line, onAction = { locationFor = line.retry ?: "" }) }
            if (busy) item { Typing() }
        }
        Text(
            stringResource(R.string.chat_templates),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp),
        )
        LazyRow(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(templates, key = { it.id }) { t ->
                val shape = CircleShape
                Row(
                    Modifier.tvFocusRing(shape)
                        .nextGlass(shape = shape, fill = LocalNextColors.current.glassElevated, accentBorder = if (t.automatic && t.enabled) MaterialTheme.colorScheme.primary else null)
                        .combinedClickable(onClick = { ChatRunner.countUse(context, t.id); send(t.text) }, onLongClick = { editing = t })
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (t.automatic && t.enabled) {
                        Icon(Icons.Rounded.Schedule, stringResource(R.string.chat_tpl_auto), Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.size(6.dp))
                    }
                    Text(t.name, style = MaterialTheme.typography.labelLarge)
                }
            }
            item {
                val shape = CircleShape
                Row(
                    Modifier.tvFocusRing(shape)
                        .nextGlass(shape = shape, fill = LocalNextColors.current.glassElevated, accentBorder = MaterialTheme.colorScheme.primary)
                        .combinedClickable(onClick = { editing = ChatTemplate(UUID.randomUUID().toString(), "", "") })
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(stringResource(R.string.chat_add_template), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(stringResource(R.string.chat_hint)) },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                // Videodaki dolu, çerçevesiz giriş kutusu.
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = tileColor(),
                    focusedContainerColor = tileColor(),
                    unfocusedBorderColor = LocalNextColors.current.glassBorderBottom,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                ),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send(input) }),
            )
            // Yazı yokken mikrofon, yazı varken gönder.
            // Videodaki yuvarlak, dolu mikrofon / gönder düğmesi.
            Spacer(Modifier.size(8.dp))
            if (input.isBlank()) {
                ChatOrb(Icons.Rounded.Mic, stringResource(R.string.chat_voice), enabled = !busy) { listen() }
            } else {
                ChatOrb(Icons.AutoMirrored.Rounded.Send, stringResource(R.string.chat_send), enabled = !busy) { send(input) }
            }
        }
    }
    }

    locationFor?.let { retry ->
        AlertDialog(
            onDismissRequest = { locationFor = null },
            title = { Text(stringResource(R.string.location_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.location_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LocationSetup(store, onChanged = {
                        locationFor = null
                        // Konum seçildi: soru kendiliğinden yeniden sorulur.
                        if (retry.isNotBlank()) send(retry)
                    })
                }
            },
            confirmButton = {
                TextButton(modifier = Modifier.tvFocusRing(), onClick = { locationFor = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    editing?.let { t ->
        TemplateDialog(
            initial = t,
            isNew = templates.none { it.id == t.id },
            onTry = { send(it) },
            onSave = { saved ->
                val list = ChatRunner.templates(context)
                ChatRunner.saveTemplates(context, if (list.any { it.id == saved.id }) list.map { if (it.id == saved.id) saved else it } else list + saved)
                editing = null
            },
            onDelete = {
                ChatRunner.saveTemplates(context, ChatRunner.templates(context).filterNot { it.id == t.id })
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

/** Işıklı mikrofon / gönder küresi: camgöbeği-mavi geçişli, dış halesi olan 52dp daire. */
@Composable
private fun ChatOrb(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val fill = if (enabled) Brush.linearGradient(listOf(scheme.primary, scheme.secondary)) else Brush.linearGradient(listOf(scheme.surfaceContainerHighest, scheme.surfaceContainerHighest))
    Box(
        Modifier
            .size(52.dp)
            .tvFocusRing(CircleShape)
            .drawBehind {
                if (enabled) {
                    drawCircle(
                        brush = Brush.radialGradient(listOf(scheme.primary.copy(alpha = if (dark) 0.42f else 0.26f), Color.Transparent), radius = size.minDimension * 0.95f),
                        radius = size.minDimension * 0.95f,
                    )
                }
            }
            .clip(CircleShape)
            .background(fill, CircleShape)
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.50f else 0.34f), Color.Transparent)), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (enabled) scheme.onPrimary else scheme.outline, modifier = Modifier.size(26.dp))
    }
}

/** Mesaj balonu: üstte gönderen ve saat, gönderen tarafın köşesi sivri; yanıtta varsa düğme. */
@Composable
private fun Bubble(line: ChatLine, onAction: () -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val context = LocalContext.current
    val shape = if (line.mine) RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp) else RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (line.mine) Alignment.End else Alignment.Start) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!line.mine) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = scheme.primary, modifier = Modifier.size(12.dp))
                Spacer(Modifier.size(4.dp))
            }
            Text(
                (if (line.mine) stringResource(R.string.chat_you) else stringResource(R.string.app_name)) +
                    " · " + android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(line.at)),
                style = MaterialTheme.typography.labelSmall.merge(TabularStyle),
                color = scheme.onSurfaceVariant,
            )
        }
        val bubbleModifier = if (line.mine) {
            // Kullanıcı balonu: derin petrol geçişi, üstünde beyaz yazı (iki temada da yüksek kontrast).
            val brush = if (dark) Brush.linearGradient(listOf(Color(0xFF066E6C), Color(0xFF082B47)))
            else Brush.linearGradient(listOf(Color(0xFF00766A), Color(0xFF054166)))
            Modifier.widthIn(max = 340.dp).clip(shape).background(brush, shape)
                .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent)), shape)
        } else {
            Modifier.widthIn(max = 340.dp).nextGlass(shape = shape, fill = LocalNextColors.current.glassElevated)
        }
        Column(bubbleModifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                line.text,
                color = if (line.mine) Brand.onActive else scheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (line.action == ChatAction.SET_LOCATION) {
                Box(Modifier.padding(top = 8.dp)) {
                    RuleActionPill(stringResource(R.string.chat_set_location), Icons.Rounded.Place, scheme.primary, onAction)
                }
            }
        }
    }
}

/** Yanıt beklenirken: "Yanıt hazırlanıyor…". */
@Composable
private fun Typing() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        Text(
            stringResource(R.string.chat_typing),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.nextGlass(shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

private enum class When { MANUAL, TIME, EVENT }

/** Şablonla çalışabilen olaylar (cihaz değişimi, güç, sıcaklık, gün doğumu/batımı). */
private val EVENT_KINDS = listOf(
    TriggerKind.TURNED_ON, TriggerKind.TURNED_OFF, TriggerKind.WENT_OFFLINE, TriggerKind.CAME_ONLINE,
    TriggerKind.POWER_ABOVE, TriggerKind.POWER_BELOW, TriggerKind.TEMP_ABOVE, TriggerKind.TEMP_BELOW,
    TriggerKind.SUNRISE, TriggerKind.SUNSET,
)

/** Şablon ekleme/düzenleme: ad, mesaj ve isteğe bağlı kendiliğinden çalışma (saat ya da olay). */
@Composable
private fun TemplateDialog(
    initial: ChatTemplate,
    isNew: Boolean,
    onTry: (String) -> Unit,
    onSave: (ChatTemplate) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val devices = remember { store.snapshotsWithGroups }
    val timePicker = rememberTimePicker()
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var text by rememberSaveable { mutableStateOf(initial.text) }
    var mode by rememberSaveable {
        mutableStateOf(if (initial.trigger != null) When.EVENT else if (initial.atMinute != null) When.TIME else When.MANUAL)
    }
    var minute by rememberSaveable { mutableStateOf(initial.atMinute ?: (19 * 60)) }
    var days by rememberSaveable { mutableStateOf(initial.days) }
    var kind by rememberSaveable { mutableStateOf(initial.trigger?.kind ?: TriggerKind.TURNED_ON) }
    // Cihaz + kanal "id/kanal" olarak tutulur.
    var target by rememberSaveable { mutableStateOf(initial.trigger?.takeIf { it.kind.usesDevice }?.let { "${it.deviceId}/${it.channel}" }) }
    var value by rememberSaveable { mutableStateOf(initial.trigger?.watts?.takeIf { it != 0.0 }?.let { fmt(it) } ?: "") }
    var enabled by rememberSaveable { mutableStateOf(initial.enabled) }
    val parses = ChatCommand.parse(text) != null

    val targets = remember(kind) {
        devices.filter { d -> !kind.usesWatts || d.hasEnergy }.flatMap { d ->
            if (kind.usesChannel && d.isMultiChannel && !DeviceGroup.isGroup(d.id)) d.switches.keys.sorted().map { "${d.id}/$it" }
            else listOf("${d.id}/${d.switches.keys.minOrNull() ?: 0}")
        }
    }
    val number = value.replace(',', '.').toDoubleOrNull()
    val needsValue = kind.usesWatts || kind.usesTemp
    val valid = name.isNotBlank() && parses && when (mode) {
        When.MANUAL, When.TIME -> true
        When.EVENT -> (!kind.usesDevice || target in targets) && (!needsValue || number != null)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isNew) R.string.chat_add_template else R.string.chat_edit_template)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.chat_tpl_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    text, { text = it },
                    label = { Text(stringResource(R.string.chat_tpl_message)) },
                    supportingText = {
                        Text(stringResource(if (text.isBlank() || parses) R.string.chat_tpl_message_help else R.string.chat_tpl_invalid))
                    },
                    isError = text.isNotBlank() && !parses,
                    modifier = Modifier.fillMaxWidth(),
                )
                Picker(
                    stringResource(R.string.chat_tpl_when), When.entries, mode,
                    text = {
                        stringResource(when (it) {
                            When.MANUAL -> R.string.chat_when_manual
                            When.TIME -> R.string.chat_when_time
                            When.EVENT -> R.string.chat_when_event
                        })
                    },
                    onPick = { mode = it },
                )
                when (mode) {
                    When.MANUAL -> Unit
                    When.TIME -> {
                        val title = stringResource(R.string.chat_tpl_time)
                        TextButton(onClick = { timePicker.pick(title, minute) { minute = it } }, modifier = Modifier.tvFocusRing()) {
                            Icon(Icons.Rounded.Schedule, null)
                            Spacer(Modifier.size(8.dp))
                            Text("$title: %02d:%02d".format(minute / 60, minute % 60))
                        }
                        DayChips(days) { days = it }
                    }
                    When.EVENT -> {
                        Picker(stringResource(R.string.chat_tpl_event), EVENT_KINDS, kind, text = { stringResource(it.shortTitle()) }, onPick = { kind = it })
                        if (kind.usesDevice) {
                            val byId = devices.associateBy { it.id }
                            Picker(
                                stringResource(R.string.chat_tpl_device), targets, target?.takeIf { it in targets },
                                text = { key ->
                                    val d = byId[key.substringBefore('/')]
                                    val ch = key.substringAfter('/').toIntOrNull() ?: 0
                                    if (d == null) key
                                    else if (kind.usesChannel && d.isMultiChannel) "${d.name} · " + channelName(d, ch) else d.name
                                },
                                onPick = { target = it },
                            )
                        }
                        if (needsValue) {
                            OutlinedTextField(
                                value, { value = it },
                                label = { Text(stringResource(if (kind.usesTemp) R.string.chat_tpl_degrees else R.string.chat_tpl_watts)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                if (mode != When.MANUAL) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.chat_tpl_enabled), Modifier.weight(1f))
                        Switch(enabled, { enabled = it }, Modifier.tvFocusRing())
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onTry(text) }, enabled = parses, modifier = Modifier.tvFocusRing()) {
                        Text(stringResource(R.string.chat_tpl_try))
                    }
                    if (!isNew) TextButton(onClick = onDelete, modifier = Modifier.tvFocusRing()) {
                        Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, modifier = Modifier.tvFocusRing(), onClick = {
                val trigger = if (mode != When.EVENT) null else Trigger(
                    kind,
                    deviceId = if (kind.usesDevice) target!!.substringBefore('/') else "",
                    channel = if (kind.usesDevice) target!!.substringAfter('/').toIntOrNull() ?: 0 else 0,
                    watts = if (needsValue) number ?: 0.0 else 0.0,
                )
                onSave(
                    initial.copy(
                        name = name.trim(), text = text.trim(), enabled = enabled,
                        atMinute = if (mode == When.TIME) minute else null,
                        days = if (mode == When.TIME) days else ActiveWindow.ALL_DAYS,
                        trigger = trigger,
                    )
                )
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

private fun fmt(v: Double): String = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
