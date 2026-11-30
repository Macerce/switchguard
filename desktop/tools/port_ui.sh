#!/bin/sh
# Telefondaki arayüz dosyasını masaüstüne taşır: Android içe aktarmalarını PhoneShim karşılıklarına çevirir
# (bkz. src/main/kotlin/com/macerce/switchguard/ui/PhoneShim.kt ve SYNC.md). Kalan Android'e özgü satırlar elle uyarlanır.
# Kullanım: tools/port_ui.sh <telefon ui dosyası> <hedef>
sed -e 's/\r$//' \
  -e '/^import androidx.compose.ui.res.stringResource$/d' \
  -e '/^import androidx.compose.ui.res.pluralStringResource$/d' \
  -e '/^import androidx.compose.ui.res.stringArrayResource$/d' \
  -e '/^import androidx.compose.ui.platform.LocalContext$/d' \
  -e '/^import androidx.compose.ui.platform.LocalResources$/d' \
  -e '/^import androidx.lifecycle.compose.collectAsStateWithLifecycle$/d' \
  -e '/^import androidx.activity.compose.BackHandler$/d' \
  -e '/^import android.widget.Toast$/d' \
  -e '/^import android.content.Context$/d' \
  -e '/^import com.macerce.switchguard.service.MonitorService$/d' \
  -e '/^import com.macerce.switchguard.ui.Actions$/d' \
  -e 's/com\.macerce\.switchguard\.ui\.theme\./com.macerce.switchguard.desktop.ui./g' \
  "$1" > "$2"
