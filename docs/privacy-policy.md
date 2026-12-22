# SwitchGuard – Privacy Policy / Gizlilik Politikası

_Last updated / Son güncelleme: 23 December 2026 / 23 Aralık 2026_

## English

SwitchGuard ("the app") monitors smart devices in **your own** eWeLink and/or Tuya (Smart Life) account and alerts you when they change. It is developed by an independent developer and is not affiliated with eWeLink, CoolKit, ITEAD or Tuya.


**Who is responsible:** the developer of SwitchGuard (the Google Play developer "SwitchGuardApp") is the data controller for the little data that reaches us. Contact: switchguardapp@gmail.com.

**In short:** SwitchGuard has no account of ours, no ads, no analytics and no tracking. Almost everything stays on your device. Data leaves your device only in the cases below, and only for the purpose given:

| Data | What it is used for | When it leaves your device, and to whom | Legal basis | How long |
|---|---|---|---|---|
| Approximate location (optional) | Sunrise/sunset rules, outside-temperature rules, today's weather on the standby screen, the TV home screen and the spoken status summary | Rounded to about 100 m, to Open-Meteo (`api.open-meteo.com`) to get the weather: about every 30 minutes while you have a temperature rule, and when a weather card or the spoken summary is shown | Your consent (the in-app explanation and Android's permission) and providing the feature you asked for | Kept on your device until you change or delete it; we never receive it |
| Precise and background location (optional, zones only) | Zone automations: switching your devices when you arrive at or leave a zone you created | Never. Android's geofencing tells the app on the device when you enter or leave a zone; your route is not tracked or recorded | Your consent (the in-app explanation and Android's "Allow all the time") | On your device until you delete your zones |
| Email address, crash logs and diagnostics (optional) | Answering you and fixing the problem you report | Only if you tap "Send problem report": the app opens your own email app with the report text; nothing is sent until you press Send there. The report goes to switchguardapp@gmail.com | Your request (you choose to send it) and our legitimate interest in fixing bugs | Deleted when the problem is resolved, at the latest 12 months after your last message |
| Your devices' names, states and readings, your rules and settings | Monitoring, alarms, automations, charts | To the platforms you connect (eWeLink, Tuya, Home Assistant, and only if you turn them on: Telegram, ntfy, your webhook), to do what you ask | Providing the feature you asked for | On your device; events at most 2,000 entries, readings up to 400 days |
| Tuya smart lock data (optional, only if you have a Tuya door lock): lock and door state, battery, door history (time, unlock method and the user name or number set on the lock), door camera live view and photos, temporary passwords | Showing the lock's state, locking and unlocking when you ask, door history, lock alerts, seeing who is at the door, guest passwords | Only between your device and your own Tuya Cloud project, when you open the lock's page or use one of its buttons (state changes and alerts also arrive while monitoring). We never receive it | Providing the feature you asked for | Live view is not recorded. Photos are kept in the app's temporary cache on your device; a photo leaves it only if you save or share it. Lock alerts are part of the device event history (at most 2,000 entries). Door history and temporary passwords stay in your Tuya account |

We do not sell data, do not use it for advertising or profiling, and do not combine it with other sources.

**What the app stores (only on your device):**
- The eWeLink developer App ID and App Secret you enter.
- The access/refresh tokens eWeLink issues after you sign in, your eWeLink user key and email address.
- If you connect Tuya: the Access ID and Access Secret of your own Tuya Cloud project and the temporary access token Tuya issues.
- The names and on/off/online states of your devices, energy readings of power-metering devices, readings of your eWeLink sensors (temperature, humidity, light, door, motion, water leak, battery) and their history, your alert rules, automations and settings (including the alarm sounds you pick).
- A history of device events (at most 2,000 entries) and power/sensor readings (kept for up to 400 days).

