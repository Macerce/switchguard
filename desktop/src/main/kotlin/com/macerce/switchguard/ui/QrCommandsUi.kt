package com.macerce.switchguard.ui

import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.macerce.switchguard.R
import com.macerce.switchguard.core.AccessKind
import com.macerce.switchguard.core.DeviceGroup
import com.macerce.switchguard.core.QrCommand
import com.macerce.switchguard.core.QrCommand.Kind
import com.macerce.switchguard.core.QrCommand.Op
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.service.QrRunner

/** Seçilebilecek bir hedef: kimlik, görünen ad, kanal sayısı ve türe özgü işlem listesi. */
private data class QrPick(val id: String, val name: String, val channels: List<Int>, val ops: List<Op>)

/**
 * Ayarlar > QR komutları: bir işi (cihaz aç/kapat/parlaklık, sahne, otomasyon, döngü, kapı/garaj/panjur,
 * evde/dışarıda) QR koda çevir; paylaş/yazdır. Üstte uygulama içi tarayıcı.
 */
@Composable
fun QrCommandsPage() {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val tv = LocalIsTv.current

    Text(
        stringResource(R.string.qr_page_intro),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )

    var kind by rememberSaveable { mutableStateOf(Kind.DEVICE) }
    var targetId by rememberSaveable { mutableStateOf("") }
    var channel by rememberSaveable { mutableIntStateOf(0) }
    var op by rememberSaveable { mutableStateOf(Op.ON) }
    var level by rememberSaveable { mutableIntStateOf(50) }

    val picks = remember(kind, version) { picks(context, store, kind) }
    val pick = picks.firstOrNull { it.id == targetId } ?: picks.firstOrNull()
    val ops = pick?.ops.orEmpty()
    val effOp = if (op in ops) op else ops.firstOrNull() ?: Op.ON
    val effChannel = if (pick != null && channel in pick.channels) channel else pick?.channels?.firstOrNull() ?: 0

    SectionTitle(stringResource(R.string.qr_create))
    SectionCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.qr_what), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Kind.entries.forEach { k ->
                    ChoicePill(kindLabel(k), kind == k, onClick = { kind = k; targetId = ""; channel = 0 }, modifier = Modifier.tvFocusRing())
                }
            }
            if (kind != Kind.PRESENCE) {
                if (picks.isEmpty()) Text(stringResource(R.string.qr_none_of_kind), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    picks.forEach { p -> ChoicePill(p.name, p.id == pick?.id, onClick = { targetId = p.id; channel = 0 }, modifier = Modifier.tvFocusRing()) }
                }
            }
            if (pick != null && pick.channels.size > 1) {
                Text(stringResource(R.string.qr_channel), style = MaterialTheme.typography.labelLarge)
                val names = store.channelNames[pick.id].orEmpty()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pick.channels.forEach { ch ->
                        ChoicePill(names[ch] ?: stringResource(R.string.qr_channel_n, ch + 1), ch == effChannel, onClick = { channel = ch }, modifier = Modifier.tvFocusRing())
                    }
                }
            }
            if (pick != null && ops.isNotEmpty()) {
                Text(stringResource(R.string.qr_action), style = MaterialTheme.typography.labelLarge)
                val access = if (kind == Kind.ACCESS) store.accessDevices.firstOrNull { it.id == pick.id } else null
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ops.forEach { o ->
                        val label = QrRunner.opLabel(context, QrCommand.Command(kind, o, pick.id, value = level), access)
                        ChoicePill(label, o == effOp, onClick = { op = o }, modifier = Modifier.tvFocusRing())
                    }
                }
                if (effOp == Op.LEVEL) Slider(value = level.toFloat(), onValueChange = { level = it.toInt() }, valueRange = 0f..100f, steps = 19)
            }
        }
    }

    if (pick != null && ops.isNotEmpty()) {
        val cmd = QrCommand.Command(kind, effOp, pick.id, effChannel, pick.name, if (effOp == Op.LEVEL) level else 0)
        val title = remember(cmd, version) { QrRunner.targetName(context, QrRunner.resolve(store, cmd)) }
        val sub = QrRunner.opLabel(context, cmd, store.accessDevices.firstOrNull { it.id == pick.id })
        val link = remember(cmd) { QrCommand.link(cmd.copy(name = title), store.qrKey) }
        SectionTitle(stringResource(R.string.qr_result))
        SectionCard {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QrCode(link, Modifier.size(240.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.qr_result_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // Masaüstü: yazdırılabilir PNG Resimler\SwitchGuard'a kaydedilir; bağlantı panoya kopyalanır.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RuleActionPill(stringResource(R.string.action_save), Icons.Rounded.Download, MaterialTheme.colorScheme.primary) {
                        saveQr(link, title, sub)?.let { Toast.makeText(context, it.toString(), Toast.LENGTH_LONG).show() }
                    }
                    RuleActionPill(stringResource(R.string.ai_copy), Icons.Rounded.ContentCopy, MaterialTheme.colorScheme.secondary) {
                        Clipboard.set(link)
                        Toast.makeText(context, R.string.desktop_copied, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}

@Composable
private fun kindLabel(k: Kind): String = stringResource(
    when (k) {
        Kind.DEVICE -> R.string.qr_kind_device
        Kind.SCENE -> R.string.qr_kind_scene
        Kind.RULE -> R.string.qr_kind_rule
        Kind.CYCLE -> R.string.qr_kind_cycle
        Kind.ACCESS -> R.string.qr_kind_access
        Kind.PRESENCE -> R.string.qr_kind_presence
    },
)

private fun picks(context: Context, store: Store, kind: Kind): List<QrPick> = when (kind) {
    Kind.DEVICE -> store.snapshotsWithGroups
        .filter { DeviceGroup.isGroup(it.id) || it.switches.isNotEmpty() || it.dimmable }
        .sortedBy { it.name.lowercase() }
        .map { d -> QrPick(d.id, d.name, d.switches.keys.sorted().ifEmpty { listOf(0) }, QrCommand.ops(Kind.DEVICE, dimmable = d.dimmable)) }
    Kind.SCENE -> store.scenes.map { QrPick(it.id, it.name, listOf(0), QrCommand.ops(Kind.SCENE)) }
    Kind.RULE -> store.automations.map { QrPick(it.id, it.name, listOf(0), QrCommand.ops(Kind.RULE)) }
    Kind.CYCLE -> store.cycles.filterNot { it.id.startsWith("once:") }.map { QrPick(it.id, it.name, listOf(0), QrCommand.ops(Kind.CYCLE)) }
    Kind.ACCESS -> store.accessDevices.map { a ->
        val ops = when (a.kind) {
            AccessKind.SHUTTER -> QrCommand.ops(Kind.ACCESS, shutter = true)
            AccessKind.GARAGE_DOOR -> if (a.close != null) listOf(Op.ON, Op.OFF) else listOf(Op.TOGGLE)
            else -> QrCommand.ops(Kind.ACCESS)
        }
        QrPick(a.id, a.name, listOf(0), ops)
    }
    Kind.PRESENCE -> listOf(QrPick("", QrRunner.targetName(context, QrRunner.Target(QrCommand.Command(Kind.PRESENCE, Op.TOGGLE))), listOf(0), QrCommand.ops(Kind.PRESENCE)))
}

/** Yazdırılabilir PNG: QR + altında ad ve işlem; Resimler\SwitchGuard klasörüne kaydedilir, klasör açılır. */
private fun saveQr(link: String, title: String, sub: String): java.nio.file.Path? = runCatching {
    val matrix = QRCodeWriter().encode(link, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 2, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M))
    val cell = 1000 / matrix.width
    val side = matrix.width * cell
    val img = java.awt.image.BufferedImage(side, side + 220, java.awt.image.BufferedImage.TYPE_INT_RGB)
    val g = img.createGraphics()
    g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
    g.color = java.awt.Color.WHITE; g.fillRect(0, 0, img.width, img.height)
    g.color = java.awt.Color.BLACK
    for (y in 0 until matrix.height) for (x in 0 until matrix.width) if (matrix.get(x, y)) g.fillRect(x * cell, y * cell, cell, cell)
    fun center(text: String, font: java.awt.Font, color: java.awt.Color, y: Int) {
        g.font = font; g.color = color
        g.drawString(text, (side - g.fontMetrics.stringWidth(text)) / 2, y)
    }
    center(title.take(40), java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 64), java.awt.Color.BLACK, side + 80)
    center("$sub · SwitchGuard".take(60), java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 46), java.awt.Color(0x44, 0x44, 0x44), side + 160)
    g.dispose()
    val dir = java.nio.file.Path.of(System.getProperty("user.home"), "Pictures", "SwitchGuard")
    java.nio.file.Files.createDirectories(dir)
    val safe = title.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(40)
    val file = dir.resolve("QR - $safe.png")
    javax.imageio.ImageIO.write(img, "png", file.toFile())
    runCatching { java.awt.Desktop.getDesktop().open(dir.toFile()) }
    file
}.getOrNull()
