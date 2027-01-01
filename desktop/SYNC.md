# SYNC.md

Telefon uygulamasıyla masaüstü uygulamasının senkronizasyon dosyası: kopyalanan `core/`, `api/` ve `data/` dosyaları ile masaüstüne yeniden yazılan / taşınan dosyalar (`Store`, `MonitorService`, `Notifier` + `AlarmActivity`).

Kaynak: agp-9 `f848825` (telefon 2.25.0; 2026-11-06). Önceki: `cd1ec66` (2.23.2), `6770907` (2.15.1).

## Kopyalanan Dosyalar (core/)

| dosya | kaynak yolu | uyarlama |
|-------|-------------|----------|
| Automation.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| ChangeDetector.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| Demo.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| DeviceLayout.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| DeviceParser.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| DeviceSnapshot.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| DeviceTimers.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| EnergyParser.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| EventText.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| ExpectedChanges.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| Metrics.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| OfflineGrace.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| Rules.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| Signer.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| Tuya.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| WsMessages.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| DeviceGroup.kt | app/src/main/java/com/macerce/switchguard/core/ | yok (agp-9 ad3b6ca, gruplar) |
| DeviceCategory.kt | app/src/main/java/com/macerce/switchguard/core/ | yok (uyarı kategorileri; önce masaüstünde yazıldı, 0.8.0) |
| UpdateCheck.kt | app/src/main/java/com/macerce/switchguard/core/ | yok (sürüm denetimi; etiketler v* / desktop-v*) |
| ChatCommand.kt, ChatTemplate.kt | app/src/main/java/com/macerce/switchguard/core/ | yok (sohbet komutları ve şablonları; agp-9 88caaf7, 0.9.0) |
| AlarmReminders.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| BlindWatch.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| Csv.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| DeviceKind.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| DurationText.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| Escalation.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| MonitorGap.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |
| ParseCache.kt | app/src/main/java/com/macerce/switchguard/core/ | yok (masaüstü Store henüz kullanmıyor) |
| TokenRefresh.kt | app/src/main/java/com/macerce/switchguard/core/ | yok |

## Kopyalanan Dosyalar (api/)

| dosya | kaynak yolu | uyarlama |
|-------|-------------|----------|
| EwelinkClient.kt | app/src/main/java/com/macerce/switchguard/api/ | `buildLoginUrl`: `android.net.Uri` → OkHttp `HttpUrl` (`OAUTH_PAGE.toHttpUrl().newBuilder().addQueryParameter(...)`; aynı 8 parametre, aynı sıra); `import android.net.Uri` yerine `import okhttp3.HttpUrl.Companion.toHttpUrl` |
| EwelinkSocket.kt | app/src/main/java/com/macerce/switchguard/api/ | yok |
| TuyaClient.kt | app/src/main/java/com/macerce/switchguard/api/ | yok |
| TelegramClient.kt | app/src/main/java/com/macerce/switchguard/api/ | yok |
| TuyaSocket.kt | app/src/main/java/com/macerce/switchguard/api/ | `android.util.Log` → `com.macerce.switchguard.desktop.Log` (yalnızca import; `Log.w(TAG, msg, e)` çağrısı aynı) |

## Kopyalanan Dosyalar (data/)

| dosya | kaynak yolu | uyarlama |
|-------|-------------|----------|
| EventLog.kt | app/src/main/java/com/macerce/switchguard/data/ | uyarlandı: `SQLiteOpenHelper(Context)` → `EventLog(file: Path)` + tek JDBC bağlantısı (`org.xerial:sqlite-jdbc`), tüm yöntemler `@Synchronized`, `PRAGMA journal_mode=WAL`; sorgular hazır ifade + bağlı parametre; aynı `events` tablosu ve `idx_events_ts` (şema sürümü 2, `PRAGMA user_version`; `CREATE ... IF NOT EXISTS`); `onUpgrade`/eski kayıt taşıması yok; `EventLog.strings(context)` yok (yerine `Strings.eventStrings()`); `get(context)` tekili yok (çağıran tek örnek kurar); `EventKind.SYSTEM` eklendi; `close()` eklendi (`AutoCloseable`). Genel API, `MAX_ROWS` ve SQL aynı |
| MetricsLog.kt | app/src/main/java/com/macerce/switchguard/data/ | uyarlandı: `SQLiteOpenHelper(Context)` → `MetricsLog(file: Path)` + tek JDBC bağlantısı, tüm yöntemler `@Synchronized` (telefonda yalnızca `record`), `PRAGMA journal_mode=WAL`; sorgular hazır ifade + bağlı parametre (`prune` kesim zamanı metin yerine `Long` bağlanır); aynı `power`/`state` tabloları ve indeksleri (şema sürümü 1, `PRAGMA user_version`); `onUpgrade` yok; `get(context)` tekili yok; `close()` eklendi. Genel API, `POWER_EVERY_MS`, `KEEP_DAYS`, `record` mantığı aynı |
| LiveState.kt | app/src/main/java/com/macerce/switchguard/data/ | yok |

## Test Dosyaları (core/)

| dosya | kaynak yolu | uyarlama |
|-------|-------------|----------|
| AutomationTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| ChangeDetectorTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| DemoTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| DeviceLayoutTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| DeviceParserTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| DeviceTimersTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| EnergyTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| EntitlementTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| EventTextTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| ExpectedChangesTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| OfflineGraceTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| RulesTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| SignerTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| TuyaTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| WsMessagesTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |
| AlarmRemindersTest.kt, BlindWatchTest.kt, CsvTest.kt, DeviceKindTest.kt, DurationTextTest.kt, EscalationTest.kt, MonitorGapTest.kt, ParseCacheTest.kt, TokenRefreshTest.kt | app/src/test/java/com/macerce/switchguard/core/ | yok |

## Kopyalanan Dosyalar (metinler)

| dosya | kaynak yolu | uyarlama |
|-------|-------------|----------|
| desktop/src/main/resources/strings/values/strings.xml | app/src/main/res/values/strings.xml | yok (bayt bayt aynı) |
| desktop/src/main/resources/strings/values-tr/strings.xml | app/src/main/res/values-tr/strings.xml | yok (bayt bayt aynı) |

`<plurals>` desteklenir (`Strings.plural`, "one"/"other"). `values/desktop*.xml` ve `values-tr/desktop*.xml` (`desktop.xml`, `desktop-devices.xml`, `desktop-settings.xml`, `desktop-alerts.xml`; liste `Strings.FILES`) yalnızca masaüstüne özgüdür (telefonda karşılığı yok, senkronize edilmez); anahtarları telefon `strings.xml` anahtarlarıyla çakışmamalıdır (`StringsTest.desktopKeysNeverShadowPhoneKeys`). `Strings.eventStrings()` telefondaki `EventLog.strings(context)` ile, `Strings.demoNames()` `Actions.enableDemo` ile aynı anahtarları kullanır; telefonda bunlar değişirse masaüstü karşılıkları da güncellenir.

## Yeniden Yazılan / Taşınan Dosyalar

Bunlar kopya değildir: telefondaki dosyanın davranışı masaüstüne elle taşındı (kaynak `c545395`). Telefonda bu
dosyalarda yapılan bir mantık değişikliği, aşağıdaki farklar dışında masaüstü karşılığına da işlenir.
`EventLog.kt` ve `MetricsLog.kt` yukarıdaki "data/" tablosundadır.