**Who the app talks to:** only the official servers of the platforms you connect — eWeLink (`*.coolkit.cc` / `*.coolkit.cn`) and Tuya (`openapi.tuya*.com`, message service `mqe.tuya*.com`) — to sign you in, read your devices' states, receive live updates and switch devices on or off when you ask it to. If you turn on "Tell someone else", it also talks to Telegram (`api.telegram.org`); if you use temperature rules, it asks Open-Meteo (`api.open-meteo.com`) for the outside temperature; zones use OpenStreetMap map tiles and Open-Meteo place search (see below). Copies installed outside Google Play check GitHub (`api.github.com`) for new versions; this request contains nothing about you or your devices. The app has **no server of its own**, and contains **no analytics, advertising or tracking SDKs**. No data is sold or shared with third parties.

**No purchases:** the app is free with every feature, on Android and Windows. It has no in-app purchases, subscriptions, license keys or payment code, and collects no payment information.

**Your eWeLink password** is entered on eWeLink's own sign-in page; the app never sees or stores it. Tuya uses your Cloud project keys, not your password. The TP-Link (Tapo) account details you type are handled as described under "Local network control" below.

**Transfer to your other devices:** if you use "Send to another device", the app sends your Tuya keys, rules, automations and settings directly to your own TV or tablet on the same home Wi-Fi network, encrypted with the one-time 12-character code shown on that device. Nothing passes through any server; eWeLink API keys and the eWeLink session (sign-in) are never transferred.

**Local network control:** the app finds your eWeLink devices on your Wi-Fi (mDNS) and sends on/off commands to them directly, encrypted with each device's own key from your eWeLink device list. This traffic stays inside your network; the keys are stored encrypted on the device and are not backed up. Devices you add yourself from the local network (Shelly, Tasmota, ESPHome, Philips Hue, TP-Link Kasa and Tapo, and SONOFF devices in DIY mode) are found the same way (mDNS, a broadcast, a scan of your Wi-Fi subnet that you start, or the IP address you type) and controlled directly inside your network, with no cloud. Device passwords, the Hue Bridge key and the TP-Link account email and password you enter are stored encrypted on the device only, are used only to talk to your own devices on your network (the TP-Link password is never sent anywhere; only a hash of it is used in the local handshake) and are not backed up or transferred. If you connect a Home Assistant server, the app talks only to the addresses you enter (home and optional outside address) using the access token you give; the token is stored encrypted on the device only and is not backed up or transferred.


