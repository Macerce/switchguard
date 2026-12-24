package com.macerce.switchguard.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.macerce.switchguard.R
import com.macerce.switchguard.core.AppLanguage
import com.macerce.switchguard.core.QrCommand
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.service.QrRunner
import com.macerce.switchguard.ui.theme.SwitchGuardTheme
import kotlinx.coroutines.launch

/**
 * QR komutunun girişi: telefonun kamerasıyla okutulan bağlantı (App Link / switchguard://) ya da uygulama içi tarayıcı
 * ([EXTRA_SCAN]). Bu telefonda imzalanmış ve kritik olmayan komut ekran açmadan çalışır; diğerleri önce sorulur.
 */
class QrCommandActivity : ComponentActivity() {
    private var pending by mutableStateOf<Pending?>(null)

    private data class Pending(val target: QrRunner.Target, val trusted: Boolean)

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLanguage.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SwitchGuardTheme {
                pending?.let { p -> ConfirmDialog(p) }
            }
        }
        if (savedInstanceState != null) return finish()
        if (intent?.getBooleanExtra(EXTRA_SCAN, false) == true) scan() else handle(intent?.dataString)
    }

    private fun scan() {
        // Tarayıcı Play hizmetlerinden gelir; yoksa ya da başlatılamazsa çökmeden kamera uygulamasına yönlendir.
        runCatching {
            val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
            GmsBarcodeScanning.getClient(this, options).startScan()
                .addOnSuccessListener { handle(it.rawValue) }
                .addOnCanceledListener { finish() }
                .addOnFailureListener { toast(getString(R.string.qr_scan_unavailable)); finish() }
        }.onFailure {
            android.util.Log.w("QrCommand", "scanner", it)
            toast(getString(R.string.qr_scan_unavailable))
            finish()
        }
    }

    private fun handle(text: String?) {
        val store = Store.get(this)
        if (!store.hasAnyAccount) { toast(getString(R.string.qr_no_account)); return finish() }
        val parsed = text?.let { QrCommand.parse(it, store.qrKey) }
        if (parsed == null) { toast(getString(R.string.qr_not_ours)); return finish() }
        val target = QrRunner.resolve(store, parsed.command)
        if (!target.found) { toast(getString(R.string.qr_not_found, parsed.command.name.ifEmpty { "?" })); return finish() }
        if (parsed.trusted && !QrRunner.critical(this, store, target)) execute(target) else pending = Pending(target, parsed.trusted)
    }

    private fun execute(target: QrRunner.Target) {
        pending = null
        lifecycleScope.launch {
            val app = applicationContext
            val message = QrRunner.run(app, target)
            Toast.makeText(app, message, Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun toast(text: String) = Toast.makeText(applicationContext, text, Toast.LENGTH_LONG).show()

    @androidx.compose.runtime.Composable
    private fun ConfirmDialog(p: Pending) {
        val name = QrRunner.targetName(this, p.target)
        val op = QrRunner.opLabel(this, p.target.command, p.target.access)
        AlertDialog(
            onDismissRequest = { finish() },
            title = { Text(stringResource(R.string.qr_confirm_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    Text(op, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    if (!p.trusted) Text(
                        stringResource(R.string.qr_foreign), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { execute(p.target) }, modifier = androidx.compose.ui.Modifier.tvFocusRing()) { Text(stringResource(R.string.qr_run)) } },
            dismissButton = { TextButton(onClick = { finish() }, modifier = androidx.compose.ui.Modifier.tvFocusRing()) { Text(stringResource(android.R.string.cancel)) } },
        )
    }

    companion object {
        const val EXTRA_SCAN = "scan"

        fun scanIntent(context: Context): Intent =
            Intent(context, QrCommandActivity::class.java).putExtra(EXTRA_SCAN, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        fun scan(context: Context) = context.startActivity(scanIntent(context))
    }
}