| telefon | masaüstü | farklar |
|---------|----------|---------|
| `app/.../data/Store.kt` | `desktop/.../data/Store.kt` | Yeniden yazıldı; aynı özellik adları, türleri, varsayılanlar ve JSON anahtarları (`StoreTest.jsonKeysMatchThePhoneStore`). Farklar: `SharedPreferences` (`prefs`) yerine tek `settings.json` (atomik yazma: geçici dosya + `fsync` + atomik taşıma; tek kilit; değişiklik bildirimi `version: StateFlow`); `Store.get(context)` tekili yok, kurucu `Store(file, secrets)`; gizli alanlar (`SECRET_KEYS`: appSecret, at, rt, apikey, tuyaSecret, tuyaToken, tgToken) diske DPAPI ile kodlanmış yazılır (`DpapiCodec`; telefonda Keystore — `SecretValues`/`SecretBox` kopyalanmadı); `isLoggedIn`/`hasTuya` telefondaki gibi şifre çözmeden bakar, çözülemeyen değer `secretsUnreadable` ile bildirilir; 2.12 alanları `blindAlertMin`, `reminderMin`, `telegramToken/Recipients/Bot`, `escalateMin`, `escalationReady`, `disableEscalation` aynı; telefona özgü `vibrate`, `alarmBoost`, `autostartConfirmed`, `twinAcknowledged` yok; `"pro"` anahtarı yok, `isPro` her zaman `true` (`val`); `alwaysAwake` varsayılanı `true` (telefonda `false`); yeni alanlar `autostart` (`true`), `tuyaLive` (`false`), `language` (`""`), `theme` (`"system"`), `cardSize` (`"large"`: Cihazlar ekranı kart boyutu), `notifySound` (`null`: bildirim sesi; ses kimliklerine `user:<dosya>` eklendi, `%APPDATA%\SwitchGuard\sounds` altındaki yüklenmiş WAV); okuma hatası politikası: yalnızca ayrıştırılamayan dosya `settings.json.corrupt-<ms>` adıyla kenara alınıp boş başlanır, okuma hatası (kilitli dosya vb.) 3 kez denenir sonra `IOException` atılır ve uygulama açılmaz (asıl dosyanın üzerine asla yazılmaz); UTF-8 BOM kabul edilir; uyarılar `desktop.Log`'a; yedek için `exportSettings`/`replaceSettings` (masaüstüne özgü, izin listesi `desktop/backup/BackupContent.KEYS`); çözülemeyen gizli alan bir kez yeniden denenir |
| `app/.../data/RuntimeState.kt` | `desktop/.../data/RuntimeState.kt` | `SharedPreferences` yerine `runtime.json` (atomik yazma, değer değişmedikçe yazılmaz; okunamazsa boş başlar); `savedAlarmVolume` ve `stoppedWarnedAt` yok; masaüstüne özgü `summarySentFor`, `summaryKey` (günlük özetin zamanlaması) |
| `app/.../service/DailySummary.kt` | `desktop/.../desktop/engine/DailySummary.kt` | `build` aynı metin ve kurallar (`Strings` ile); `SummaryScheduler`/`SummaryReceiver` (AlarmManager) yerine motor her tick'te `dueAt`'e bakar (`MonitorEngine.checkSummary`): o günün zamanı geçtiyse bir kez, uykudan sonra en çok `LATE_MS` (2 sa) geç; ayar değişince o anki zaman atlanır (telefondaki "geçtiyse yarın") |
| `app/.../service/MonitorService.kt` | `desktop/.../desktop/engine/MonitorEngine.kt` (+ `MonitorHost`, `Scheduler`, `Sources`) | 2.12.1 eşitlemesi: `restoreRuntime`/`reportGap`/`checkSecrets`/`checkBlind`/`heartbeat`/`persistRuntime`/`checkReminders`/`checkEscalation`/`logDismissal` aynı; Telegram gönderimi `Sources.telegram` + `telegramRunner` (telefonda tek `telegram` iş parçacığı; testlerde aynı iş parçacığı); mesajın altındaki gönderen = bilgisayar adı (`COMPUTERNAME`); `dismissAlarm(lines)`: yalnız görülen satırlar kapanır, arada yeni satır geldiyse alarm sürer ve tepki süresi ondan sayılır; kesinti kaydı uygulama kapatılıp açılınca da (bilgisayar kapalıydı, Çıkış) yazılır; kör kalma uyarısı `MonitorHost.monitorBlind` → Cihazlar ekranındaki kart + Windows bildirimi; metinler `desktop_secrets_unreadable`, `desktop_blind_hint` (telefondakiler "telefon"/"İzinler (pil)" diyor). Yöntem adları ve sırası aynı (yan yana karşılaştırılabilir). Android'e bağlı kısımlar yok (ön plan servisi, AlarmManager tick'i, ağ geri çağrısı, günlük özet, `onBind`, `onConfigurationChanged`); `Notifier`/`AlarmActivity`/WakeLock yerine `MonitorHost`. Farklar: saat — sessiz saat dakikası, alarm satırı saati ve `LiveState.expected` zamanları `clock.wall()`'dan, sistem saat diliminde (`Calendar.getInstance()`/`Date()` yerine; testler saati sabitleyebilsin, üretimde davranış aynı); uyku algılama — iki tick arasında duvar saati 60 sn'den fazla ilerlerse bağlantılar baştan kurulur ve iki bulut senkronlanır, 2 dk ve üstü uyku geçmişe `SYSTEM` olarak yazılır; sıra — `tick`'te süresi dolan çevrimdışı bekletmeleri ve süreli otomasyonlar uyku senkronundan ÖNCE, uyku öncesi son durumla değerlendirilir (telefondaki sıra: uykuda süresi dolan bekletme "kısa kopma" sayılmasın, alarm çalsın); Tuya anlık bağlantısı yalnızca `store.tuyaLive` açıkken kurulur (kapalıysa yalnızca 5 dk'da bir sorgu); `loopGeneration` — motor `stop()` sonrası yaşamaya devam ettiğinden her başlatma yeni döngü kuşağı açar, eski döngü kendiliğinden biter; döngü ve başlatma bloğu `try/finally` ile korunur (telefonda süreç çöker, servis yeniden başlar); `control()` — `ui/Actions.setSwitch` + `onControlled` motor iş parçacığında (demo cihazına komut gitmez, izleme kapalıysa durum doğrudan güncellenir); `shutdown()` — telefondaki `onDestroy` (`monitoringEnabled` ve kapatılmamış alarm korunur); `stopMonitoring` ayrıca `host.statusChanged(STOPPED)` ve uyanık tutmayı bırakır; olay geçmişine yazma hatası ölümcül değildir: alarm/bildirim önce verilir, geçmiş sonra `record()` ile yazılır, hata yalnızca günlüğe gider (telefonda `SQLiteDatabase.insert` hatayı yutar); `metrics.record`/`prune` hataları günlüğe yazılıp geçilir |
| `app/.../service/Notifier.kt` + `app/.../ui/AlarmActivity.kt` | `desktop/.../desktop/platform/DesktopHost.kt` + `desktop/.../desktop/ui/AlarmWindow.kt` (+ `platform/Sounds.kt`, `platform/DisplayWake.kt`, `platform/NotificationQueue.kt`) | Alarm bildirimi yerine her zaman tam ekran alarm penceresi (telefonda yalnızca TV'de tam ekran): çerçevesiz, her zaman üstte, birincil ekranı kaplar, pencere kapatma isteği yok sayılır, yalnızca "Kapat" düğmesiyle kapanır, klavye odağı düğmeye verilmez; tüm satırlar kaydırılabilir listede (telefonda son 4 + "+N"); "Uygulamayı aç" düğmesi ve kaydırarak kapatma yok. Pencere her tick öne getirilir / kapandıysa yeniden kurulur (`ensureAlarmVisible`; telefonda `AlarmActivity.ensureShown`, yalnızca TV). Ses `MediaPlayer`/`RingtoneManager` yerine `javax.sound` (`SoundPlayer`): yerleşik WAV sesleri, bozuk/eksik ses varsayılana, o da olmazsa sistem bip'ine düşer; alarm sesi kendini toparlar — başlatılamazsa ya da çalarken durursa (çalma konumu ilerlemiyor: ses cihazı kayboldu) alarm sürdükçe her tick yeniden başlatılır (telefonda `startSound` yalnızca yeni alarm satırında, oynatıcı yoksa yeniden dener). Titreşim yok. Ekran: telefondaki `setTurnScreenOn`/`FLAG_KEEP_SCREEN_ON` yerine her yeni alarm satırında ekran uyandırılır (`ES_DISPLAY_REQUIRED` + sıfır mesafeli fare hareketi) ve alarm sürdükçe her tick ekranın kapanma sayacı sıfırlanır. Bildirimler Windows tepsi bildirimi olarak sıraya alınıp aralıklı gösterilir; bildirim sesi en çok 6 sn |

## Kopyalanmayan Dosyalar

| dosya | sebep |
|-------|-------|
| AppLanguage.kt | Yerine `desktop/i18n/Strings` yazıldı (1. aşamanın 5. görevi) |
| Transfer.kt | Kurulum aktarımı özelliği (telefondan masaüstüne); 4. aşamada uyarlanacak (`desktop/docs/spec.md` §3.1): `Build.MODEL` → bilgisayar adı, `android.util.Base64` → `java.util.Base64` |
| TransferNet.kt | Kurulum aktarımı özelliği; 4. aşamada uyarlanacak (`desktop/docs/spec.md` §3.1): Android NSD → JmDNS |

## Senkronizasyon Kuralı

Telefon uygulamasında `core/`, `api/`, `data/` veya `service/` klasörlerinde ya da alarm ekranının davranışında (`ui/AlarmActivity.kt`) yapılan herhangi bir değişiklik, aynı değişikliğin masaüstü versiyonuna taşınması gerekir (karşılıkları yukarıdaki tablolarda; "Yeniden Yazılan / Taşınan Dosyalar"daki farklar korunur). Masaüstünde yapılan her uyarlama bu dosyadaki "uyarlama" ya da "farklar" sütununa yazılır (uyarlama yoksa "yok"); her senkronizasyonda yukarıdaki "Kaynak" commit satırı da güncellenir.

## 0.6.0 eşitlemesi (telefon 2.14–2.15)

Olduğu gibi kopyalanan: core/ EnergyReport, EnergyWatch, EwelinkRegion, Outage, ReportDoc, ReportText, Scene, Signal, Standby, Sun, Tariff, TelegramBot, WeeklyStats, AlertsView (+ güncellenen Automation, DeviceParser, DeviceSnapshot, EnergyParser, Escalation, EventText, WsMessages); api/ TelegramClient, WeatherClient; strings.xml (EN/TR); core testleri.
Masaüstüne uyarlanan: MonitorService 2.15 eklemeleri → MonitorEngine (kesinti, Telegram komutları/Gördüm, bekçi, tatil, hava, tüketim; şarj yerine AC gücü `PowerSource`, haftalık rapor zamanlaması tick'te); WeeklyReport + DailySummary.doc → engine/Reports.kt; ReportPdf + EnergyExport → desktop/report (android.graphics yerine Gfx.kt: Graphics2D + PDFBox); ReportView → ui/report (ayrı pencere); konum: GPS yerine şehir arama (Open-Meteo geocoding).

## 0.9.0 eşitlemesi (telefon 2.18–2.19, agp-9 `88caaf7`)

Olduğu gibi kopyalanan: core/ ChatCommand, ChatTemplate, Automation (ZONE_ENTER/EXIT + `onZone`), api/ WeatherClient (`search`), strings.xml (EN/TR), ChatCommandTest.
Masaüstüne uyarlanan: `service/ChatRunner.kt` → `desktop/engine/ChatRunner.kt` (motor iş parçacığında; aç/kapat, sahne, evde/dışarıda motorun `controlNow`/`controlGroupNow`/`sceneNow`/`awayNow` işlevleriyle; dış sıcaklığı motor `telegramRunner`da okuyup verir, motor beklemez); MonitorService 2.18 eklemeleri → MonitorEngine (`onTelegramText`, `onTelegramSwitch`, `templateTick`, `runTemplate`, `chatNow`, şablonlu `RUN_SCENE`, `runAutomations` saatli şablon uyanması; `engine.chat()` + `saveChatTemplates()` arayüz için); Store `chatTemplates` (+ `engineAutomations` şablon kuralları), RuntimeState `templateRuns`, yedeğe `chatTemplates`; `ui/ChatScreen.kt` → `desktop/ui/chat/ChatScreen.kt` (kenar çubuğunda ayrı Sohbet sekmesi, Ctrl+5; şablonlar satıra sığmayınca alta iner, sağ tıkla düzenlenir, Enter gönderir, yanıt seçilebilir); çevrimdışı cihazın eski gücü enerji kartında gösterilmez (telefon DeviceExtras).
Farklar: konum yokken sıcaklık yanıtı `desktop_chat_temp_unknown` (Uyarılar → Akıllı uyarılar → Konum; telefondaki "Ayarlar → Konum ve bölgeler" masaüstünde yok), karşılama `desktop_chat_welcome` (dokun/basılı tut yerine tıkla/sağ tıkla); `weatherTick` şablonların sıcaklık tetikleyicilerine de bakar (`store.engineAutomations()`; telefonda yalnız `store.automations`).
Taşınmayan: bölgeler (Zone.kt, ZoneWatcher, ZoneUi, Konum ve bölgeler sayfası) — bilgisayarda GPS/geofence yok; düzenleyici ve kartlarda ZONE_* yalnızca ad/simge alır, seçilemez. Wear (WearBridge) masaüstünde yok.

## 0.10.0 eşitlemesi (telefon 2.22, agp-9 `329f5b8`)

Masaüstüne uyarlanan: sohbette sesle komut. Telefonda RecognizerIntent + TextToSpeech; masaüstünde `platform/Speech.kt`: mikrofon düğmesi yazı kutusunu odaklayıp Windows sesle yazmayı (Win+H) açar, yazı 2 sn değişmeyince kendiliğinden gönderilir; yanıt WinRT SpeechSynthesizer (OneCore sesleri, ör. Microsoft Tolga) ile PowerShell 5.1 üzerinden okunur — eski SAPI Türkçe sesi görmez. Store `chatSpeak`, üst çubukta hoparlör düğmesi. Windows'ta Türkçe çevrimdışı tanıma paketi yok; sesle yazma için Ayarlar → Gizlilik → Konuşma → Çevrimiçi konuşma tanıma açık olmalı.
Taşınmayan: 2.23 widget'ları (sesli komut, grup, widget'ta watt) — Windows'ta ana ekran widget'ı yok.

## 0.11.0 eşitlemesi (telefon 2.20–2.23.2, agp-9 `cd1ec66`)

Olduğu gibi kopyalanan: core/ AutoRetry (+ test), EventText (yeniden deneme metinleri, + test), DeviceGroup (`watts`), Escalation (`NOW`, `firstDelay`; `Recipient.call/callTo` JSON'da korunur, masaüstünde arama yok) + EscalationTest; strings.xml `automation_retrying/gave_up_on/gave_up_off/retried`, `tg_alarm_header_now`, `tg_when_desc_now`, `tg_test_message_now`, `tg_summary_now`, `stages_now`.
Masaüstüne uyarlanan: MonitorService 2.23.2 → MonitorEngine `sendAutomationSwitch`/`retryTick`/`scheduleRetry` (handler.removeCallbacks yok: `scheduler.postDelayed` + her tick'te `retryTick`, fazladan uyanma zararsız; önce uyarı sonra geçmiş); bağlanan cihazda `scheduler.post` ile hemen deneme. 2.20 "Hemen" kademesi: ilk tick `Escalation.firstDelay`'den, ilk dakikada `tg_alarm_header_now`; Telegram kurulumu ve kademe penceresinde "Hemen" seçeneği. 2.23.1 widget'taki watt → Cihazlar ekranındaki grup kartında üyelerin toplam watt'ı (Windows'ta widget yok).
Taşınmayan: telefon araması (2.20–2.21, PC arayamaz), bölge konum uyarısı (2.21.2), widget'lar (2.23.0).

## 0.12.0 eşitlemesi (telefon 2.24–2.25, agp-9 `5bae2f7` + 2.25.0 bekleme ekranı)

Olduğu gibi kopyalanan: core/ Cycle (+ CycleTest), StandbyBoard (+ StandbyBoardTest), Automation (START_CYCLE/STOP_CYCLE, CYCLE_STARTED/FINISHED, `onCycle`), AlertsView, EventText (`CycleState`); api/ WeatherClient (`today`); strings.xml (EN/TR, LF satır sonlu).
Masaüstüne uyarlanan: MonitorService 2.24 döngüleri → MonitorEngine `cycleTick`/`cycleButton`/`cycleManualCheck`/`applyCycles` (handler.removeCallbacks yok: `scheduler.postDelayed` ile sıradaki adımda uyanma, fazladan uyanma zararsız; olay önce uyarı sonra geçmiş kuralıyla `record`), otomasyonda döngü başlat/durdur eylemi; arayüz için `saveCycle`/`deleteCycle` (süren döngü önce durdurulur)/`cycleNow`. Store `cycles`, `cycleRuns`, `cycleDone`, `standbyDim`; yedeğe `cycles`, `standbyDim`. `Strings.eventStrings().cycle`. `ui/CyclesUi.kt` → `desktop/ui/automations/CyclesUi.kt` (şerit FlowRow, süre birimi seçici kendi kutuları, özel adımlarda Dokunma/Aç/Kapat kutuları, saat seçimi `TimeDialog`, Esc geri); otomasyon düzenleyicisinde döngü tetikleyicisi/eylemi (`AutomationForm.triggerCycle/actionCycle`). 2.25 bekleme ekranı → `desktop/ui/StandbyWindow.kt`: çerçevesiz tam ekran pencere (`AppState.standbyOpen`), Esc kapatır, tıklayınca Uygulamayı aç/Kapat, açıkken `DisplayWake.keepOn` her 50 sn; açılış: Cihazlar başlığındaki ay simgesi, tepsi menüsü "Bekleme ekranı", Ayarlar → Görünüm.
Farklar: `desktop_cycle_at_note` (telefon yerine bilgisayar), `desktop_board_no_location` (konum Uyarılar → Akıllı uyarılar → Konum), `desktop_board_start_desc`. Kilit ekranı/ekran koruyucu (DreamService) karşılığı yok.
0.12.1: Windows ekran koruyucusu (telefondaki DreamService karşılığı). `packaging/saver/SwitchGuardSaver.cs` → `SwitchGuard.scr` (derlemede .NET Framework csc, kaynak olarak gömülü); Ayarlar → Görünüm'de açılınca `%APPDATA%\SwitchGuard`'a çıkarılır ve `HKCU\Control Panel\Desktop` (`SCRNSAVE.EXE`, `ScreenSaveActive`, `ScreenSaveTimeOut`) yazılır (`platform/ScreenSaver.kt`). `.scr /s` uygulamayı `--saver` ile çağırır (çalışan örneğe `SingleInstance.SAVER` isteği), bekleme ekranı ekran koruyucu modunda açılır (her zaman üstte, fare/tuş kapatır), `.scr` `saver.open` işareti durdukça bekler.

0.13.0: telefondaki 20 dil (de es pt-BR fr it nl pl ru uk ar hi id vi th zh-CN zh-TW ja ko + en tr). `strings.xml` çevirileri telefondan (agp-9) kopyalandı, `desktop*.xml` masaüstünde çevrildi; klasörler Android adlarıyla (`values-in`, `values-pt-rBR`, `values-zh-rCN` …, `Strings.dirOf`). Ayarlar → Dil ve görünüm → Dil seçici (`Strings.LANGUAGES`, adlar kendi dilinde), anında uygulanır. Çoğullar CLDR kuralıyla (`Strings.quantityOf`), Arapçada `ProvideStrings` yerleşimi sağdan sola çevirir.

## 0.14.0 eşitlemesi (telefon 2.30.0–2.30.4, agp-9 `2d3adbe`)

Olduğu gibi kopyalanan: core/ Sensors (yeni; SonoffLAN MIT uiid tablosu), SensorAlerts (yeni), DeviceSnapshot (`sensors`), DeviceParser, WsMessages, Automation (SENSOR_ABOVE/BELOW/ACTIVE/CLEAR, `Trigger.sensor`), Demo (sıcaklık + kapı sensörü), DeviceKind (SENSOR), AlertsView (`of(..., sensorOnly)`), SensorsTest; strings.xml yeni anahtarlar (sensor_*, trigger_/evt_sensor_*, demo_sensor/door, board_sensors) 20 dile eklendi (dosyalar kopyalanmadı: telefon 2.26–2.29 metinleri masaüstünde yok).
Masaüstüne uyarlanan: AutomationForm/Editor sensör olayı + sensör seçimi + eşik (şu anki değerle dolar), eylem hedefinde yalnız sensör olan cihaz yok; DeviceTiles durum satırında değerler; DeviceRulesSection sensör uyarıları (kapı/hareket/su/pil Alarm-Bildirim-Yok, sıcaklık/nem en az/en çok) + sensörde yalnız bağlantı olayları; AlertsLogic `deviceAlertLines(..., sensorOnly)`; StandbyWindow Sensörler bloğu + açık kurallar; ChatRunner sıcaklık oda sensörlerini de söyler; Store `addMissingDemoDevices` (MonitorEngine başlarken), demo kapanınca demo cihazlara bağlı kurallar da silinir. Simgeler `icons-sensors.txt`.
Pro kaldırma (telefon 2.29.0) masaüstüne 0.15.1'de taşındı: Entitlement.kt, License.kt, LicenseUi.kt, Store.licenseKey/isPro/freeDeviceId ve pro_/plan_/license_ yazıları silindi; tüm izlenen cihazlar izlenir, AppCard sürümü gösterir.

Taşınmayan: telefon 2.26–2.28 (20 dil metin güncellemeleri, konum onayı, sesli komut genişletmeleri) bu eşitlemenin konusu değil.

## 0.15.0 eşitlemesi (telefon 2.30.5–2.30.6, agp-9 `5e3a17e`)

Olduğu gibi kopyalanan: core/ Sun (`ConditionKind` güç/sensör/dış sıcaklık türleri, `ConditionMatch`, `Condition.value/sensor`, `allHold`), Automation (`conditions` + `conditionMatch`, JSON "conds"/"condMatch", eski "cond" okunur; `allowed(..., outdoorTemp)`), SensorHistory (yeni), RulesExtrasTest, SensorHistoryTest; strings.xml yeni anahtarlar (cond_*, sensor_history, sensor_range_*, sensor_hist_*) 20 dile eklendi.
Masaüstüne uyarlanan: AutomationForm `conds: List<CondDraft>` (normalize/doğrulama formda), AutomationEditor koşul kutuları + Koşul ekle + Hepsi/Biri seçimi (DoneAll simgesi yok: Check/Tune), AutomationsScreen `conditionText`; MonitorEngine hava durumu koşuldaki dış sıcaklık için de çekilir; Store demo kapanınca koşulu demo cihaza bağlı kurallar da silinir. MetricsLog `sensor` tablosu (şema 2) + `sensorStats`; `desktop/ui/devices/SensorHistoryUi.kt` (fareyle üzerine gelinen dilim yazılır).

## Sesli komut + sensör sohbeti eşitlemesi (telefon 2.27–2.28 sohbet, agp-9 `510e1dd`; sürüm numarası verilmedi)

Olduğu gibi kopyalanan: core/ ChatCommand (Batch, Timed, SwitchAll, Confirm, RunCycle, WhatsOn, Briefing, Summary; clauses/duration/tidy, GENERIC, yalnız k→g p→b t→d yumuşaması), ChatTemplate (timeToday/nextAt zone), ChatCommandTest; strings.xml'de chat_help ve chat_tpl_*_text telefondaki hâline getirildi; telefonda olup masaüstünde olmayan 18 sohbet anahtarı (chat_confirm_all_*, chat_timer_*, chat_cycle_*, chat_tpl_brief/whats_on/lights_*/all_off, summary_yesterday, board_brief ...) 20 dilde `desktop-chat.xml`'e kondu.
Masaüstüne uyarlanan: `desktop/engine/ChatRunner.kt` telefondaki ChatRunner + Briefing (bekleyen soru/onay 90 sn, `followUp`, `asking`; süreli komut `once:` döngüsü `cycleButton` ile, `applyCycles` bitince siler; brifingde hava `Sources.weatherToday` motor dışında okunur; günün özeti `Reports.daily` + DailySummary); MonitorEngine `chatReply` (Reply.ask), `countTemplateUse`, `saveChatTemplates` → `ChatRunner.saveTemplates` (chatDefaultsSeen); Store `chatTemplateUses`, `chatDefaultsSeen`; Telegram serbest yazı da bekleyen soruyu tamamlar. Hazır şablonlar 13 (telefonun 12'si + Sensörler), en çok kullanılan başta.
Yalnız masaüstünde: `ChatCommand.Intent.Sensors` (sensörler / nem / kapı / pil / hareket / su kaçağı / aydınlık, cihaz adıyla süzülür; aç/kapat sözü varsa komut sayılır), durum satırında sensör okumaları, brifingde Sensörler satırı, `chat_sensors_none` + `desktop_chat_help_sensors` (Yardım'a eklenir). Sohbet ekranı: üstte canlı şerit (açık sayısı, toplam W, dış sıcaklık, sensörler; uyarı veren sensör önde, tıklayınca ilgili soru), her yanıtta "Sesli oku", okuma sürerken "Okumayı durdur" (Esc), yukarı/aşağı okla önceki mesajlar, sesle sorulan soruya (kanal/onay) yanıt okununca dinleme kendiliğinden açılır (`Speech.say(onDone)`, `Speech.speakingNow`).
Taşınmayan: bekleme ekranındaki mikrofon / durumu sesli oku / günün özeti düğmeleri (telefon StandbyHost) — board_brief metni hazır.

## 0.17.0 eşitlemesi (telefon 2.31.2–2.31.3, agp-9 `af80394`)

Olduğu gibi kopyalanan: core/ StandbyGrid (+ StandbyGridTest); strings.xml yeni anahtarlar (board_edit, board_edit_hint, board_reset, board_add, board_sec_clock/weather/status/power, board_hide, board_show) 20 dile eklendi.
Masaüstüne uyarlanan: `desktop/ui/StandbyWindow.kt` TV görünümü (aurora zemin kendi kopyası 20 fps, PulseDot, cam kartlar) + widget ızgarası (hücre ~44 dp; düzenleme kipinde fareyle doğrudan sürükleme, kapalıyken basılı tut; köşe tutamağı; × / Ekle / Varsayılana dön; menüde Düzenle), cihaz widget'ı `rememberSwitchControl` ile, fare üstünde kenar aydınlanır. Store `standbyGrid`. Simge `icons-standby.txt` (OpenInFull).
Taşınmayan: bekleme ekranı mikrofon/sesli oku/günün özeti düğmeleri (önceki gibi).

## 0.17.1 eşitlemesi (telefon 2.31.4, agp-9 `6b0a649`)

Olduğu gibi kopyalanan: core/ StandbyGrid (serbest konum: Item x,y; pack konumluları yerinde tutar; canPlace/place/freeze) + StandbyGridTest.
Masaüstüne uyarlanan: StandbyWindow WidgetGrid sürükle-bırak artık yer değiştirmez; bırakma çerçevesi yeşil/kırmızı, dolu yere bırakınca geri döner; `StandbyGridUiTest` (taşı/dolu yer/kaldır).

## 0.18.0 eşitlemesi (telefon 2.32–2.37, agp-9 `ab22fcd`)

Olduğu gibi kopyalanan: core/ Automation (TriggerKind.TIME + `Trigger.days`, `extraActions` JSON "more", `AutoAction.waitMinutes`, `ActionSteps`, saat vuruşu `clockFiredDay`), ClockTrigger (yeni), OutboundHooks (yeni: Heartbeat, AlertHooks), TelegramAuth (yeni), ServerClock (yeni), TuyaListenerCheck (yeni), Tuya (`TuyaParser.sensors`), Escalation (`Recipient.control/controllers`), TelegramBot (`Update.fromId`), StandbyBoard (zone); api/ EwelinkSocket, TuyaClient, HookClient (yeni), EwelinkClient (`callTimeout(30 s)`; `buildLoginUrl` HttpUrl uyarlaması korunur), TuyaSocket (bağlantı kuşağı; Log importu uyarlaması korunur); testler AutomationTest, ClockTriggerTest, OutboundHooksTest, TelegramAuthTest, ServerClockTest, TuyaListenerCheckTest, TuyaSensorsTest, TuyaTest. strings.xml yeni anahtarlar (ai_*, crash_prompt_*, tuya_live/standby_*, tg_group_control_*, tg_control_not_allowed, trigger_time, evt_time, rule_*, hb_*, hook(s)_*, action_try, days_every, …) 20 dile eklendi; smart_tg_control_desc, presence_home_desc güncellendi. ai_* istemleri telefondaki gibi yalnız EN/TR (`tools:ignore="MissingTranslation"`, StringsTest bunları atlar).
Masaüstüne uyarlanan:
- MonitorEngine: `startSteps`/`stepTick` (ek eylemler, `RuntimeState.actionSteps` kalıcı), `heartbeatUrlTick` (adres Store `hbUrl`/`hbMin`, istekler ayrı `hooks` iş parçacığında), `sendHooks` (gerçek alarm başlayınca ALARM, kapatılınca DISMISSED; test alarmı göndermez), Telegram `telegramControl(u)`/`controlRefusal()`, `TelegramAuth.maxAge/changesState`, bekleyen soru anahtarı `TelegramAuth.pendingKey` (ChatRunner `pendingKey`), evde/dışarıda 2 dk yaş sınırı, gruplarda yazanlar `Store.telegramSenders`; Tuya sessiz yedek (`tuyaFailover`, `tuyaReadySince`, `tuya_standby_notice` bildirimi, durum `tuya_standby_detail`). Store `hbUrl`, `hbMin`, `ntfyUrl`, `webhookUrl`, `tgSenders`; yedeğe `ntfyUrl`, `webhookUrl` (canlılık adresi ve yazanlar cihaza özel, girmez).
- Kural düzenleyicisi: Saat olayı (TimeChip + gün seçimi, `AutomationForm.clockMinute/clockDays`), "Eylem ekle" ile ek eylem kartları (tür, cihaz/kanal, sahne, döngü, öncekinden sonra bekleme, sil; yalnız Otomasyon kipinde), özet "… → 20 dk sonra: …".
- Ayarlar: Uyarılar → Uyarı ayarları → Alarm → "ntfy ve webhook" (`HooksDialog`, Dene), Ayarlar → İzleme → "Canlılık adresi" (`HeartbeatDialog`), Akıllı uyarılar → Telegram → "Gruplarda kim kontrol edebilir" (`GroupControlDialog`) — `desktop/ui/settings/HooksUi.kt`.
- Yardım ve hakkında: "Yapay zekâ ile yardım" (`AiHelp.kt`; istem `desktop_ai_guide` masaüstü menülerine göre yeniden yazıldı, `desktop_ai_p_fix_body` PC sorunları; yalnız Kopyala) ve "Web sitesi" satırı (TR kök, diğer diller /en/).
- Çökme raporu (2.33): `CrashLog` yakalanmamış hatayı ve pencerenin ilk hatasını `%APPDATA%\SwitchGuard\crashes\` altına yazar (en çok 5); açılışta görülmemiş en yeni hata için `CrashPromptHost` sorar, Gönder e-posta uygulamasında rapor açar, açılamazsa panoya kopyalar. Metinler `desktop_crash_*` 20 dilde.
Simgeler `icons-v018.txt`.
Taşınmayan: 2.34 video tasarımı (masaüstünün kendi görünümü var), Wear OS kaldırma, Wi-Fi aktarımı (masaüstünde yok), widget güvenliği, WakeScheduler/EventNotifyIds (Android'e özgü).

## 0.19.0 eşitlemesi (telefon 2.38–2.58, master `d189526`)

Olduğu gibi kopyalanan: core/ AreaSummary, AutomationTemplates, AutomationTrace, ConfirmOff, ControlRoute, DeviceUsage, EsphomeProtocol, FollowRule, HaProtocol, Helpers, HomeEnergy, HueProtocol, KasaProtocol, LanFound, LanProtocol, LightLevel, LocalDevice, LoopGuard, PendingChanges, RuleShare, RuleToDevice, ScriptRunner, ShellyAuth, ShellyProtocol, SnapshotDiff, StandbyControl, StepTree, TapoProtocol, TasmotaProtocol, Zone (yeni); AlertsView, Automation, DeviceGroup, DeviceLayout, DeviceParser, DeviceSnapshot, OutboundHooks, Scene, Sensors, StandbyGrid, Sun (güncel); 2.38–2.58'in bütün core testleri. api/ EsphomeLan, HaLan, HueLan, KasaLan, LocalLan, PolledLan, ShellyLan, TapoLan, TasmotaLan (yalnız `android.util.Log` → masaüstü Log, `Context` içe aktarması silindi). strings.xml: telefonda olup masaüstünde olmayan bütün anahtarlar 20 dile eklendi (çevirisi olmayan dilde İngilizcesi).
Masaüstüne uyarlanan:
- Yerel ağ: `api/LanContext.kt` (`typealias Context = Any`, ortak JmDNS örneği `Mdns`), `MdnsBrowser` ve `EwelinkLan` JmDNS ile yeniden yazıldı (TXT okuma aynı; TXT güncellemesi gelmese de 30 sn'de bir yeniden okunur), `LanScan.wifiAddress` varsayılan yolun IPv4'ü, Kasa yayınında MulticastLock yok. `EwelinkClient` kontrol yolu (AUTO/LAN/CLOUD) ve devicekey okuma. Shelly'yi kendi erişim noktasından kurma (ShellySetup) yok: Wi-Fi değiştirmek gerekir, önce Shelly uygulamasıyla ev ağına bağlanır. Wi-Fi adı `netsh wlan show interfaces`'ten.
- Store: lanControl, lanRoutes/routeOf, lanKeys/shellyAuth/haServer (gizli), localDevices, userGroups + alan grupları, confirmOff/needsConfirm, helpers, snapshotsForRules, standbyIdleDim, standbyControl, ruleOnDevice; canlı durum bellekte, yalnız ölçüm değişimi diske 30 sn'de bir (`SnapshotDiff`, kapanışta `flushSnapshots`). RuntimeState scriptRuns (eski actionSteps çevrilir), savedStates. `data/TraceLog` dosyada (`traces.json`). Yedeğe localDevices, lanRoutes, confirmOff, helpers, ruleOnDevice.
- MonitorEngine: MonitorService 2.38–2.58 — yerel ağ (restartLan/refreshLocal/applyLan, RouteMerge ile bulut/yerel yetki), kural çalışmaları (startRule/advanceRun/runsTick/startQueued, RunPolicy), yardımcılar (`updateHelpers`, süre dolumu), döngü koruması (LoopGuard), yeni eylemler (TOGGLE, SET_LEVEL, SAVE/RESTORE_STATE, SEND, sayaç), kural izi, `runRule`. Bildirimdeki "Kapat" düğmesi yok (Windows bildirimi).
- Telefon arayüzü uyarlama katmanıyla taşındı (`src/main/kotlin/com/macerce/switchguard/ui/`, `tools/port_ui.sh`): `R.kt` (`tools/gen_r.py`; Int kimlik → metin anahtarı `RKeys`), `PhoneShim.kt` (stringResource, LocalContext, Store.get, Toast = tepsi bildirimi, BackHandler yok), `PhoneUtil.kt` (TV/odak işlevleri boş, saat seçici masaüstü TimeDialog), `PhoneServices.kt` (MonitorService/Actions/HelperControl karşılıkları, pano, QR, Wi-Fi adı, bölge yok), `PhoneParts.kt`. Taşınan ekranlar: AutomationsScreen (yalnız AutomationEditor ve kart; liste masaüstünün), RuleStepsUi, AutomationTraceUi, FollowRuleUi, RuleShareUi (paylaş = kopyala + QR), Components, AreaUi, LanAddUi, HaConnectUi, RouteUi, DeviceUsageUi, HomeEnergyUi. Eski masaüstü kural düzenleyicisi ve AutomationForm kaldırıldı (`EditorParts.kt`'de döngü düzenleyicisinin parçaları kaldı).
- Ekranlar: Otomasyonlar (şablon seçici, Bağlı cihaz, içe aktar, yardımcılar şeridi, telefon kartı: son çalışma, Şimdi çalıştır), Uyarılar'daki koşullu uyarı düzenleyicisi telefonunki; Cihazlar (alan kartları + alan sayfası + düzenleme çubuğu, davet kartı, yeni alan, yerel ağdan ekle, ev enerjisi, gizli cihazlar ve "Gizli: n", kartta geri sayım); cihaz sayfası (alan satırı, kontrol yolu, yerel cihaz kartı, kapatırken onay, "bu cihazı neler kontrol ediyor"); anahtar denetimi kapatırken onay sorar; sohbette onaylı kapatma; Ayarlar → İzleme → Yerel ağ kontrolü, Görünüm → boştayken kıs; bekleme ekranı yeni ızgara biçimi (satır 64 dp ≠ sütun 44 dp, eski kayıt `v2#` ile çevrilir), kart başına dokunuş kipi, boşta kısma katmanı, bağlantı yok şeridi; yapay zekâ istemine 0.19 paragrafı (EN/TR).
Taşınmayan: duvar panosu/ana ekran kipi (HomeLauncher, Android), Wear OS kaldırma, bildirimdeki Kapat düğmesi, Shelly AP kurulumu, 2.34 video tasarımının geri kalanı (masaüstünün kendi görünümü; yalnız taşınan ekranlar telefon bileşenlerini kullanır), TV'ye özgü odak/kumanda.
Simgeler `icons-v019.txt`. Bağımlılıklar: jmdns 3.5.9, slf4j-nop, zxing core 3.5.4.

## 0.19.1 eşitlemesi (telefon 2.58.1–2.59.0, master `66f6831`)

Olduğu gibi kopyalanan: core/ EnergyCounter, TuyaPowerWatch (yeni) + testleri; api/ TuyaClient (`getStatus`, `counterReadings` = `/v2.0/cloud/thing/{id}/report-logs?codes=add_ele`).
Masaüstüne uyarlanan:
- MetricsLog (JDBC): şema 3 — `counter(ts, device_id, kwh, PK(device_id, ts))`, `counter_sync`; `addCounter` (INSERT OR IGNORE), `counterSyncedUntil`, `counterEra`; kwh/summary/cost sayaçlı cihazda sayaçtan, en yüksek güç watt ölçümlerinden; `sampleCount` sayaç döneminde sınırsız; `hasPowerData`/`firstPowerTime` sayacı da sayar. MetricsLogTest'e sayaç testi.
- MonitorEngine: `tuyaPowerTick` (ana pencere öndeyken açık Tuya prizleri 3 sn, arkada ≥20 W 10 sn / çalışma başına 30 dk; ağ `tuya-io` iş parçacığında, zamanlayıcı kuşak sayacıyla), `tuyaCounterTick` (saatte bir, pencere açılınca 5 dk), `onAppFront`; `MonitorEngine.appInFront` MainWindow'da `visible && !isMinimized`. TuyaApi'ye `getStatus`/`counterReadings` (FakeTuya da).

## 0.19.2 eşitlemesi (telefon 2.59.1)

Olduğu gibi kopyalanan: core/ TuyaPowerWatch + test (mesaj kanalı canlıyken sorgu yok; 30 sn öndeyken / 60 sn arkada, çalışma başına 15 dk; ayda en çok 3000 istek, sayaç `RuntimeState.tuyaPowerBudget` "yyyyMM:sayı").
Masaüstüne uyarlanan: MonitorEngine `feedLive = store.tuyaLive && tuyaSocket.ready && !tuyaFailover.standby`, her sorgu `spent(month)`; sayaç tazeleme pencere açılınca 15 dk.

## 0.20.0 eşitlemesi (telefon 2.60.0)

Taşınan: ui/HomeEnergyUi (port_ui.sh; "Buluttan al" düğmesi `CloudFetchButton`), metin `cloud_fetch` 20 dilde, R.kt yeniden üretildi. Uyarlanan: PhoneServices `Actions.refresh` → `engine.syncNow()`; `syncNow` artık eWeLink + `syncTuya` + `tuyaCounterTick(force)` (en sık 60 sn).

## 0.21.0 eşitlemesi (telefon 2.61.0)

Olduğu gibi kopyalanan: core/ TuyaLocalProtocol (+ tinytuya vektörlü test), TuyaPowerWatch (`local` parametresi), api/ TuyaClient (`localInfo`), api/ TuyaLocal (yalnız Log içe aktarması masaüstü).
Uyarlanan: Store `tuyaLocalKeys` (gizli), `tuyaDpCodes`, `tuyaLocalSeen` (yedeğe girmez); MonitorEngine `tuyaLocalTick` (TUYA_IO), `applyTuyaLocal`, `applyLanParams`; EwelinkLan `onParams` + alan adı günlüğü; StoreTest gizli anahtar listesi. Not: DeviceDetailSnapshotTest.ewelinkPlugWithTimers tam test çalışmasında 5 sn sınırını aşabiliyor (değişiklikten önce de; tek başına geçer).

## 0.22.0 eşitlemesi (telefon 2.62.0)

Olduğu gibi kopyalanan: core/ NetworkPin (yeni), Dimmer (yeni), HaRegistry (yeni; HaProtocol ışık parlaklığı için), LocalDevice (`network`, `searchable`, hiç okunmamış cihazın anahtarı bilinmiyor → ilk okumada sahte "açıldı" alarmı yok), LanFound, DeviceSnapshot (`brightness`, `levelKey`), DeviceParser, WsMessages, Tuya (parlaklık aralığı, `switch_led_1`), HaProtocol; api/ TuyaClient (`setLevel`).
Uyarlanan: api/ TuyaLocal (sabit IP `pin`, sürüm tahmini; Log masaüstü), LocalLan (`network`/`searchable`, başka ağda yerel komut yok); Store `devicePins`; MonitorEngine (`restartLan` ağa göre süzer, 15 sn'de bir `netsh` ile Wi-Fi adı denetimi → değişince yerel aramalar yeniden kurulur, Tuya sabit IP/ağ, anahtar yenileme 15 dk sınırı, `lanChanged` Tuya'yı da yeniler); AppGraph `LocalLan.network`; WindowsWifi önbellekli `cached()`/`refresh()`; ui/ NetworkPinUi (port_ui.sh + `MonitorService.restartLan`), LanAddUi (ekleme penceresinde ağ adı/IP, cihaz kartında "Ağ ve IP"), DeviceDetailScreen `TuyaLocalCard`; metinler `phone-v262.xml` (20 dil). Testler: NetworkPinTest, DimmerTest kopyalandı; AreasAndRoutesTest beklentisi telefondaki gibi.
Taşınmayan (yalnız telefon): Home Assistant paneli, dimmer panosu ve termostat kadranı (masaüstü cihaz sayfası parlaklığı okur ama sürgü yok).

## 0.23.0 eşitlemesi (telefon 2.62.0 kalanları + 2.63.0–2.66.1, master `89536c2`)

Olduğu gibi kopyalanan: core/ Access, FirmwareUpdates, Mqtt, PrintTracker, Printer, Reach, Site, HaFlow, HaForm, HaServices (yeni); Automation, DeviceKind, DeviceSnapshot, HaProtocol, LocalDevice, SensorAlerts, Sensors, ShellyAuth, ShellyProtocol, StandbyGrid, Sun, Tuya, TuyaLocalProtocol (güncel); api/ HttpPrinters, HaApi (yeni); testler PlacesAccessTest, PrinterProtocolTest, Research266Test, ShellyButtonTest. api/ EwelinkClient (POWR316 `uiActive` düz sayı), HaLan, LocalLan, PolledLan, ShellyLan, TuyaLocal: telefon farkı yama olarak uygulandı (masaüstü uyarlamaları korundu).
Masaüstüne uyarlanan:
- api/ BambuLan, WsPrinters, PrinterLan (MulticastLock/SuppressLint yok, Log masaüstü).
- data/ PrintLog: SharedPreferences yerine `print_log.json`; `init(dir, strings, notify)` AppGraph'ta, bildirim DesktopHost.notify. Store: reachOf, sites/saveSite, accessDevices/accessPos, safetyAlertsSeen + ensureSafetyAlerts (duman/gaz/CO/arıza ilk görülünce alarm uyarısı). Yedeğe sites, access, safetyAlertsSeen (accessPos girmez).
- service/ AccessControl (Context = Any; röle komutu `Actions.setSwitch` → motor `control`). MonitorEngine: geçmiş istatistiği koşulu (`e.history` = MetricsLog.sensorSamples), Shelly/HA fiziksel düğme tetikleyicisi (`onButton`), güvenlik sensörü sessiz saatte de alarm, yazılım güncellemesinde çevrimdışı bekletme (FirmwareUpdates).
- ui/ (port_ui.sh): AccessUi, BambuCloudUi, ControlsUi, DimmerUi, HaFormUi, HaPanelUi, PlanView, PrinterUi, ReachUi, SiteUi, StandbySite; AutomationsScreen, Components, LanAddUi telefon farkı yama. PhoneServices `Actions.setSwitch/setLevel`, PhoneUtil `DateUtils`/`DateFormat` karşılıkları.
- Plan3D: SceneView/Filament Windows'ta yok → aynı imzayla PlanView'in izometrik 3B çizimi.
- Ekranlar: Cihazlar başlığında "Diğer" menüsü (Yeni mekân, Kapı/panjur ekle, HA paneli), Kapılar ve panjurlar / Mekânlar şeritleri, alan sayfasında alanın kapıları, "yerel cihazlar dışarıdayken" notu, mekân sayfası; cihaz sayfasında yazıcı paneli + baskı geçmişi, dimmer sürgüsü, "Nereden çalışır" kartı; sensör uyarılarında duman/gaz/CO/arıza; Ayarlar → Yardım → "Neyi nereden kullanırım?"; bekleme ekranında mekân widget'ı ve güvenlik sensörleri.
- Metinler `phone-v266.xml` (20 dil). Düzeltme: 0.22.0'daki `phone-v262.xml` Strings.FILES listesinde yoktu (metinler anahtar adıyla görünüyordu), eklendi. Simgeler `icons-v266.txt`.
Taşınmayan: gerçek 3B (Filament), kamera sesi, bekleme ekranından alanın yerinden büyüyen geçiş animasyonu (uygulama penceresi açılır, mekân planı alana odaklı gelir).

## 0.28.0 eşitlemesi (telefon 2.87.1–2.87.2)

Olduğu gibi kopyalanan: `core/Tuya.kt` (`TuyaSign.canonicalPath`), `core/TuyaLock.kt` (`liveVideo`, `LockCapture.angle`), `api/TuyaClient.kt`, `api/TuyaLockApi.kt` (`door-operate` kapatma, `liveStreamUrl`, sıralı geçmiş sorgusu, `TuyaLockUnsupportedException`) ve ilgili testler (`TuyaTest`, `TuyaLockTest`, `TuyaLockApiTest`).
Masaüstüne uyarlanan:
- `ui/TuyaLockUi.kt`: Canlı HLS izleme ve canlıdan kare alma FFmpeg (`FFmpegFrameGrabber` + `Java2DFrameConverter` → `ImageBitmap`) ve `BufferedImage`/`AffineTransform` JPEG döndürme ile masaüstüne uyarlandı (`LIVE_AUDIO_SUPPORTED = false`).
- Metinler `phone-lock.xml` (20 dil) + `R.kt` (`tools/gen_r.py`); simgeler `icons-lock.txt`.

## 0.24.0 eşitlemesi (telefon 2.68.0)
Test edilen cihazlar sayfası: ui/TestedDevices.kt port_ui.sh ile taşındı; Yardım bölümünde giriş (CheckCircle simgesi — masaüstü simge kitaplığında Verified yok). Dizgeler phone-v268.xml (uzun metinler yalnız EN/TR; diğer dillerde EN kopyası, StringsTest her dilde anahtar istiyor).

## 0.25.0 eşitlemesi (telefon 2.69.0–2.75.0, master `e58ca51`; 0.24.1 HA Kaydet düzeltmesi de içinde)
Olduğu gibi kopyalanan: core/ ChangeDetector, Cycle (geçiş gecikmesi `delaySeconds`, önce kapat sonra aç), DeviceKind (HUB), DeviceLayout (`split`, `packHalves`), DeviceParser (SPM ana birim/alt cihaz, `ck_channel_name`), DeviceSnapshot (`parentId`, `channelNames`, `viewChannel`/`channelView`, `isHub`), EnergyReport (`summarizeRange`), EventText (`cycleSpan`), LanProtocol (`subDevId`), PendingChanges (`computeChannels`), EnergyRange, LivePower, QrCommand (yeni) + testleri (CameraSampleSizeTest, LivePowerTest, PackHalvesTest, PendingChangesTest, QrCommandTest). Telefon farkı yama olarak: api/ EwelinkClient (SPM alt cihaz 4002 doğrulaması, kanal kanal canlı güç), EwelinkLan (ana birim anahtarı, alt cihaza yerel komut), core/ ChatCommand ("… hariç tüm ışıklar"), data/ MetricsLog (`summaryRange`), ui/ AutomationsScreen, Components, DeviceUsageUi (kanal adları).
Masaüstüne uyarlanan:
- Store: `channelNames` + `setChannelNames` (snapshots yazılırken uygulanır), `qrKey` (yedekte; BackupContent'e `channelNames`, `qrKey`). EventLog `add` kimlik döner, `update` (döngünün tek satırı). Strings `event_cycle_running`, `cycleSpan`.
- MonitorEngine: SPM alt cihaz komutunda durum karta hemen işlenir; LivePower — gücü okuyan her kural + pencere öndeyken ya da bekleme ekranı açıkken (`MonitorEngine.standbyShown`) açık güç ölçerler için canlı güç istenir (telefonda widget/ana ekran karşılığı), "veri yok" uyarısı yalnız kural varsa; döngü geçmişi tek satır (`logCycle`, `cycleSent`, `CYCLE_SENT_MS`).
- Arayüz: cihaz sayfasında Kanal adları / Kanalları ayrı kart olarak göster / ana birim bağı (ui/ChannelNamesUi port_ui.sh), kanal düğmelerinde ad, Cihazlar'da ayrı kanal kartları + boşluksuz yarım kart dizilimi + kanal başına geri sayım, SPM ana birim kartı ("n alt cihaz", Router simgesi), döngü düzenleyicisinde Gecikme (düğmelerle 0–10 sn, sonra 15 sn–1 sa basamakları; telefonda değere dokunup yazılır), raporlarda/sahnelerde/gruplarda/döngülerde kanal adları, enerji geçmişinde "Tarih aralığı seç…" (Material3 DateRangePicker) + PDF/CSV özel aralık, Ayarlar → Uygulama → QR komutları (ui/QrCommandsUi port_ui.sh; masaüstünde tarama yok: PNG Resimler\SwitchGuard'a kaydedilir, bağlantı kopyalanır; service/QrRunner yalnız hedef/etiket kısmı), gizlilik bağlantısı sitede (/gizlilik/, /privacy/), kamera küçük resimleri 640 px'e küçültülür ve pencere gizliyken yenilenmez.
- Metinler `phone-v275.xml` (20 dil; qr_* yalnız EN/TR), `power_data_stale` yerinde güncellendi. Simgeler `icons-v275.txt`.
Taşınmayan (Android'e özgü): widget'lar ve widget tazeleme, QR okutma/App Link, Play cihaz uyumluluğu ve 3B GLES düşüşü, harita karo önbelleğinin bellek baskısında boşaltılması (onTrimMemory).

## 0.26.0 eşitlemesi (telefon 2.76.0–2.78.0, master `fb34534`)
Olduğu gibi kopyalanan: core/ EwelinkCounter, SpmHistory (yeni) + testleri (EwelinkCounterTest, SpmHistoryTest, DeviceParserTest yaması). Telefon farkı yama olarak: core/ DeviceParser (`deviceApiKeys`), WsMessages (`WsEvent.Config`), api/ EwelinkClient (`requestLiveEnergyOverSocket`, `socket`, `deviceApiKeys`, öğrenilen uiActive biçimi), EwelinkSocket (`sendUpdate`).
Masaüstüne uyarlanan:
- engine/Sources: `EwelinkApi.getDeviceParams`, `EwelinkLive.sendUpdate` (varsayılanlı, sahteler değişmedi); gerçek kaynakta `EwelinkClient.socket` atanır.
- RuntimeState: `ewelinkCounterMarks`, `spmHistory`.
- MonitorEngine: canlı güç WS hazırken 50 sn / 60 sn; `ewelinkCounterTick` saatte bir `getDeviceParams` (EWELINK_IO thread'i) + her WS/yerel ileti `ewelinkCounterMark`; SPM geçmişi `requestSpmHistory` (WS hazır olunca, cihaz listesi gelince, saatte bir; kanallar 1,5 sn, birimler 8 sn arayla, yanıtsız kanal 30 sn sonra yeniden) → `applySpmHistory` toplam + `id#kanal` sayaçları.
- Arayüz: cihaz sayfası enerji bölümünde SPM için Tümü / kanal FilterChip'leri (bugün/bu ay, geçmiş, PDF/CSV seçime göre; tek kanal raporunda ad "Cihaz · Kanal").
Not: DeviceDetailSnapshotTest.ewelinkPlugWithTimers 0.25.0'da da başarısız (zamanlayıcı penceresi, bu değişiklikle ilgisiz); diğer 1048 test geçiyor.

## 0.27.0 eşitlemesi (telefon 2.79.0–2.79.2, master `2f2e099`)
Olduğu gibi kopyalanan: core/ PowerOn (yeni) + PowerOnSettingTest. Telefon farkı yama olarak: api/ TuyaClient (`setCode`).
Masaüstüne uyarlanan:
- DeviceActions: `Ewelink.setParams` (varsayılanlı, sahteler değişmedi), yeni `Tuya` arayüzü (`status`, `setCode`; varsayılan RealTuya), `loadPowerOn` / `savePowerOn` (eWeLink `startup` / `configure` kanal kanal, SPM 4002'de yeniden okuyup doğrular; Tuya `relay_status` yazımı korunur).
- Arayüz: cihaz sayfasında zamanlayıcıların altında "Elektrik gelince" (devices/PowerOnUi.kt): uyarı kuralı satırlarıyla aynı düzen (simge + kanal adı, altında Açık / Kapalı / Son durum SegmentedButton), açıklama kartın altında ("bilgisayar kapalıyken"). Ayarı bildirmeyen cihazda gizli.
- Metinler `phone-v279.xml` (20 dil; power_on_desc masaüstüne göre "bilgisayar"). Simge PowerSettingsNew zaten listede.
Testler: DeviceHelpersTest (kanal kanal, Tuya yazımı), DeviceDetailSnapshotTest.fourChannelRelayWithPowerOn; toplam 1056 test geçiyor.

## 0.28.0 eşitlemesi (telefon 2.87.1, exp/next-ui; Tuya akıllı kilit)
Olduğu gibi kopyalanan: core/ TuyaLock, TuyaMediaCrypto (yeni), Tuya (`snapshot`/`apply` kilit durumu, `category`, `productId`, snake_case alanlar, gömülü `status`), TuyaListenerCheck (uyuyan kilit kaçırma sayılmaz), DeviceParser (`category`, `lock` kalıcı; telefonun bozuk kayıt toleransı da geldi); api/ TuyaClient (paylaşılan ev keşfi `space/child` → `homes/{id}/members` → `users/{uid}/devices`, 6 sa önbellek; `lockApi`, `lockCapabilities`, `cachedLockCapabilities`, imzalı fotoğraf indirme), TuyaLockApi (yeni) + testleri (TuyaLockTest, TuyaLockApiTest, TuyaClientTest, TuyaTest, TuyaSensorsTest, DeviceKindTest).
Telefon farkı yama olarak: core/ DeviceSnapshot (`category`, `lock`; masaüstünde `printer` korunur), DeviceKind (kilit → DOOR, `dlock`; PRINTER korunur), data/ EventLog (`EventKind.LOCK`).
Masaüstüne uyarlanan:
- Store: `tuyaLockSpecs` (yedeğe girmez, buluttan yeniden taranır; `disconnectTuya` siler).
- MonitorEngine: senkronda `TuyaLock.carry` + `TuyaLockEvents.sync`, canlı iletide `TuyaLockEvents.live`, `lockAlerts` (günlük + bildirim; kritik olay cihaz izleniyorsa `host.showAlarm`); metin `ui/TuyaLockUi.lockEventText(DesktopContext, …)`.
- Arayüz: ui/TuyaLockUi (port_ui.sh); platform bölümü masaüstüne göre: fotoğraf önbelleği `%APPDATA%\SwitchGuard\lock-photos`, çözme skia `Image.makeFromEncoded`, Kaydet = Resimler\SwitchGuard, Paylaş = varsayılan görüntüleyicide aç, dinamik şifre "Paylaş" = panoya kopyala, büyük fotoğraf 960×720 pencere; kapsül seçici yerine açılır `Picker`. DeviceDetailScreen'de kontrolün altında `TuyaLockSection`.
- Metinler `phone-lock.xml` (yalnız EN/TR; diğer dillerde İngilizceye düşer), R.kt yeniden üretildi. Simgeler `icons-lock.txt` (BatteryFull, Password).

## Kameralar kaldırıldı (22 Ara 2026)

Telefondaki gibi (2.86.0) RTSP/ONVIF kamera desteği silindi. Kalan tek canlı görüntü akıllı kapı kilidininki (`TuyaLockUi`, FFmpeg). Açılışta eski `cameras`/`cameraPass` kayıtları diskten silinir.

## 0.28.0 eşitlemesi, ikinci tur (telefon 2.80.0–2.88.0, exp/next-ui `ac57cf9`)
Olduğu gibi kopyalanan: core/ BusyGuard, PowerWarning, RuleRehearsal (yeni) + testleri; core/api/data farkları üç yollu birleştirildi (taban `2f2e099`). 3B yazıcı ve 3B plan dosyaları telefondaki gibi silindi.
Masaüstüne uyarlanan:
- Arayüz telefonun 2.86 görünümünde: Theme.kt, NextChrome.kt (GlassCard, AmbientBackdrop, TelemetryBeacon, NextSectionOverline), yuvarlak düğme ve kartlar. ui/DeviceListParts.kt + ui/DeviceHero.kt telefonun DevicesScreen/DeviceDetailScreen parçalarıdır. Kart boyutu seçimi kalktı; kart bölümler arasında sürüklenebilir.
- İzlemeyi durdurma onayı (`AppState.askStop`): durum kartı, kenar çubuğu ve tepsi menüsü aynı pencereyi açar.
- BusyState (bekleyen komut, "cihaz çalışıyor, yine de kapat?"), toplu kapatmada koru, sensör sessizliği uyarısı, güç uyarısı şablonu, kural provası (düzenleyicide deney şişesi), ev enerjisi toplamı, uzaktan erişim rehberi.
- Site ve gizlilik adresleri switchguardapp.com.
- Metinler `phone-v288.xml` (20 dil; uzaktan erişim rehberi 0.28.1'de tüm dillere çevrildi), simgeler `icons-v288.txt`.
- Testler yan yana: `gradlew test -PtestForks=4`. TransferNet satır okuması masaüstünde kendi kodudur; GarbageInputTest'in `lineReaders` bölümü alınmadı.