**QR commands (optional):** a QR code you create holds a link to `switchguardapp.com/q` (codes made before version 2.87.3: `switchguard.macerce.workers.dev/q`); the command itself is after the `#` sign, a part that browsers never send to the website. The app reads and runs it on your phone. Each code is signed with a key made on your device (kept in the app's encrypted backup file so printed codes keep working after a restore). Scanning uses the Google Play services code scanner, which processes the camera image on the device; the app itself has no camera permission.

**Heartbeat URL, ntfy and webhook:** off unless you enter an address. With a heartbeat URL (e.g. healthchecks.io, Uptime Kuma) the app calls that address every few minutes while monitoring is healthy; the call carries no data. With an ntfy topic or a webhook, when a real alarm starts the app sends the alarm text, the time and this device's model name to the address you entered, and a short message when the alarm is dismissed. Nothing goes anywhere else, and anyone who knows a public ntfy topic can read its messages.

**Telling someone else (Telegram):** this is off unless you turn it on. If an alarm isn't dismissed within the time you choose, the app sends the alarm's text (time, device name and what happened) and your phone's name to the people or groups you picked, through a Telegram bot that you create and own; it sends one more message when the alarm is dismissed. If you turn them on, the same bot also carries power-outage messages, the daily summary and weekly report (device names, events and energy figures), and a pinned "watchdog" message that shows the app is running. The bot only accepts commands (status, take over an alarm, switch a device, run a scene, home/away) from the chats you picked; other chats are ignored. The bot token and the chosen chats are stored only on your device. Telegram's own privacy policy applies to these messages.

**Location and weather (optional):** sunrise/sunset and outside-temperature rules need a location. You type it in, or tap "Use this device's location" (approximate location permission, read only when you tap). Before Android's permission request, the app shows its own window explaining why location is needed and what it is used for; you can decline and type the place instead. It is stored only on your device. To get the weather the app asks Open-Meteo (`api.open-meteo.com`, no account), sending the saved location rounded to about 100 m and nothing else: about every 30 minutes while you have a temperature rule, and when a weather card (standby screen, TV home screen) or the spoken status summary is shown. Location is never used for ads and never sold.

**Zones (optional):** if you create a zone (an area on a map, e.g. your home) and use it in an automation, the app asks for precise location "all the time" (background location), after explaining why in its own window shown before Android's permission request. Android's geofencing (Google Play services) then tells the app when you enter or leave your zones, even while the app is closed; the app does not track or record your route. The map's "My current location" button asks the same way. Zones and your location stay only on your device and are never sent to us. To draw the map, the app downloads map tiles of the area you are looking at from OpenStreetMap (`tile.openstreetmap.org`); place names you search for are sent to Open-Meteo's place search (`geocoding-api.open-meteo.com`). You can delete zones or revoke the permission at any time.

**Phone calls on a critical alarm (optional):** if you set a phone number for a person under "Call on critical alarm", the app calls that number from this phone's own line (phone call permission) when a critical alarm isn't dismissed. The number is stored only on your device. The call is placed by your phone carrier like any normal call; nothing else is sent.

**Sensor readings:** values from your eWeLink sensors (temperature, humidity, light, door, motion, water leak, battery) come from your own eWeLink account like any other device state. The app keeps their history to draw charts and evaluate your rules; it is stored only on your device and is never sent anywhere.

**Charger as a power sensor (optional):** the app reads whether this phone or tablet is charging, only on the device.

**Entering keys from your phone (TV):** on a TV, "Enter from phone" shows a QR code that opens a page served by the TV itself on your home network. What you type there is encrypted in your phone's browser with a one-time key from the QR code and goes straight to the TV; it never leaves your home network.

**Voice commands (optional):** when you tap the microphone, speech is recognised by your device's built-in speech service (for example Google's on Android); the app receives only the recognised text and handles it on the device. Spoken answers use the device's text-to-speech.

**Backups:** app data is excluded from Android cloud backup and device transfer.

**Deleting your data:** sign out in Settings, clear the history, or uninstall the app — all data is removed from the device. You can also revoke access at any time from your eWeLink developer account or by deleting your Tuya Cloud project / unlinking your app account from it.

**Problem reports:** "Send problem report" (Settings, or the window shown after a crash) opens your own email app with a ready text: app version, device model and Android version, connection status, number of devices and rules, the main settings and recent crash logs. It contains no passwords, keys, tokens or location. You can read and edit it, and nothing is sent unless you press Send. We use it only to answer you and fix the bug.

**This website:** switchguard.macerce.workers.dev is hosted on Cloudflare. To count visits the site records the page, the browser type and the country; the IP address is used only in hashed form to tell visits apart and is not stored. There are no cookies, no ads and no third-party trackers.

**Transfers abroad:** the services the app talks to at your request (Open-Meteo, eWeLink/CoolKit, Tuya, Telegram, OpenStreetMap, Cloudflare for this website, Google for email) may process data outside your country, including outside Türkiye and the EU. This happens only to provide the feature you chose; under KVKK art. 9 and GDPR it relies on your explicit consent when you turn that feature on.

**Your rights (KVKK art. 11 and GDPR):** you can ask whether we process data about you, get a copy, have it corrected or deleted, object to processing, withdraw consent at any time (turn the feature off, revoke the Android permission or delete your zones), and complain to the Turkish Personal Data Protection Authority (KVKK) or your local data protection authority. Since almost all data is only on your device, you can delete it yourself as described above; for problem reports you sent us, write to switchguardapp@gmail.com and we will reply within 30 days.

**Changes:** if this policy changes, the date at the top changes and the new version is published here and linked from the app and Google Play.

