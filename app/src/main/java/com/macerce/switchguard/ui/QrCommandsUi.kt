package com.macerce.switchguard.ui

import androidx.compose.material.icons.rounded.Share
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCodeScanner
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import java.io.File

/** Seçilebilecek bir hedef: kimlik, görünen ad, kanal sayısı ve türe özgü işlem listesi. */
private data class QrPick(val id: String, val name: String, val channels: List<Int>, val ops: List<Op>)

/**
 * Ayarlar > QR komutları: bir işi (cihaz aç/kapat/parlaklık, sahne, otomasyon, döngü, kapı/garaj/panjur,
 * evde/dışarıda) QR koda çevir; paylaş/yazdır. Üstte uygulama içi tarayıcı.
 */
@Composable
internal fun QrCommandsPage() {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val tv = LocalIsTv.current

    Text(
        stringResource(R.string.qr_page_intro),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
    if (!tv) PillButton(
        stringResource(R.string.qr_scan),
        onClick = { QrCommandActivity.scan(context) },
        style = PillStyle.TONAL,
        icon = Icons.Rounded.QrCodeScanner,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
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
                if (!tv) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RuleActionPill(stringResource(R.string.action_share), Icons.Rounded.Share, MaterialTheme.colorScheme.primary) { shareQr(context, link, title, sub) }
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

/** Yazdırılabilir PNG: QR + altında ad ve işlem; Android paylaş menüsüyle (yazdır, kaydet, mesaj) gönderilir. */
private fun shareQr(context: Context, link: String, title: String, sub: String) {
    runCatching {
        val matrix = QRCodeWriter().encode(link, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 2, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M))
        val cell = 1000 / matrix.width
        val side = matrix.width * cell
        val bmp = Bitmap.createBitmap(side, side + 220, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        canvas.drawColor(android.graphics.Color.WHITE)
        val black = Paint().apply { color = android.graphics.Color.BLACK }
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            if (matrix.get(x, y)) canvas.drawRect((x * cell).toFloat(), (y * cell).toFloat(), ((x + 1) * cell).toFloat(), ((y + 1) * cell).toFloat(), black)
        }
        val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 64f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
        val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 46f; color = 0xFF444444.toInt(); textAlign = Paint.Align.CENTER }
        canvas.drawText(title.take(40), side / 2f, side + 80f, big)
        canvas.drawText("$sub · SwitchGuard".take(60), side / 2f, side + 160f, small)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "switchguard-qr.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, "$title — $sub\n$link").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, title))
    }
}
