package com.macerce.switchguard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.R
import com.macerce.switchguard.api.BambuCloud
import com.macerce.switchguard.api.BambuLan
import com.macerce.switchguard.core.BambuProtocol
import com.macerce.switchguard.core.ShellyAuth
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.ui.theme.StatusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Bambu Lab hesabıyla bağlanma (uzaktan izleme): e-posta + şifre, Bambu isterse e-postaya gelen kod. Başarılı olunca
 * anahtar gizli depoya yazılır ve hesaptaki yazıcılar [onPrinters] ile döner (erişim kodlarıyla: evdeyken yerel ağdan
 * da bağlanılır). Hesap varsa "Çıkış yap" da buradadır. Şifre saklanmaz.
 */
@Composable
fun BambuCloudDialog(onDismiss: () -> Unit, onPrinters: (List<BambuProtocol.CloudPrinter>) -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val store = remember { Store.get(context) }
    val scope = rememberCoroutineScope()
    val saved = remember { store.shellyAuth[BambuLan.CLOUD]?.user?.split('|') }
    var region by remember { mutableStateOf(saved?.getOrNull(0) ?: "global") }
    var email by remember { mutableStateOf(saved?.getOrNull(2).orEmpty()) }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun finish(token: String) {
        scope.launch {
            val r = region
            val (uid, list) = withContext(Dispatchers.IO) { BambuCloud.uid(r, token) to BambuCloud.printers(r, token) }
            busy = false
            if (uid == null || list == null) { error = resources.getString(R.string.bambu_cloud_failed, "uid"); return@launch }
            store.shellyAuth = store.shellyAuth + (BambuLan.CLOUD to ShellyAuth.Credentials("$r|$uid|${email.trim()}", token))
            BambuLan.setCredentials(store.shellyAuth)
            BambuLan.accountChanged()
            onPrinters(list)
        }
    }

    fun submit() {
        busy = true
        error = null
        val e = email.trim()
        val c = code
        scope.launch {
            val r = withContext(Dispatchers.IO) { BambuCloud.login(region, e, password, c?.trim()?.takeIf { it.isNotEmpty() }) }
            when (r) {
                is BambuProtocol.Login.Ok -> finish(r.token)
                BambuProtocol.Login.NeedCode -> {
                    withContext(Dispatchers.IO) { BambuCloud.sendCode(region, e) }
                    busy = false
                    code = ""
                    error = resources.getString(R.string.bambu_cloud_code_sent, e)
                }
                BambuProtocol.Login.NeedTfa -> { busy = false; error = resources.getString(R.string.bambu_cloud_tfa) }
                is BambuProtocol.Login.Failed -> { busy = false; error = resources.getString(R.string.bambu_cloud_failed, r.message ?: "—") }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Cloud, null) },
        title = { Text(stringResource(R.string.bambu_cloud_title)) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.bambu_cloud_body), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = region == "global", onClick = { region = "global" }, label = { Text(stringResource(R.string.bambu_region_global)) })
                    FilterChip(selected = region == "cn", onClick = { region = "cn" }, label = { Text(stringResource(R.string.bambu_region_cn)) })
                }
                OutlinedTextField(
                    value = email, onValueChange = { email = it.take(128); error = null }, singleLine = true,
                    label = { Text(stringResource(R.string.bambu_cloud_email)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
                )
                if (code == null) OutlinedTextField(
                    value = password, onValueChange = { password = it.take(128); error = null }, singleLine = true,
                    label = { Text(stringResource(R.string.lan_shelly_pw)) }, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
                ) else OutlinedTextField(
                    value = code.orEmpty(), onValueChange = { s -> code = s.filter { it.isDigit() }.take(8); error = null }, singleLine = true,
                    label = { Text(stringResource(R.string.bambu_cloud_code)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = StatusColors.warning) }
                Text(stringResource(R.string.bambu_cloud_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val savedToken = remember { store.shellyAuth[BambuLan.CLOUD]?.password }
                if (savedToken != null) TextButton(enabled = !busy, modifier = Modifier.tvFocusRing(), onClick = { busy = true; error = null; finish(savedToken) }) {
                    Text(stringResource(R.string.bambu_cloud_refresh))
                }
                if (saved != null) TextButton(modifier = Modifier.tvFocusRing(), onClick = {
                    store.shellyAuth = store.shellyAuth - BambuLan.CLOUD
                    BambuLan.setCredentials(store.shellyAuth)
                    BambuLan.accountChanged()
                    onDismiss()
                }) { Text(stringResource(R.string.bambu_cloud_signout), color = StatusColors.offline) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
        confirmButton = {
            TextButton(
                enabled = !busy && '@' in email && (if (code == null) password.isNotEmpty() else (code?.length ?: 0) >= 4),
                onClick = ::submit, modifier = Modifier.tvFocusRing(),
            ) { Text(stringResource(R.string.bambu_cloud_signin)) }
        },
    )
}