**Children:** the app is not directed at children.

**Contact:** switchguardapp@gmail.com

## Türkçe

SwitchGuard ("uygulama"), **size ait** eWeLink ve/veya Tuya (Smart Life) hesabındaki akıllı cihazları izler ve değiştiklerinde sizi uyarır. Bağımsız bir geliştirici tarafından geliştirilmiştir; eWeLink, CoolKit, ITEAD veya Tuya ile bağlantısı yoktur.


**Veri sorumlusu:** SwitchGuard'ın geliştiricisi (Google Play geliştiricisi "SwitchGuardApp"), bize ulaşan az sayıdaki veri için veri sorumlusudur. İletişim: switchguardapp@gmail.com.

**Kısaca:** SwitchGuard'da bize ait hesap, reklam, analiz ve izleme yoktur. Neredeyse her şey cihazınızda kalır. Veri cihazınızdan yalnızca aşağıdaki durumlarda ve yalnızca yazılan amaçla çıkar:

| Veri | Ne için kullanılır | Cihazdan ne zaman ve kime gider | Hukuki sebep (KVKK m. 5) | Ne kadar saklanır |
|---|---|---|---|---|
| Yaklaşık konum (isteğe bağlı) | Gün doğumu/batımı kuralları, dış sıcaklık kuralları, bekleme ekranında, TV ana ekranında ve sesli durum özetinde bugünün havası | Yaklaşık 100 m'ye yuvarlanarak, havayı öğrenmek için Open-Meteo'ya (`api.open-meteo.com`): sıcaklık kuralınız varken yaklaşık 30 dakikada bir, bir de hava kartı ya da sesli özet gösterildiğinde | Açık rızanız (uygulama içi açıklama ve Android izni) ve istediğiniz özelliğin sunulması (m. 5/2-c) | Siz değiştirene ya da silene kadar cihazınızda; bize hiç ulaşmaz |
| Kesin ve arka planda konum (isteğe bağlı, yalnızca bölgeler) | Bölge otomasyonları: oluşturduğunuz bölgeye girince ya da çıkınca cihazlarınızı açıp kapatmak | Hiçbir zaman. Android'in bölge izlemesi giriş/çıkışı cihazda uygulamaya bildirir; yolunuz izlenmez, kaydedilmez | Açık rızanız (uygulama içi açıklama ve Android'in "Her zaman izin ver" izni) | Bölgelerinizi silene kadar cihazınızda |
| E-posta adresi, çökme kayıtları ve teşhis bilgisi (isteğe bağlı) | Size yanıt vermek ve bildirdiğiniz sorunu düzeltmek | Yalnızca "Sorun bildir"e dokunursanız: uygulama rapor metniyle kendi e-posta uygulamanızı açar; siz orada Gönder'e basmadıkça hiçbir şey gitmez. Rapor switchguardapp@gmail.com adresine gider | Talebiniz (göndermeyi siz seçersiniz) ve hataları düzeltmedeki meşru menfaat (m. 5/2-f) | Sorun çözülünce, en geç son mesajınızdan 12 ay sonra silinir |
| Cihazlarınızın adları, durumları ve ölçümleri, kurallarınız ve ayarlarınız | İzleme, alarm, otomasyon, grafikler | İstediğiniz işi yapmak için bağladığınız platformlara (eWeLink, Tuya, Home Assistant; yalnızca açarsanız Telegram, ntfy, kendi webhook adresiniz) | İstediğiniz özelliğin sunulması (m. 5/2-c) | Cihazınızda; olaylar en çok 2.000 kayıt, ölçümler en çok 400 gün |
| Tuya akıllı kilit verileri (isteğe bağlı, yalnızca Tuya kapı kilidiniz varsa): kilit ve kapı durumu, pil, kapı geçmişi (saat, açma yöntemi ve kilitte tanımlı kullanıcı adı ya da numarası), kapı kamerasının canlı görüntüsü ve fotoğrafları, geçici şifreler | Kilidin durumunu gösterme, istediğinizde açma ve kilitleme, kapı geçmişi, kilit uyarıları, kapıdakini görme, misafir şifreleri | Yalnızca cihazınız ile size ait Tuya Cloud projesi arasında, kilidin sayfasını açtığınızda ya da düğmelerini kullandığınızda (durum değişiklikleri ve uyarılar izleme sırasında da gelir). Bize hiç ulaşmaz | İstediğiniz özelliğin sunulması (m. 5/2-c) | Canlı görüntü kaydedilmez. Fotoğraflar cihazınızda uygulamanın geçici önbelleğinde durur; yalnızca siz kaydeder ya da paylaşırsanız dışarı çıkar. Kilit uyarıları cihaz olay geçmişine yazılır (en çok 2.000 kayıt). Kapı geçmişi ve geçici şifreler Tuya hesabınızda kalır |

Verileri satmayız, reklam ya da profilleme için kullanmayız, başka kaynaklarla birleştirmeyiz.

**Uygulamanın sakladıkları (yalnızca cihazınızda):**
- Girdiğiniz eWeLink geliştirici App ID ve App Secret bilgileri.
- Girişten sonra eWeLink'in verdiği erişim/yenileme token'ları, eWeLink kullanıcı anahtarınız ve e-posta adresiniz.
- Tuya bağlarsanız: size ait Tuya Cloud projesinin Access ID ve Access Secret bilgileri ile Tuya'nın verdiği geçici erişim token'ı.
- Cihazlarınızın adları, açık/kapalı/çevrimiçi durumları, enerji ölçen cihazların ölçümleri, eWeLink sensörlerinizin değerleri (sıcaklık, nem, ışık, kapı, hareket, su kaçağı, pil) ve geçmişleri, alarm kurallarınız, otomasyonlarınız ve ayarlarınız (seçtiğiniz alarm sesleri dahil).
- Cihaz olaylarının geçmişi (en fazla 2.000 kayıt) ve güç/sensör ölçümleri (en fazla 400 gün).

**Uygulamanın iletişim kurduğu yerler:** yalnızca bağladığınız platformların resmi sunucuları: eWeLink (`*.coolkit.cc` / `*.coolkit.cn`) ve Tuya (`openapi.tuya*.com`, mesaj servisi `mqe.tuya*.com`). Bu bağlantı giriş yapmak, cihaz durumlarını okumak, anlık güncellemeleri almak ve istediğinizde cihazları açıp kapatmak için kullanılır. "İkinci kişiye haber ver" özelliğini açarsanız Telegram'a (`api.telegram.org`), sıcaklık kuralı kullanırsanız dış sıcaklık için Open-Meteo'ya (`api.open-meteo.com`) da bağlanır; bölgeler OpenStreetMap harita karolarını ve Open-Meteo yer aramasını kullanır (aşağıya bakın). Google Play dışından kurulan kopyalar yeni sürüm için GitHub'a (`api.github.com`) bakar; bu istek sizinle veya cihazlarınızla ilgili hiçbir bilgi içermez. Uygulamanın **kendi sunucusu yoktur**; **analiz, reklam veya izleme kütüphanesi içermez**. Hiçbir veri satılmaz veya üçüncü taraflarla paylaşılmaz.

**Satın alma yok:** uygulama Android'de ve Windows'ta tüm özellikleriyle ücretsizdir. Uygulama içi satın alma, abonelik, lisans anahtarı veya ödeme kodu içermez; hiçbir ödeme bilgisi toplamaz.

**eWeLink şifreniz** eWeLink'in kendi giriş sayfasına girilir; uygulama şifrenizi hiçbir zaman görmez ve saklamaz. Tuya şifreniz değil, Cloud projenizin anahtarlarıyla çalışır. Girdiğiniz TP-Link (Tapo) hesap bilgileri aşağıda "Yerel ağ kontrolü" bölümünde anlatıldığı gibi işlenir.

**Diğer cihazlarınıza aktarma:** "Başka cihaza aktar" özelliğini kullanırsanız uygulama Tuya bilgilerinizi, kurallarınızı, otomasyonlarınızı ve ayarlarınızı aynı ev Wi-Fi ağındaki kendi TV'nize ya da tabletinize, o cihazda görünen tek seferlik 12 karakterlik kodla şifreleyerek doğrudan gönderir. Hiçbir sunucudan geçmez; eWeLink API anahtarları ve eWeLink oturumu (girişi) hiçbir zaman aktarılmaz.

**Yerel ağ kontrolü:** uygulama Wi-Fi ağınızdaki eWeLink cihazlarını (mDNS ile) bulur ve aç/kapa komutlarını, eWeLink cihaz listenizdeki cihaza özel anahtarla şifreleyerek doğrudan cihaza gönderir. Bu trafik ağınızın dışına çıkmaz; anahtarlar cihazda şifreli saklanır ve yedeğe girmez. Yerel ağdan kendiniz eklediğiniz cihazlar (Shelly, Tasmota, ESPHome, Philips Hue, TP-Link Kasa ve Tapo, DIY kipindeki SONOFF) aynı şekilde (mDNS, yayın, sizin başlattığınız Wi-Fi alt ağ taraması ya da yazdığınız IP adresiyle) bulunur ve bulut olmadan doğrudan ağınızın içinde kontrol edilir. Girdiğiniz cihaz şifreleri, Hue Köprüsü anahtarı ve TP-Link hesap e-postası/şifresi yalnızca cihazda şifreli saklanır, yalnızca ağınızdaki kendi cihazlarınızla konuşmak için kullanılır (TP-Link şifresi hiçbir yere gönderilmez; yerel el sıkışmada yalnızca karması kullanılır) ve yedeğe ya da aktarıma girmez. Bir Home Assistant sunucusu bağlarsanız uygulama yalnızca girdiğiniz adreslerle (yerel ve isteğe bağlı dış adres) verdiğiniz erişim anahtarıyla konuşur; anahtar yalnızca cihazda şifreli saklanır, yedeğe ve aktarıma girmez.


**QR komutları (isteğe bağlı):** oluşturduğunuz QR kod `switchguardapp.com/q` (2.87.3 öncesinde oluşturulanlarda `switchguard.macerce.workers.dev/q`) bağlantısı taşır; komutun kendisi `#` işaretinden sonradır ve tarayıcılar bu kısmı web sitesine hiçbir zaman göndermez. Komutu telefonunuzdaki uygulama okur ve çalıştırır. Her kod cihazınızda üretilen bir anahtarla imzalanır (geri yüklemeden sonra basılı kodlar çalışmaya devam etsin diye uygulamanın şifreli yedek dosyasına girer). Okutma, kamera görüntüsünü cihazda işleyen Google Play hizmetleri kod tarayıcısıyla yapılır; uygulamanın kendisinin kamera izni yoktur.

**Canlılık adresi, ntfy ve webhook:** siz bir adres girmedikçe kapalıdır. Canlılık adresi (ör. healthchecks.io, Uptime Kuma) girerseniz uygulama, izleme sağlıklıyken birkaç dakikada bir bu adrese veri içermeyen bir istek gönderir. ntfy konusu ya da webhook girerseniz gerçek bir alarm başlayınca alarm metni, saati ve bu cihazın model adı girdiğiniz adrese, alarm kapatılınca da kısa bir mesaj gönderilir. Başka hiçbir yere gitmez; herkese açık bir ntfy konusunu bilen herkes mesajlarını okuyabilir.

**İkinci kişiye haber ver (Telegram):** siz açmadıkça kapalıdır. Alarm seçtiğiniz süre içinde kapatılmazsa uygulama, alarmın metnini (saat, cihaz adı ve ne olduğu) ve telefonunuzun adını seçtiğiniz kişi ya da gruplara, sizin oluşturduğunuz ve size ait bir Telegram botu üzerinden gönderir; alarm kapatılınca bir mesaj daha gönderir. Açarsanız aynı bot elektrik kesintisi mesajlarını, günlük özeti ve haftalık raporu (cihaz adları, olaylar ve enerji rakamları) ve uygulamanın çalıştığını gösteren sabitlenmiş bir "bekçi" mesajını da iletir. Bot komutları (durum, alarmı üstlenme, cihaz açıp kapatma, sahne çalıştırma, evde/dışarıda) yalnızca seçtiğiniz sohbetlerden kabul eder; diğer sohbetler yok sayılır. Bot anahtarı ve seçilen sohbetler yalnızca cihazınızda saklanır. Bu mesajlar için Telegram'ın kendi gizlilik politikası geçerlidir.

**Konum ve hava durumu (isteğe bağlı):** gün doğumu/batımı ve dış sıcaklık kuralları bir konuma ihtiyaç duyar. Konumu siz yazarsınız ya da "Bu cihazın konumunu kullan"a dokunursunuz (yaklaşık konum izni; yalnızca dokunduğunuzda okunur). Android'in izin isteğinden önce uygulama, konumun neden gerektiğini ve ne için kullanıldığını anlatan kendi penceresini gösterir; reddedip yeri elle yazabilirsiniz. Yalnızca cihazınızda saklanır. Havayı öğrenmek için uygulama Open-Meteo'ya (`api.open-meteo.com`, hesap gerekmez) yalnızca kayıtlı konumu yaklaşık 100 m'ye yuvarlayarak gönderir: sıcaklık kuralınız varken yaklaşık 30 dakikada bir, bir de hava kartı (bekleme ekranı, TV ana ekranı) ya da sesli durum özeti gösterildiğinde. Konum reklam için kullanılmaz, satılmaz.

**Bölgeler (isteğe bağlı):** bir bölge oluşturup (haritada bir alan, ör. eviniz) bir otomasyonda kullanırsanız uygulama, Android'in izin isteğinden önce kendi penceresinde nedenini açıkladıktan sonra "her zaman" kesin konum izni (arka planda konum) ister. Android'in bölge izlemesi (Google Play hizmetleri) bölgelerinize girip çıktığınızda, uygulama kapalıyken de uygulamaya haber verir; uygulama yolunuzu izlemez ve kaydetmez. Haritadaki "Şu anki konumum" düğmesi de aynı şekilde sorar. Bölgeler ve konumunuz yalnızca cihazınızda kalır, bize hiç gönderilmez. Haritayı çizmek için uygulama baktığınız alanın harita karolarını OpenStreetMap'ten (`tile.openstreetmap.org`) indirir; aradığınız yer adları Open-Meteo'nun yer aramasına (`geocoding-api.open-meteo.com`) gönderilir. Bölgeleri silebilir ya da izni dilediğiniz zaman geri alabilirsiniz.

**Kritik alarmda telefonla arama (isteğe bağlı):** "Kritik alarmda ara" bölümünde bir kişiye telefon numarası girerseniz, kritik alarm kapatılmadığında uygulama bu telefonun kendi hattından o numarayı arar (telefon araması izni). Numara yalnızca cihazınızda saklanır. Arama, her normal arama gibi operatörünüz üzerinden yapılır; başka hiçbir şey gönderilmez.

**Sensör değerleri:** eWeLink sensörlerinizin değerleri (sıcaklık, nem, ışık, kapı, hareket, su kaçağı, pil) diğer cihaz durumları gibi kendi eWeLink hesabınızdan gelir. Uygulama grafik çizmek ve kurallarınızı değerlendirmek için geçmişlerini tutar; bunlar yalnızca cihazınızda saklanır ve hiçbir yere gönderilmez.

**Şarjı elektrik algılayıcısı olarak kullanma (isteğe bağlı):** uygulama bu telefonun ya da tabletin şarj olup olmadığını yalnızca cihazda okur.

**Anahtarları telefondan girme (TV):** TV'de "Telefondan gir", TV'nin ev ağınızda kendisinin sunduğu bir sayfayı açan QR kodu gösterir. Oraya yazdıklarınız telefonunuzun tarayıcısında QR koddaki tek seferlik anahtarla şifrelenir ve doğrudan TV'ye gider; ev ağınızdan çıkmaz.

**Sesli komut (isteğe bağlı):** mikrofona dokunduğunuzda konuşma, cihazınızın yerleşik konuşma tanıma servisiyle (ör. Android'de Google'ınki) tanınır; uygulamaya yalnızca tanınan metin gelir ve cihazda işlenir. Sesli yanıtlar cihazın metin okuma özelliğiyle verilir.

**Yedekleme:** Uygulama verileri Android bulut yedeğine ve cihaz aktarımına dahil edilmez.

**Verilerinizi silme:** Ayarlar'dan çıkış yapabilir, geçmişi temizleyebilir veya uygulamayı kaldırabilirsiniz; tüm veriler cihazdan silinir. Erişimi dilediğiniz zaman eWeLink geliştirici hesabınızdan ya da Tuya Cloud projenizi silerek / uygulama hesabınızın projeyle bağlantısını kaldırarak da iptal edebilirsiniz.

**Sorun bildirimi:** "Sorun bildir" (Ayarlar'da ya da çökmeden sonra açılan pencerede) kendi e-posta uygulamanızı hazır bir metinle açar: uygulama sürümü, cihaz modeli ve Android sürümü, bağlantı durumu, cihaz ve kural sayısı, temel ayarlar ve son çökme kayıtları. Şifre, anahtar, oturum bilgisi ya da konum içermez. Metni okuyup düzenleyebilirsiniz; siz Gönder'e basmadıkça hiçbir şey gitmez. Yalnızca size yanıt vermek ve hatayı düzeltmek için kullanılır.

**Bu web sitesi:** switchguard.macerce.workers.dev Cloudflare'de barındırılır. Ziyaretleri saymak için site sayfayı, tarayıcı türünü ve ülkeyi kaydeder; IP adresi yalnızca ziyaretleri ayırmak için özetlenmiş (hash) olarak kullanılır, saklanmaz. Çerez, reklam ya da üçüncü taraf izleyici yoktur.

**Yurt dışına aktarım:** uygulamanın sizin isteğinizle iletişim kurduğu servisler (Open-Meteo, eWeLink/CoolKit, Tuya, Telegram, OpenStreetMap, bu site için Cloudflare, e-posta için Google) verileri Türkiye ve AB dışında da işleyebilir. Bu yalnızca seçtiğiniz özelliği sunmak için olur ve KVKK m. 9 ile GDPR kapsamında o özelliği açarken verdiğiniz açık rızaya dayanır.

**Haklarınız (KVKK m. 11 ve GDPR):** hakkınızda veri işlenip işlenmediğini öğrenme, kopyasını isteme, düzeltilmesini ya da silinmesini isteme, işlemeye itiraz etme, rızanızı istediğiniz zaman geri alma (özelliği kapatarak, Android iznini geri alarak ya da bölgelerinizi silerek) ve Kişisel Verileri Koruma Kurumu'na ya da bulunduğunuz ülkenin veri koruma otoritesine şikâyet etme hakkınız vardır. Verilerin neredeyse tamamı yalnızca cihazınızda olduğu için onları yukarıda anlatıldığı gibi kendiniz silebilirsiniz; bize gönderdiğiniz sorun bildirimleri için switchguardapp@gmail.com adresine yazın, en geç 30 gün içinde yanıt veririz.

**Değişiklikler:** bu politika değişirse en üstteki tarih değişir; yeni sürüm burada yayımlanır, uygulamadan ve Google Play'den bağlantı verilir.

**Çocuklar:** Uygulama çocuklara yönelik değildir.

**İletişim:** switchguardapp@gmail.com
