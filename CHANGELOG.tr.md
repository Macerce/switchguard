# Sürüm geçmişi

[English](CHANGELOG.md)

En yeni sürüm en üsttedir. Sürüm numaraları: **büyük.orta.küçük**; küçük numara düzeltme, orta numara yeni özellik demektir.

---

## 2.88.0 — 2026-12-24
**Yeni**
- Bir cihazda döngü ya da otomasyon çalışıyorsa elle açıp kapatmadan önce sorulur ve neyin çalıştığı yazılır. Uygulama, alan ve gruplar, bekleme ekranı, TV, QR kodları ve sesli/yazılı komutlarda geçerlidir. Varsayılan açık; cihaz ayrıntılarından cihaz başına kapatılır.
- Cihaz ayrıntıları → "Toplu işlemlerden koru": cihazda döngü ya da otomasyon çalışırken grup, alan, sahne ve "hepsi" komutları ona dokunmaz. Atlanan cihazlar geçmişe yazılır. Varsayılan kapalı.

## 2.87.3 — 2026-12-23
**İyileştirildi**
- Akıllı kilit desteğinin (2.87.1–2.87.2) Google Play ve GitHub'daki ilk sürümü; 2.86.2'deki daha açık konum açıklamasını da içerir. Gizlilik politikası artık kilit verilerinin, fotoğrafların ve şifrelerin nasıl işlendiğini anlatıyor.
- Web sitesi ve gizlilik politikası bağlantıları yeni siteyi (switchguardapp.com) açıyor. Yeni QR kodları yeni adresi kullanır; basılmış eski kodlar çalışmaya devam eder.
- Başlıklarda Türkçe büyük harfler doğru yazılıyor ("CİHAZ", "ÇEVRİMDIŞI").

## 2.87.2 — 2026-12-18
**Yeni**
- Kameralı ve görüntülü Tuya kapı kilitlerinde (`videolock` ve kameralı kilitler, HLS) canlı kamera izleme, ses açma/kapatma, tam ekran, 90° döndürme ve tek dokunuşla canlı akıştan kare alma.
- Ayrı fotoğraf DP'si olmayan görüntülü kilitlerde (`SmartLock_Wbrl`) "Anlık fotoğraf çek" düğmesi canlı akıştan otomatik güncel kare alır; buluttan yan gelen fotoğraflar (`angle`) otomatik düzeltilir ve istenirse elle de döndürülebilir.

**Düzeltildi**
- `videolock` kilitlerde (`SmartLock_Wbrl`) uzaktan kilitleme artık yok sayılan `manual_lock` DP'si yerine Smart Lock bilet + kapı kontrolü akışıyla çalışıyor (diğer modellerde DP komutuna yedekleniyor) ve açma/kilitleme sonrası durum yenilemesi 10 saniyeye kadar takip ediliyor.
- Kapı geçmişi sorgu imzalama sıralaması düzeltildi ve dinamik şifre desteklemeyen modellerdeki `2009` yanıtının yanlış "anahtar hatalı" uyarısı vermesi giderildi.

## 2.87.1 — 2026-12-18
**Yeni**
- Tuya akıllı kapı kilitleri tam destekli: başka bir hesaptan ev paylaşımıyla gelen kilitler de listeleniyor. Cihaz sayfasında kilit durumu, kapı açık/kapalı, pil, uyku durumu ve son açılış yöntemi görünüyor.
- Kilidi uzaktan açma (onay penceresiyle) ve kilitleme. Kapıdan uzaktan açma talebi gelince geri sayımlı şerit ve bildirim çıkıyor.
- Kameralı kilitlerde anlık fotoğraf çekme, şifreli fotoğrafı çözüp gösterme, büyütme, kaydetme ve paylaşma.
- Kapı geçmişi (parmak izi, şifre, kart, yüz, uygulama...), kilit ayarları (otomatik kilit, ses, zil sesi, fotoğraf modu, uyku...) ve şifreler (5 dakikalık dinamik şifre, süreli misafir şifresi). Her düğme ve ayar yalnız o kilitte varsa görünür; özellikler kilitten okunur, "Özellikleri yeniden tara" ile tazelenir.
- Kilit alarmları: zorla açma, zorlama, darbe, hatalı denemeler kritik (cihaz izleniyorsa alarm çalar); zil, kapı açık kaldı, düşük pil bildirim olarak gelir. Kilidin hafızasında kalan eski alarm açılışta yeniden çalmaz.

## 2.86.2 — 2026-12-21
**Düzeltildi**
- Konum izni açıklaması artık her kullanım için (gün doğumu/batımı ve hava, bölge otomasyonları, bölge haritası) hangi verinin toplandığını, ne için kullanıldığını, ne zaman toplandığını ve kiminle paylaşıldığını açıkça yazıyor; Android izin sormadan önce konumun amacı net görünüyor.

## 2.86.1 — 2026-12-17
**Yeni**
- Sesli ve yazılı komutlar zincirleme, şartlı ve olaya bağlı cümleleri anlıyor: "ışığı 5 dakika sonra aç, sonra 20 dakika sonra kapat", "saat 18:30'da bahçeyi aç", "pompa açıksa salonu aç", "kapı açılınca koridoru aç", "salon 2 saat açık kalınca kapat", "her gün saat 7'de kombiyi aç", "gün batınca bahçeyi aç". Olaya bağlı olanlar Otomasyon sekmesine kural olarak eklenir; bekleyenler "zamanlayıcıları iptal et" ile durdurulur.
- Yeni şablon "Güç uyarı ışığı": bir cihazın gücü eşiği aşınca ya da altına inince alarm çalar ve seçilen ışık yanıp söner; açık/kapalı süreleri, kaç kez yanıp söneceği ve güç normale dönünce durması ayarlanır.

**Değişti**
- Cihazlar ekranında her kart (çok kanallı röle kartları dahil) basılı tutulup sürüklenerek taşınabilir, başka bir alana da bırakılabilir. Kart taşınmadan bırakılınca ne yapılacağı ekranda yazar.
- Bekleme ekranı Cihazlar ekranıyla aynı ferah, cam görünümlü tasarıma geçti.
- Kapı, kilit, garaj ve panjur ekleme penceresi tam ekran, numaralı adımlarla yenilendi: her adımda ne seçileceği yazıyor, eksik bir şey varsa Kaydet'in üstünde söyleniyor.
- 3D yazıcı desteği ve evin 3B görünümü kaldırıldı (kat planı üstten görünümle sürüyor).
- Konum izni pencereleri: arka planda konum kullanımı (bölge otomasyonları, uygulama kapalıyken de) en üstte, kalın ve vurgulu bir kutuda gösterilir.

## 2.86.0 — 2026-12-17
**Yeni — yenilenen görünüm**
- Tüm ekranlar yeni ve daha yumuşak bir tasarımla geldi: cam görünümlü kartlar, hafif renk geçişleri, yüzen alt çubuk ve daha akıcı geçişler; koyu ve açık temada. Yeni uygulama simgesi.

**Kaldırıldı**
- Güvenlik kameraları (canlı izleme, çoklu izleme, kayıttan izleme, Synology) uygulamadan kaldırıldı. Anahtarlar, sensörler, otomasyonlar, mekanlar ve diğer her şey eskisi gibi çalışır.

## 2.85.2 — 2026-12-16
**Değişti**
- Konum izni penceresi, hangi özellik isterse istesin, SwitchGuard'ın konumu kullandığı tüm yerleri (güneş ve sıcaklık kuralları, arka planda bölge otomasyonları, harita) birlikte gösterir.

## 2.85.1 — 2026-12-16
**Yeni**
- Kameralar ağı takip eder: ev Wi-Fi'ındayken yerel adresten bağlanır, Wi-Fi kopunca kendiliğinden uzak adresten yeniden bağlanır. Synology için adres olarak NAS'ın yerel IP'sini, uzak adres olarak QuickConnect kimliğinizi yazın.

- Synology QuickConnect: ilk QuickConnect yanıtındaki aktarma adresi doğrudan denenir (daha hızlı); NAS'a ulaşılamazsa yanıltıcı akış hatası yerine gerçek neden gösterilir.

**Düzeltildi**
- Kamera ekleme/düzenleme pencereleri (Kayıt cihazı NVR/DVR dahil) klavye açıkken yazarken artık yukarı aşağı titremiyor.

## 2.85.0 — 2026-12-15
**Yeni — Synology QuickConnect**
- NAS IP adresi yerine QuickConnect kimliğinizi yazabilirsiniz. Ev ağında canlı görüntü tam video; evden uzaktayken Synology'nin aktarma sunucusu üzerinden (DS cam uygulamasının kullandığı yol) daha hafif MJPEG video gelir, kayıtlar normal oynar.
- Her yerden tam kaliteli canlı görüntü için kamera penceresinde Tailscale anlatılıyor (NAS'a ve telefona kurup NAS'ın 100.x.x.x adresini yazın).

## 2.84.0 — 2026-12-15
**Yeni — Synology Surveillance Station**
- Synology NAS'taki kameralar eklenebilir: "Synology Surveillance Station" seçin, NAS adresini ve DSM hesabınızı yazın. Kayıt cihazı (NVR/DVR) seçeneği Surveillance Station'daki tüm kameraları adlarıyla, kendi klasörüne ekler.
- Canlı görüntü NAS'ın paylaştığı akışla açılır; dış adresle uzaktan da çalışır.
- Kayıttan izleme: NAS'taki kayıtlar zaman çizelgesinde görünür ve art arda oynar.
- Cihazlar sayfasındaki Kameralar kartı üste ya da en alta taşınabilir (kartın ⋮ menüsü).

## 2.83.0 — 2026-12-15
**Yeni — kamera çoklu izleme ve kayıttan izleme**
- Çoklu izleme: kameralar 1, 4, 9 ya da 16 bölmede; sonraki sayfa için kaydırın. Seçmek için görüntüye dokunun (ses, fotoğraf ve kayıttan izleme onun için), büyütmek için çift dokunun.
- Telefonu yan çevirince tam ekran (canlı, çoklu izleme ve kayıttan izleme); denetimler dokununca çıkar.
- Kameranın hafıza kartından ya da DVR/NVR'dan kayıttan izleme: Hikvision, Dahua, Uniview ve ONVIF Profile G kayıt cihazları. Gün seçimi, kayıtlı kısımları gösteren sürüklenebilir zaman çizelgesi (Hikvision, Dahua), 30 sn geri/ileri, duraklatma ve fotoğraf.
- NAS ve diğer kayıt cihazları: kamera ayarlarına saat yer tutuculu kayıt adresi yazılır.
- Cihazlar ekranı: önizlemeli Kameralar kutucuğu, Çoklu izleme ve Ekle: tek kamera ya da kayıt cihazının (NVR/DVR) tüm kanalları tek seferde, kendi klasöründe.
- Kameralar sayfası klasörleri gösterir; klasör toplu izlenir, yeniden adlandırılır ya da silinir.

## 2.82.0 — 2026-12-13
**Değişti — sade Cihazlar ekranı**
- Üstte tek, sakin bir durum plakası: izleme durumu ve son güncelleme tek satırda, ev gücü büyük sayı, yanında cihaz sayıları. Güce dokununca Ev enerjisi açılır.
- Çevrimdışı cihaz plakanın hemen altında tek amber şerit; dokununca çevrimdışı cihazlar listelenir.
- Alanlar büyük kartlar yerine tek satırlık çipler (Tümü · Alan · Açık · Çevrimdışı · + Yeni alan). Alan seçilince o alanın cihazları, "Tümünü aç / kapat" ve ⋯ menüsü (cihaz seç, hariç tut, yeniden adlandır).
- Cihazlar liste satırı: simge, ad, durum ve aç/kapa düğmesi. Çok kanallı cihazda her kanal kendi satırında: numara, ad, durum, güç ve düğme.
- Mekânlar (kat planı), kameralar ve kapılar listenin sonunda tek kısayol satırında; ⋮ menüsünde de var.
- Küçük/büyük kart ayarı kalktı (her cihaz tek satır). Düzeni düzenle'de öncelik, sıra, gizleme ve alan duruyor.

## 2.81.1 — 2026-12-15
**Düzeltildi**
- Kamera canlı izleme: bazı kameralar (ör. Uniview) yayın zamanını standart dışı biçimde gönderdiğinde görüntü "IO_UNSPECIFIED" hatasıyla açılmıyordu, yalnız küçük resim geliyordu. Artık bu kameralarda da canlı görüntü açılır; tanınmayan zaman bilgisi canlı yayın sayılır.

## 2.81.0 — 2026-12-13
**Yeni**
- **Sensör sessizlik uyarısı**: çevrimiçi görünen ama seçilen süredir hiç yeni değer göndermeyen sensör için bir kez alarm ya da bildirim (varsayılan: sıcaklık/nem 2 saat, kapı/hareket/su 24 saat); veri yeniden gelince geçmişe yazılır. Cihaz sayfasında Sensör uyarıları altından ya da kurallardaki yeni "sensör verisi gelmeyince" tetikleyicisiyle kurulur.
- **Tek dokunuşla QR komutu okut**: uygulama simgesinde yeni kısayol ve Hızlı Ayarlar kutucuğu uygulama içi QR tarayıcısını açar.
- **Adım adım uzaktan erişim**: Shelly, Tasmota, ESPHome, Home Assistant ve kameralara dışarıdan ulaşma rehberi (Tailscale, port açmadan). Ayarlar → Yardım, "Ne nereden çalışır?" ve Cihaz ekle (LAN).

**Düzeltme**
- Türkçe yüzdelerde sabit ek kalktı ("%99'i" yerine "toplamdaki payı %99"); pil uyarısı da düzeltildi.

## 2.80.0 — 2026-12-13
**Yeni**
- **Kural provası**: kural düzenleyicisindeki deney şişesi düğmesi, seçilen saatte cihazların şu anki durumlarıyla kuralın ne yapacağını gösterir — hangi koşul geçiyor, her eylem ne zaman çalışır, aynı cihazı ters yönde değiştiren başka kurallar. Hiçbir komut gönderilmez.
- **Komut takibi**: gidemeyen otomasyon komutu geçmişte tek kayıt olarak kalır; her yeniden deneme ve sonuç aynı satırda güncellenir; bekleyen deneme geçmişten iptal edilebilir.
- **Enerji verisinin kaynağı**: cihaz enerji raporları (ekran, PDF, CSV) sayıların nereden geldiğini yazar — watt ölçümleri, cihazın kendi sayacı ya da ikisi — son eşitleme saati ve kapsama oranıyla; veri yokluğu sıfır tüketim sanılmaz.
- **Cihazlar**: çevrimdışı cihaz, son bağlantı saatiyle üstte gösterilir; güç değeri ana sayaçtan geliyorsa "Ana sayaç" diye yazılır.
- **Kural düzenleyicisi**: üstte sabit "EĞER … İSE …" özeti; satıra dokununca ilgili tetikleyici ya da eylem açılır.
- **Bekleme panosu**: "Yaklaşan" listesine sabit saatli kurallar ve ek tetikleyiciler de girer; koşulları o an değerlendirilecek kurallar "Planlandı" diye işaretlenir.

**Düzeltmeler**
- Otomasyon komutunun yeniden denemeleri ikinci hatadan sonra kesilmiyor (üçüncü deneme ve son uyarı geliyor; döngüler ve döngü koruması dahil). Daha yeni bir komut gittikten sonra eski komutun geç gelen sonucu onu yeniden kurmuyor.
- Kanal gücü "altında" kuralı, cihaz çevrimdışıyken elde kalan son ölçümle tetiklenmiyor; süre bağlantı dönünce baştan başlıyor.
- Saat aralığı ya da koşul yüzünden bekleyen, süresi dolmuş kural servisi 50 ms'de bir uyandırmıyor; aralığın açılmasını ya da durum değişimini bekliyor.
- Bekleme panosu: her kanal kartı cihazın toplamını değil kendi gücünü gösteriyor ve kanal numarasıyla başlıyor (uzun adlar ayırt ediliyor).
- Ev gücü Ev enerjisi, Cihazlar, bekleme panosu, TV ve özet konuşmasında aynı hesaplanıyor (ana sayaç varsa sayaç, yoksa prizler).
- SPM: gece yarısından hemen sonraki ilk eşitleme bugünün enerjisinin bir kısmını düne taşımıyor; gün ve aralık raporları aynı toplamı veriyor.
- Rapor kapsaması dönemi aşamıyor (ör. bir saatte 90 dakika); sayaç süresi yalnız son eşitlemeye kadar sayılıyor.
- İzlemeyi durdurmak önce soruyor, neyin duracağını açıklıyor ve etkin alarmda "Yalnız sesi sustur" seçeneği sunuyor (48 dp etiketli düğme).
- Yapay zekâ yardımı: kameralar (RTSP/ONVIF) desteklenmiyor diye değil, doğru tarifle anlatılıyor.

## 2.79.2 — 2026-12-13
**Düzeltme**
- **Elektrik gelince** satırları artık uygulamanın geri kalanıyla aynı görünüyor (uyarı kurallarındaki Açık / Kapalı / Son durum kapsülü, düzgün kart boşluğu).

## 2.79.0 — 2026-12-13
**Yeni**
- **Elektrik gelince**: cihaz sayfasından, elektrik kesilip geri geldiğinde her rölenin ne yapacağını seçebilirsiniz: **Açık**, **Kapalı** ya da **Son durum**. Bu, cihazın kendi ayarıdır; telefon kapalıyken de geçerlidir. Bu ayarı bildiren eWeLink cihazlarında (çok kanallılarda kanal kanal) ve `relay_status` kullanan Tuya cihazlarında görünür.

## 2.78.0 — 2026-12-12
**Yeni**
- **SPM enerjisi röle birimlerinin kendi kaydından, kanal kanal ve toplam**: her SPM-4Relay, 4 kanalının son 180 günlük günlük enerjisini kendisi tutuyor. Uygulama bu kaydı artık eWeLink uygulaması gibi anlık bağlantı üzerinden saatte bir istiyor. İlk çalışmada son 180 günü dolduruyor; günlük, haftalık, aylık ve yıllık raporları bu kayıttan hesaplıyor. Böylece raporlar uygulama arka plandayken canlı watt değerine bağlı kalmıyor. Cihaz sayfasında "Tümü" ya da tek bir kanal seçilebiliyor; PDF/CSV raporu da seçime göre çıkıyor. Tek SPM-Main'e bağlı 32 röle birimine (128 kanal) kadar çalışıyor: istekler zamana yayılıyor, yanıt gelmeyen kanallar yeniden isteniyor.

## 2.77.0 — 2026-12-12
**İyileştirme**
- **eWeLink enerji raporu cihazın kendi sayacından**: POWR316 gibi güç ölçerler harcadıkları enerjiyi kendileri sayıyor (aylık kWh sayacı, bulut kaydında duruyor). Uygulama bu sayacı artık saatte bir (cihaz başına tek istek) ve her anlık ya da yerel ağ iletisinde okuyor; günlük, haftalık, aylık ve yıllık rapor buna dayanıyor. Şimdiye kadar rapor watt × süre ile hesaplanıyordu ve arka planda (canlı güç istenmezken) son değer uzun süre geçerli sayılabiliyordu; rapor fazla ya da eksik çıkabiliyordu. Önceki dönemler yine watt ölçümlerinden hesaplanır.

## 2.76.0 — 2026-12-12
**İyileştirme**
- **eWeLink canlı güç, eWeLink uygulamasının yöntemiyle**: canlı güç isteği artık ayrı bir bulut isteğiyle değil, açık olan anlık bağlantı üzerinden gidiyor. eWeLink uygulaması gibi 50 saniyede bir, 60 saniyelik pencereyle gönderiliyor, böylece eWeLink istek sınırına sayılmıyor. Cihaz bir saniye içinde yanıt veriyor, sonra her değişimi kendisi bildiriyor. Biçimi henüz bilinmeyen modellere ilk istek eski yolla gidiyor. Aynı Wi-Fi'deyken ölçüm yerel ağdan doğrudan cihazdan da gelmeye devam ediyor (POWR316: yük değişirken yaklaşık 2 saniyede bir).

## 2.75.0 — 2026-12-11
**Düzeltme**
- **eWeLink güç değerleri artık donmuyor**: eWeLink bulutu canlı gücü (POWR3/POWR316, S40, SPM, DUALR3…) yalnızca istenince gönderiyor. Uygulama şimdiye kadar yalnız kanal gücü kuralları için ve cihaz sayfası açıkken istiyordu; bu yüzden "güç üstüne çıktı / altına indi" kuralları, güç koşulları, cihaz listesi ve ana ekran widget'ları eski değerde kalabiliyordu (POWR316 ile denendi: beslediği sunucu 5 W'tan 79 W'a çıktı, liste 6 W'ta kaldı). Artık gücü okuyan her kural, widget'ta gösterilen cihazlar (eWeLink istek sınırı için yalnız telefon ekranı açıkken) ve cihaz listesi ekrandayken güç isteniyor; widget 3 dakikadan eski değeri donmuş göstermek yerine gizliyor; son değişiklik widget'ın 15 saniyelik yenileme sınırına denk gelince widget eski watt'ta kalmıyor (yük bitince 69 W'ta kalıyordu). "Güç verisi alınamıyor" uyarısı artık bütün güç kurallarını kapsıyor.

**Yeni**
- **İstenen tarih aralığı için enerji raporu**: Rapor al › Tarih aralığı seç… ile seçtiğin günlerin PDF ya da CSV raporu alınıyor (tek gün saat saat, daha uzun aralık gün gün); yalnız gün, ay ya da yıl değil.

## 2.74.0 — 2026-12-11
**Yeni**
- **Toplu komutlarda hariç tutma** (sohbet, sesli komut, Telegram): "salon hariç tüm ışıkları kapat" ya da "all lights except kitchen" eşleşen bütün cihazları, adı geçen dışında kapatır. "Her şeyi" komutları yine onay ister ve hariç tutma almaz.

**İyileştirmeler**
- **Daha az bellek** (Google Play bellek kuralları): kamera görüntüleri tam çözünürlük yerine gösterildiği boyutta çözülür (küçük kutucuk en çok 640 px, tam ekran 1920 px); uygulama arka plandayken kamera kutucukları ve görüntü akışları kare çekmez; harita karo önbelleği boyutla sınırlı ve uygulama gizlenince boşaltılır, böylece izleme servisi daha az bellek tutar.

## 2.73.3 — 2026-12-09
**Düzeltme**
- **Home Assistant**: "Cihaz ekle (yerel ağ)" üzerinden Home Assistant varlığı eklerken Kaydet düğmesi hep pasif kalıyor, varlık eklenemiyordu. Gizli adres alanı (sunucu adresi) IP gibi denetleniyordu; artık yalnız alan görünürken denetleniyor.

## 2.73.2 — 2026-12-07
**Düzeltme**
- **Google Play'de cihaz uyumluluğu**: QR tarayıcının yalnız dikey ekranı ve yerel ağın Wi-Fi izinleri dikey ekranı ve Wi-Fi donanımını zorunlu kılmıştı; Android TV kutuları, yalnız Ethernet'li cihazlar ve araçlar uygulamayı kuramıyordu. İkisi yeniden isteğe bağlı, OpenGL ES 3.0 artık bildirilmiyor (desteklemeyen cihazda kat planı 3B yerine düz izometrik çizilir); Play paketi x86/x86_64'ü de yeniden içeriyor (Chromebook'lar).
- Ayarlar › Gizlilik politikası SwitchGuard web sitesindeki politikayı açar (Google Play'deki adresle aynı; artık kameraları ve QR komutlarını da kapsıyor).
- ONVIF kamera araması Wi-Fi donanımı olmayan cihazlarda çökmüyor.

## 2.73.1 — 2026-12-06
**Düzeltme**
- **QR okutma çökmesi**: "QR komutu okut"a dokununca uygulama kapanıyordu; tarayıcı artık açılıyor (açılamazsa çökmek yerine uyarı gösterir).

## 2.73.0 — 2026-12-06
**Yeni**
- **QR komutları** (Ayarlar › QR komutları): bir işi QR koda çevirip gereken yere yapıştırın — cihazı ya da kanalı aç/kapat/tersine çevir, dimmer parlaklığı, sahne çalıştır, otomasyonu şimdi çalıştır/etkinleştir/kapat, döngü başlat/durdur, kilit ya da kapı aç, panjur/garaj aç/kapat/konum/durdur, Evdeyim/Dışarıdayım. Telefonun kamerasıyla ya da uygulama içi tarayıcıyla okutun. Bu telefonda oluşturulan kodlar hemen çalışır; başka yerde oluşturulanlar (ve kapı kilidi açmak gibi kritik işler) önce sorar. Kodu yazdırılabilir resim olarak paylaşın.

## 2.72.0 — 2026-12-05
**İyileştirme**
- **Her döngü çalışması geçmişte tek satır**: Geçmiş artık döngünün yaptığı her röle aç/kapasını ayrı yazmıyor. Her çalışma, sürerken güncellenen tek bir satır — ör. "Döngü “Havuz” bitti · 14:09–14:40 · 24 aç/kapa". Gidemeyen komutlar yine yazılır.
- **SPM-4Relay yerel ağdan (deneme)**: komutlar önce yerel ağdan (röle biriminin kendi adresi, sonra SPM-Main) denenir, olmazsa buluta gider.

## 2.71.1 — 2026-12-05
**Düzeltildi**
- **SPM-4Relay kartlarında durum**: eWeLink bulutu SPM rölelerine giden komutlara röle çalıştığı hâlde 4002 hatası döndürüyor ve değişikliği geri bildirmiyor. Artık 4002'den sonra rölenin durumu okunuyor; röle değiştiyse komut başarılı sayılıyor ve yeni durum karta hemen yansıyor (önceden kartlar değişmiyordu, döngü ve kurallar zaten çalışmış komutu yeniden deniyordu).

## 2.71.0 — 2026-12-05
**Yeni**
- **Döngüde gecikme (delay)**: döngünün Gelişmiş ayarlarında "Gecikme" (düğmelerle 1–10 sn, değere dokunup daha uzun yazılabilir). Geçişte önce açılacak röle açılır, kapanacaklar bu süre sonra kapanır — ör. 2. motor açılır, 5 sn sonra 1. motor kapanır.

**Düzeltildi**
- **Döngü geçişleri**: gecikme yokken artık hep önce kapanır, sonra açılır. Döngü başa dönerken (3. röle → 1. röle) 1. röle, 3. röle kapanmadan açılıyordu.

## 2.70.2 — 2026-12-05
**Düzeltildi**
- **Döngü geri sayımı kanal kanal**: ayrı kanal kartlarında (SPM-4Relay …) her kanal kendi süresini gösterir — sırayla yanan döngüde o kanalın sırasının gelmesine kalan süre; döngüde olmayan kanalda süre yazmaz (önceden cihazın bütün kanalları aynı süreyi gösteriyordu).

## 2.70.1 — 2026-12-04
**Düzeltme**
- Adsız ayrı kanal kartlarının etiketi dil değişince yeniden başlatmadan güncellenir (GitHub derlemesini durduran lint hatası giderildi).

## 2.70.0 — 2026-12-04
**Yeni**
- **Kanalları ayrı kart olarak göster**: çok kanallı bir cihazın (SPM-4Relay, 4CH, DualR3 …) sayfasındaki anahtarla her kanal ana ekranda kendi kartına çıkar: kendi adı, güç düğmesi ve (ölçülüyorsa) watt'ı. Karta dokununca cihaz sayfası açılır; düzenleme kipinde cihaz yine tek kart görünür.
- **Kanaldan kanala tetikleme**: kural ve "Bağlı cihaz" ekranlarındaki kanal seçici kanal adlarını gösterir ("1 · Havuz motoru 1"); aynı cihazın bir kanalı diğerini açıp kapatabilir. Zamanlayıcı, sohbet ve "neler kontrol ediyor" listeleri de kanal adlarını kullanır.

**İyileştirme**
- **Simge tahmini**: addaki son kelimeye öncelik verilir; "Havuz aydınlatma" ışık, "Havuz motoru" su simgesiyle görünür.

## 2.69.1 — 2026-12-04
**İyileştirme**
- **Test edilen cihazlar**: SONOFF SPM-Main + SPM-4Relay listeye eklendi (ana birim ve bağlı röle birimleri, 4 kanal aç/kapa, kanal başına gerilim/güç, kanal adları). Havuz motorları ve aydınlatmanın zamanlı çalıştırılması testi sürüyor.

## 2.69.0 — 2026-12-04
**Yeni**
- **Sonoff SPM (SPM-Main + SPM-4Relay)**: SPM-Main artık açılıp kapanan bir anahtar gibi değil, ana birim olarak görünür (yönlendirici simgesi, güç düğmesi yok, kartında "n alt cihaz"). Sayfasında bağlı röle birimleri listelenir (en çok 32); röle biriminin sayfasında da bağlı olduğu ana birim ve onun çevrimiçi durumu görünür. Ana birim için yalnız çevrimdışı/çevrimiçi uyarısı seçilir. Ana ekranda ince tam satır şerit olarak durur.
- **Kanal adları**: çok kanallı cihazlarda (SPM-4Relay, 4CH, DualR3 …) cihaz sayfasından her kanala ad verilebilir (ör. "Havuz motoru 1", "Havuz aydınlatma"). Ad; kanal düğmelerinde, kurallarda, sahnelerde, gruplarda, döngülerde, widget'larda, olay geçmişinde ve günlük özette kullanılır, yedeğe girer. Ad verilmemiş kanal, varsa eWeLink uygulamasındaki adıyla gösterilir.

**İyileştirme**
- **Ana ekranda boşluksuz dizilim**: geniş bir kartın önünde tek kalan yarım kart, yanına bir sonraki yarım kart gelecek şekilde dizilir (düzenleme kipinde sıra değişmez).

**Düzeltme**
- **SPM-4Relay kanal gücü**: canlı ölçüm yalnız 1. kanal için geliyordu; artık açık kanalların her biri ayrı ayrı istenir, tüm kanalların gücü güncellenir (kanal gücü düşük tetikleyicisi dahil).

## 2.68.0 — 2026-12-04
**Yeni**
- **Test edilen cihazlar**: Ayarlar → Yardım ve hakkında → Test edilen cihazlar, gerçek bir kurulumda çalıştığı doğrulanan modelleri ve her birinde hangi özelliklerin test edildiğini gösterir: SONOFF POWR316, SONOFF MINIR4, SONOFF BASICR2 (eWeLink) ve Bilicra Join priz (Tuya / Smart Life). Testler devam ediyor; yeni modeller eklenecek.

## 2.67.0 — 2026-12-04
**İyileştirme**
- **Cihaz ve alan sayfaları alt sayfa olarak açılır**: Cihazlar ekranında bir cihaz ya da alan kartına dokununca sayfası aşağıdan akıcı biçimde kayarak gelir, arkadaki liste kararır ve bulanıklaşır (bulanıklık Android 12+). Tutamaktan ya da sayfanın en üstünden aşağı çekerek, dışarıya dokunarak, kapat düğmesiyle veya Geri ile kapanır. Alanın içinden açılan cihaz, alan sayfasının üstüne kayar. İki bölmeli tablet düzeni ve TV değişmedi.

## 2.66.1 — 2026-12-04
**Düzeltme**
- **Sonoff POWR316 / POWR320D canlı güç**: uygulama bu sayaçlardan canlı ölçümü kabul etmedikleri bir biçimde istiyordu; cihaz sayfasındaki watt donuk kalabiliyordu. Artık sayfa açıkken canlı güç güncellenir.

## 2.66.0 — 2026-12-04
**Yeni: Neyi nereden kullanırım? (yerel / internet)**
- Her cihazın sayfasında **"Nereden çalışır"** kartı: cihaz **yalnız ev ağında** mı, **internetten her yerden** mi, yoksa **evde yerel, dışarıda internetten** mi çalışıyor; evde, dışarıdayken ve internet kesilince çalışıp çalışmadığı tik/çarpı ile gösterilir.
- **"Neyi nereden kullanırım?"** rehberi (Ayarlar ve cihaz sayfası): marka marka evde/dışarıda durumu, kuralların telefonda çalıştığı ve dışarıdan yerel cihazlara erişim yolları (evdeki telefon + Telegram, Home Assistant dış adresi, Tailscale).
- Telefon evde değilken yerel cihazların hepsi görünmüyorsa Cihazlar ekranında açıklama çıkar ("telefon evde değilse normaldir").
- Kural düzenleyicide, kuralda yalnız ev ağında çalışan cihaz varsa "bu kural telefon ev Wi-Fi'sindeyken çalışır" notu.

**Yeni: Kurallar**
- **Eğilim tetikleyicisi**: "sensör değeri hızla yükselince / düşünce" — son 30 dakikada saatte en az belirlenen kadar değişince bir kez tetiklenir (ör. dondurucu saatte 3 °C ısınıyor: kapı açık kalmış).
- **Geçmiş koşulu**: sensörün son 1–72 saatteki **ortalaması, en düşüğü ya da en yükseği** eşiğin üstünde/altında (ör. son 24 saatte nem ortalaması %70'in üstündeyse nem alıcıyı aç).
- **Home Assistant düğmeleri**: HA'daki düğme / kapı zili olay varlıkları (`event.*`) eklenebilir; "Düğmeye basılınca" tetikleyicisi tek/çift/üçlü/uzun basışla çalışır.

**Yeni: Cihazlar**
- **Duman, gaz ve karbonmonoksit dedektörleri** (Tuya duman/gaz/metan/CO/çoklu dedektörler, Home Assistant smoke/gas/carbon_monoxide sensörleri). Böyle bir cihaz ilk görüldüğünde **alarm uyarısı kendiliğinden kurulur** ve sessiz saatlerde de çalar.
- **Kesici / sayaç arıza uyarısı**: Tuya kesicilerin arıza bildirimi (kısa devre, kaçak akım, aşırı güç) "Arıza var" olarak gelir; alarm kendiliğinden kurulur.
- **Üç fazlı Tuya sayaç ve kesiciler**: faz başına gelen gerilim/akım/güç verisi okunur; toplam güç gösterilir.
- **Eski Tuya cihazlar (device22)** artık yerel ağdan okunabiliyor; önceden "desteklenmiyor" deniyordu.

**İyileştirme**
- **Yazılım güncellemesi sırasında sahte "çevrimdışı" alarmı yok**: Shelly güncellemeye başladığını bildirince cihaz yeniden başlarken en çok 10 dakika beklenir; zamanında dönerse alarm çalmaz.

## 2.65.0 — 2026-12-03
**Yeni: Fiziksel düğmeyle kural başlatma (Shelly)**
- Yeni tetikleyici **"Düğmeye basılınca"**: Shelly Plus, Pro, Gen3 ve Gen4 cihazların girişine bağlı duvar düğmesine **tek, çift, üçlü ya da uzun** basış bir kuralı başlatır. Örnek: çift basınca "tüm ev kapalı" sahnesi, uzun basınca kritik alarm (panik düğmesi). Birden çok girişli cihazlarda giriş seçilir. Girişin Shelly'de düğme (button) kipinde olması gerekir.
- **Shelly i4** (Plus i4, i4 Gen4) gibi yalnızca girişi olan cihazlar artık eklenebilir; düğme olayları için kullanılır.
- Shelly Gen2+ cihazlara **yerel WebSocket** bağlantısı açılır: basışlar ve aç/kapa değişiklikleri anında gelir (5 saniyelik yoklamayı beklemez). Şifreli cihazlarda kayıtlı şifre kullanılır; bağlantı koparsa kendiliğinden yeniden kurulur.
- Art arda iki basış ikisi de çalışır (kurallar arasındaki 10 saniyelik tekrar sınırı düğmeye uygulanmaz).

**Düzeltme**
- **Adı değiştirilmiş Shelly'ler ağda bulunamıyordu**: Shelly 2.0 yazılımından beri cihazın ağ adı kullanıcının verdiği ad olabiliyor ("Salon"); SwitchGuard yalnız adı "shelly" ile başlayanları arıyordu. Artık Gen2+ cihazların kendi `_shelly._tcp` duyurusu da aranıyor, ad ne olursa olsun bulunuyor.

## 2.64.0 — 2026-12-02
**Yeni: Mekanlar, kat planı ve 3B ev görünümü**
- **Mekanlar** (Ev, İş yeri, Diğer): her mekânın kendi kat planı vardır, alanlar (odalar) onun içinde durur. İstenirse örnek planla başlanır: ev (salon, mutfak, koridor, yatak ve çocuk odası, banyo, garaj, bahçe, kapı önü) ya da iş yeri (üretim hattı, depo, ofis, koridor, WC, otopark, kapı önü, çevre).
- **Plan düzenleyici**: odaları sürükleyerek taşıyın, köşelerinden boyutlandırın (yarım metrelik ızgara), zemin türünü seçin (oda, fayans, koridor, beton, bahçe, taş zemin), duvara dokunarak kapı ekleyin, cihazları plana yerleştirin. Cihazı bir odaya koymak onu o alana da atar.
- **Gerçek 3B görünüm** (Filament motoru: güneş ışığı, yumuşak gölgeler, ortam gölgelemesi): kesit ev maketi, odanın türüne göre sade mobilya (yatak, kanepe, mutfak tezgâhı, küvet, araç, ağaç, raf, üretim bandı); ışığı yanan odada sıcak oda ışığı yanar, kapı/su alarmı olan oda kırmızı çerçevelenir, cihazlar canlı durumlarıyla (açık, kapalı, sıcaklık, watt) görünür. Cihaza dokunmak aç/kapa yapar. Tek parmak döndürür, iki parmak kaydırır ve yakınlaştırır.
- **Alana yakınlaşma**: bir alana dokununca kamera ona uçar, diğer alanlar kararır ve seçili alan belirginleşir; yeniden dokununca alanın sayfası açılır.
- **Bekleme ekranında ev planı**: her mekân bekleme ekranına widget olarak gelir. Alana dokununca yakınlaşır; yeniden dokununca uygulama o alanın yerinden büyüyerek, mekânın o alanına odaklanmış olarak açılır.

**Yeni: Kameralar**
- Görüntüsünü **RTSP ya da ONVIF** ile veren kameralar: ağda **ONVIF araması**, Hikvision/HiLook/Annke, Dahua/Amcrest/Lorex, Reolink, Axis, Uniview, Hanwha Wisenet, TP-Link Tapo/VIGI, Foscam, EZVIZ (yerel RTSP) şablonları, NVR/DVR kanalı ve elle RTSP adresi. Yalnız kendi bulut uygulamasıyla çalışan kameralar desteklenmez.
- Canlı izleme (yüksek/düşük kalite, ses, fotoğraf kaydı), ONVIF **PTZ** (yön ve yakınlaştırma), kamera ızgarası (anlık görüntü ya da canlı).
- **Uzaktan izleme**: dış adres (DDNS + port yönlendirme ya da Tailscale/VPN) tanımlanırsa yerel adrese ulaşılamayınca o kullanılır; ekranda "Yerel / Uzaktan" yazar.
- Kameralar plana ve alanlara yerleştirilir; alan sayfasında o alanın kameraları görünür.

**Yeni: Kapı kilidi, garaj kapısı, bahçe kapısı ve panjur**
- Var olan herhangi bir röle (eWeLink, Tuya, Shelly, Home Assistant ...) **kapı kilidi**, **garaj kapısı**, **bahçe kapısı / bariyer** ya da **panjur / perde** olarak tanımlanır.
- Kilit ve kapılar: darbe (röle açılır, ayarlanan süre sonra kapanır; ya da cihazın kendi inching'i), tek düğmeli kumanda ya da ayrı aç/kapat röleleri, kapı sensörüyle açık/kapalı durumu, çalıştırmadan önce onay.
- Panjur: yukarı ve aşağı röleleri (ikisi asla birlikte açılmaz), yukarı/dur/aşağı ve **konuma götürme** (tam yol süresine göre tahmin).
- Ana ekranda, alan sayfasında ve planda denetlenir.

## 2.63.0 — 2026-12-02
**Yeni: 3D yazıcılar**
- **Bambu Lab** (X1, P1, A1, H2D): yerel ağda yazıcının kendi bağlantısıyla (ekrandaki erişim koduyla; "LAN Only" kipinde de) ve **Bambu Lab hesabıyla uzaktan** (bulut). Yazıcılar ağda kendiliğinden bulunur; hesapla girişte yazıcılarınız erişim kodlarıyla birlikte gelir, evdeyken yerel ağdan, dışarıdayken buluttan izlenir.
- **Prusa (PrusaLink)**, **Creality** (K1, K2, Hi, Ender-3 V3 fabrika yazılımı), **Elegoo** (Centauri Carbon, Saturn, Mars), **Klipper/Moonraker** (Voron, Sovol, Qidi ...) ve **OctoPrint**. OctoPrint, Klipper ve PrusaLink'e **uzaktan erişim adresi** (Tailscale, Cloudflare Tunnel, OctoEverywhere) verilebilir: yerel adres yanıt vermezse oradan izlenir.
- Yazıcı sayfası: durum, ilerleme, katman, **geçen / kalan süre ve bitiş saati**, **nozül, tabla ve kabin sıcaklıkları** (hedefleriyle), fanlar, hız ve ışık. Yazıcının izin verdiği kontroller: duraklat / sürdür / durdur, nozül ve tabla sıcaklığı, hız kipi, kabin ışığı.
- **Baskı geçmişi ve çalışma süreleri**: her biten baskı (dosya, başlangıç, süre, sonuç), toplam baskı süresi, tamamlanan iş sayısı, en uzun baskı. Baskı bitince, başarısız olunca ya da duraklayınca bildirim.
- Sıcaklıklar, ilerleme ve kalan süre sensör olarak işlenir: geçmiş grafiği, sensör uyarıları ve otomasyonlar (ör. "baskı bitince prizi kapat", "nozül 260 °C'yi aşarsa alarm").

## 2.62.0 — 2026-12-02
**Yeni**
- **Cihaz başına ağ adı ve sabit IP**: yerel cihaz eklerken (ve sonra cihaz sayfasında "Ağ ve IP") bulunduğu Wi-Fi'nin adını ve isteğe bağlı sabit IP'sini yazabilirsiniz. SwitchGuard onu yalnız telefon o ağdayken arar; başka ağlarda aranmaz ve ona yerel komut gönderilmez; böylece başka ağdaki aynı IP'li bir cihaz yanlışlıkla açılıp kapanmaz. Yerel ağdan okunan Tuya prizlerine de aynı kart geldi; priz kendini duyurmazsa sabit IP denenir (protokol sürümü kendiliğinden bulunur).
- **Home Assistant paneli** (Cihazlar → ⋮ → Home Assistant): tüm cihazlar alanlarına göre, varlıkları, anlık durumları, öznitelikleri ve son 24 saati; Home Assistant'ın bir varlık için sunduğu tüm komutlar (seçenekleriyle, sizin dilinizde); Home Assistant'ın ağda bulduğu cihazlar ve tüm entegrasyon ve yardımcılar, Home Assistant'ın kendi adımlarıyla kurulur (formlar, menüler, doğrulama, tarayıcıda giriş); kurulu entegrasyonlar ve durumları.
- **Dimmer'lar**: parlaklığı ayarlanabilen ışıklarda güç düğmesinin yerini büyük bir ışık panosu aldı (dokun = aç/kapat, kaydır = parlaklık, seviyeyi izleyen sıcak ışık). eWeLink dimmer'lar (D1 ve benzerleri), Tuya dimmer ve şerit ışıklar, Home Assistant, Hue ve ESPHome ışıklarıyla çalışır.
- Home Assistant klimaları için **termostat kadranı**: halkayı sürükleyin ya da − / + kullanın; Isıtma, Soğutma, Otomatik ve diğer kipler; oda sıcaklığı halkada işaretli.

**Düzeltme**
- Eklenirken açık olan yerel cihaz ilk okumada sahte "açıldı" alarmı vermiyor.
- Yerel anahtarı reddedilen Tuya prizi için yeni anahtar en fazla 15 dakikada bir istenir (bulut kotası).

## 2.61.1 — 2026-12-01
**Düzeltme**
- Tuya yerel ağ: telefon Wi-Fi/Ethernet'e bağlı değilken (yalnız mobil veri) prize boşuna bağlanılmaya çalışılmıyor; Wi-Fi gelince hemen yeniden bağlanıyor.

## 2.61.0 — 2026-12-01
**Yeni**
- **Tuya yerel ağdan**: güç ölçen Tuya / Smart Life prizleri, telefon aynı Wi-Fi'deyken doğrudan yerel ağdan okunur (Ayarlar → İzleme → Yerel ağ kontrolü): bulut ve API kotası harcanmaz. Priz değişiklikleri anında bildirir; uygulama açıkken güç, akım ve gerilim 5 sn'de bir, arka planda priz çekerken 30 sn'de bir yeniden ölçülür. Yerel anahtar Tuya bulut projenizden bir kez alınır. 3.3, 3.4 ve 3.5 protokolleri desteklenir. Yerelden okunan priz artık buluttan sorgulanmaz.
- **eWeLink**: güç ölçen bir cihaz ölçümünü yerel ağ duyurusuna koyuyorsa artık o da kullanılır.

## 2.60.0 — 2026-12-01
**Yeni**
- **Buluttan al** (Ev enerjisi): eWeLink ve Tuya'daki güncel durumu ve Tuya prizlerinin sayaç kayıtlarını hemen alır; kayıtlar gelince rapor kendiliğinden güncellenir.
**İyileştirildi**
- **Yenile** (Cihazlar → ⋮ ve aşağı çekme) artık yalnız eWeLink'i değil, Tuya cihazlarını ve prizlerin sayaç kayıtlarını da tazeler.

## 2.59.1 — 2026-12-01
**Düzeltildi**
- **Tuya API kotası**: 2.58.1'de eklenen yakın güç okuması, uygulama açık kaldıkça Tuya'nın ücretsiz aylık kotasını (~26.000 istek) bir günde bitirebiliyordu. Artık prizler yalnızca Tuya'nın anlık mesajları bu cihaza gelmiyorken sorgulanır (mesajlar prizin bildirdiği her ölçümü zaten getirir); uygulama açıkken en sık 30 sn'de, arka planda 60 sn'de bir, çalışma başına 15 dk ve ayda en çok 3.000 istek.

## 2.59.0 — 2026-12-01
**İyileştirildi**
- **Enerji raporu prizin kendi sayacından (Tuya)**: Tuya prizlerinin günlük/haftalık/aylık kWh ve maliyeti artık uygulamanın gördüğü watt okumalarından değil, prizin içindeki enerji sayacından ("add_ele") hesaplanıyor. Kayıtlar Tuya bulutundaki cihaz günlüğünden saatte bir (ve uygulama açılınca) alınır; telefon kapalı, uykuda ya da internetsizken geçen süre kaybolmaz (bulut 7 gün saklar). En yüksek watt yine gerçek ölçümlerden. Sayacı olmayan prizler eskisi gibi.

## 2.58.1 — 2026-12-01
**Düzeltildi**
- **Tuya güç ölçümü**: çalışan Tuya prizinin watt değeri artık donup kalmıyor ya da kaybolmuyor. Uygulama açıkken açık her Tuya prizinin gerçek ölçümü Tuya bulutundan 3 sn'de bir okunur; arka planda 20 W ve üstü çeken priz 10 sn'de bir okunur (her çalışmada en çok 30 dk). Yalnızca cihazın kendi bildirdiği değerler gösterilir.

## 2.58.0 — 2026-11-30
**Yeni**
- **Bağlı cihaz** (Otomasyonlar → Ekle → Bağlı cihaz): tek ekranda "bu cihaz açılınca şunu da aç, kapanınca onu da kapat" — isteğe bağlı kapatma gecikmesiyle ya da bunun yerine "şu kadar süre sonra kapat". Böyle bir kurala dokununca yine aynı sade ekran açılır; koşul eklemek için "Gelişmiş düzenleyicide aç".
- **Cihaz kartında geri sayım**: bir kural adımı, "şu kadar dakikadır açık" kuralı ya da süren bir döngü cihazı birazdan değiştirecekse kartında "4 dk 12 sn sonra kapanacak" / "… sonra açılacak" görünür.
- **Süreyi kendin yaz**: − / + seçicilerin değerine (gecikme, süre, kayma, sayı) dokununca 1-2-3-5-10 adımları yerine saniye, dakika ya da saat olarak tam değer yazılır.

## 2.57.1 — 2026-11-26
**İyileştirme**
- **Bu cihazı neler kontrol ediyor?** sayfasından zamanlayıcı cihazdan silinebilir (onay sorulur). SwitchGuard'da cihaz sayfasından eklenen zamanlayıcılar böyle işaretlenir; sayfa kapanınca cihaz sayfasındaki zamanlayıcı listesi yenilenir.

## 2.57.0 — 2026-11-26
**Yeni**
- **Bu cihazı neler kontrol ediyor?** (cihaz sayfası): tek dokunuşla cihazı açıp kapatabilecek her şey — cihazın kendisindeki zamanlayıcılar (o an okunur; her biri için SwitchGuard kuralı mı, silinmiş kural mı, eWeLink uygulaması mı yazdı) ve SwitchGuard kuralları (doğrudan ya da grup, alan, sahne, döngü üzerinden; açıp kapatıyor mu, yalnız izliyor mu), sahneler, döngüler, gruplar ve alanlar.
- Cihazın zamanlayıcı listesinde, zamanlayıcıyı hangi SwitchGuard kuralının yazdığı da görünür.

## 2.56.2 — 2026-11-26
**İyileştirme**
- **Cihaza yaz** yazdığı zamanlayıcıları hatırlar. Böyle bir kural değişince cihazın güncellenmesi sorulur (kural artık cihazda çalışamıyorsa eski zamanlayıcıların silinmesi); kural silinince zamanlayıcıların cihazdan da silinmesi sorulur. Yeniden yazmak eskilerin üstüne yazar, fazladan zamanlayıcı bırakmaz. Kural düzenleyicide cihaza yazılı kurallar için not görünür.

## 2.56.1 — 2026-11-26
**İyileştirme**
- Ana ekrandaki alan kartları cihaz kartlarıyla aynı stilde: alanda açık bir şey varsa kart sakin kalır, simgesi amber dolar ve kenarında ince amber çizgi olur.
- README ekran görüntüleri yenilendi (alanlı ana ekran, bekleme ekranı, sohbet, yapay zekâ yardımı, ev enerjisi, kural düzenleyici, iki bölmeli tablet).

## 2.56.0 — 2026-11-26
**Yeni**
- **Ev enerjisi** (Cihazlar → ⋮ → Ev enerjisi): tüm ev tek sayfada — şu anki güç, gün/ay/yıl toplamı ve maliyeti, çubuk grafik, önceki dönem ve her cihazın payı. Shelly EM / Pro 3EM ana sayaç sayılır: prizler onun parçası olarak gösterilir (hiçbir şey iki kez sayılmaz), kalanı "ölçülmeyen" olarak görünür.
- **Home Assistant sensörleri ve klima**: sıcaklık, nem, pil, ışık, kapı/pencere, hareket ve su kaçağı sensörleri ile klima varlıkları (aç/kapa + oda sıcaklığı ve nemi) Home Assistant'tan eklenebilir. Kurallarda, sensör uyarılarında, sensör geçmişinde ve bekleme ekranında çalışır.
- **Shelly sayaç ve sensörleri**: Shelly EM, Pro 3EM, Pro EM ve PM Mini (rölesiz güç ölçümü), Plus Add-on sıcaklık/nem probları ve Gen1 H&T, Door/Window, Flood (uyanıkken okunur).
- **Kural paylaşma**: kural düzenleyicide Paylaş, metin ve QR kod verir; diğer telefonda Otomasyon → Kural içe aktar. Cihazlar adına göre eşlenir, kural kapalı eklenir. İçinde yalnız kural ve cihaz adları vardır; anahtar ya da hesap bilgisi yoktur.
- **Cihaza yaz**: yalnız eWeLink cihazlarını açıp kapatan basit saatli kural (ör. "hafta içi 07:00 aç, 20 dk sonra kapat") cihaza zamanlayıcı olarak yazılabilir; telefon kapalıyken de çalışır. Ardından telefondaki kural kapatılır.
- Ayarlar → Yardım ve hakkında → **Web sitesi**.

**İyileştirme**
- Cihaz kartları bekleme panosunun dilinde: açık cihazın kartı sakin kalır, simgesi türünün renginde dolar (ışık amber, su mavi, ısıtma turuncu…) ve kenarında aynı renkte ince çizgi olur.
- Kural düzenleyici sırayla okunur: EĞER → YALNIZCA → O ZAMAN; "Eylem ekle" adımların hemen altında; döngü koruması ve çalışma kipi kendi kartında.
- **Yapay zekâ ile yardım** tam sayfa: büyük istem kartları yerinde açılır (kopyala / paylaş); yapay zekâya verilen uygulama tarifi artık yerel markaları, alanları, kural motorunu, ev enerjisini ve paylaşmayı da anlatıyor.
- Büyük tablet yatayken: Cihazlar listesi solda, seçilen cihaz sağda.
- Pil: güç ve sinyal ölçümleri bellekte tutulur, depolamaya en çok 30 sn'de bir yazılır (aç/kapa ve çevrimiçi değişiklikleri yine hemen kaydedilir).

## 2.55.0 — 2026-11-25
**Yeni: kural motoru (Home Assistant tarzı)**
- Bir kurala birden çok tetikleyici: "kapı açılınca **veya** hareket olunca **veya** saat 22:00 olunca". Her tetikleyicinin kendi durumu tutulur; kural izi kuralı hangi tetikleyicinin başlattığını gösterir, yeni "Şu tetikleyiciyle başladıysa" koşuluyla adımlar tetikleyiciye göre farklı davranabilir.
- Akışlı adımlar: **Bekle** (saniyeden saate), **Şu olana kadar bekle** (isteğe bağlı süre sınırı ve "süre dolarsa kuralı bitir"), **Eğer / değilse**, **Tekrarla** (N kez ya da koşullar sağlandıkça), **Kuralı bitir**, **Başka kuralı çalıştır**. Bloklar üç kata kadar iç içe olabilir; adımlar yukarı/aşağı taşınabilir.
- Yeni adımlar: **Değiştir (aç/kapat)** (grup ve alanlarda da), **Işığı ayarla** (yerel ağdan eklenen Hue, ESPHome, Home Assistant ve Tapo ışıklarında parlaklık ve renk), ntfy, webhook ya da Telegram'a **mesaj gönder**, ve {rule}, {device}, {value}, {time}, {date} yer tutuculu özel bildirim/alarm metni.
- Koşullar: her koşul **tersine çevrilebilir** ("değilse"), koşullar kendi hepsi/herhangi biri kuralıyla **gruplanabilir** ("A ve (B veya C)"); yeni türler: en az N dakikadır açık/kapalı, günlerle saat aralığı, hava karanlık/aydınlık, evde/dışarıda, şu tetikleyiciyle başladıysa.
- **Yardımcılar**: sanal anahtar (ör. "Tatil modu"), sayaç ve zamanlayıcı. Kurallar onları açıp kapatabilir, sayabilir, başlatabilir; cihaz gibi tetikleyici ve koşul olarak kullanabilir. Otomasyon sekmesinde kendi şeritleri var; anahtar ve zamanlayıcılar bekleme ekranına (duvar panosu) kart olarak eklenebilir.
- **Çalışma kipi**: adımları sürerken kural yeniden tetiklenirse baştan başla (eskisi gibi), yok say, sıraya al ya da aynı anda çalıştır (sınırlı).
- Her kural kartında ve düzenleyicide **Şimdi çalıştır** düğmesi: tetikleyici ve koşullar atlanıp adımlar hemen çalışır.
- Süren adımlar uygulama ve telefon yeniden başlasa da kaldığı yerden sürer; eski sürümden bekleyen adımlar da aktarılır.
- Uyumluluk: "değilse", koşul grubu, ek tetikleyici, akış adımı ya da farklı çalışma kipi kullanan kural, eski sürümler (telefon 2.54 ve öncesi, Windows 0.18 ve öncesi) onu farklı çalıştırmasın diye (ör. "değilse" koşulu ters dönmesin) onların hiç yüklemeyeceği biçimde kaydedilir. Böyle kuralları bilgisayara aktarmadan önce Windows uygulamasını güncelle.

**Düzeltildi**
- Döngü koruması, kuralın açıp kapattığı cihazları değil kuralı *başlatan* cihazı (ör. "gücü düştü" tetikleyicisi olan dondurucu) kapatıyordu. Artık yalnız kuralın kendi hedefleri (cihazlar, grup/alan üyeleri, sahne cihazları, durumu hatırlanan cihaz) kapatılır; kuralı başlatan cihaza hiç dokunulmaz, kritik ve kapatırken onay istenen cihazlar olduğu gibi bırakılıp alarmda adıyla yazılır. Yalnız alarm/bildirim veren kural sadece durdurulur.
- Kategori kuralında (ör. "herhangi bir kritik cihaz") döngü koruması kuralın kendisini durdurmak yerine kapalı bir kopyasını oluşturuyordu.

## 2.54.1 — 2026-11-25
**Yeni**
- Kurallarda döngü koruması: kural bir saat içinde ayarlanan sayıdan (2–10, varsayılan 3) fazla çalışacak olursa yeniden çalışmaz; bekleyen adımları iptal edilir, cihaz kapatılıp kapalı bırakılır, alarm çalar ve kural durdurulur. Bağlı cihaz sürekli aç-kapa yüzünden zarar görmez. Kontrol ettikten sonra kuralı yeniden aç. "Durdur, sonra eski hâline getir" şablonunda varsayılan açık (3); her otomasyonda seçenek olarak var.

## 2.54.0 — 2026-11-25
**Yeni**
- Her kural için çalışma geçmişi ("neden çalıştı / neden çalışmadı?"): her tetikleniş saatiyle, o anki değerle, hangi koşulun tutup tutmadığıyla ve her eylemin sonucuyla kaydedilir. Kural kartının altında "Son: 14:02 · Çalıştı" satırı; geçmiş düğmesi kural düzenleyicisinde. Art arda aynı nedenle engellenenler tek satırda sayılır.
- Durumu hatırla / geri getir: kural tek bir cihazın (ya da bir sahnenin cihazlarının) açık/kapalı durumunu hatırlar, aynı kuralın sonraki adımı geri getirir. Hiçbir zaman tüm hesaba uygulanmaz; yalnız değişen kanallara komut gider.
- Kural eklerken hazır şablonlar: unutulan cihaz, uzun süre açık, çevrimdışı oldu, makine bitti, dondurucu/pompa durdu, yüksek tüketim, durdur-geri getir, gün batımında aç, gece kapat, hafta içi sabah aç. Enerji ölçümü isteyenler yalnız ölçen cihaz varsa çıkar.
- Kural bildirimlerinde, tetikleyen cihaz açıksa "Kapat" düğmesi (kapatırken onay istenen cihazlarda yok).
- Çok röleli cihazlar: tek dokunuşta her röle için büyük aç/kapa düğmeli küçük panel açılır; "Ayrıntılar" cihaz sayfasını açar.
- Sahne düzenleyicide "Şu anki durumdan doldur".
- Home Assistant: durumlar WebSocket ile anında gelir; bağlıyken yoklama dakikada bire iner, bağlantı koparsa 5 sn'lik yoklamaya döner.

## 2.53.0 — 2026-11-25
**Yeni**
- Ana ekrandaki alan kartları cihaz kartları gibi düzenlenir: basılı tutup sürükleyerek sıralanır; düzenleme kipinde her alanın araç çubuğu var: taşı, küçük/büyük yap, simge seç, ana ekranda gizle, yeniden adlandır, sil (cihazlar silinmez).
- Alan kartında hepsini aç/kapat düğmesi var (kapanacak kritik cihaz varsa önce sorar).
- Büyük alan kartı alandaki anahtarları çip olarak listeler; her biri tek dokunuşla, kanal kanal açılıp kapanır.
- Cihazlar da ana ekranda gizlenebilir (düzenlemede göz düğmesi). İzlenmeye devam eder, alan sayfasında görünür; en alttaki "Gizli · Göster" satırı geri almak için düzenlemeyi açar.

## 2.52.0 — 2026-11-25
**Yeni**
- Cihaz detayında "Kapatırken onay iste": kritik cihazlar (derin dondurucu, pompa) kapatılmadan önce sorulur — ana ekranda, alanlarda ("hepsini kapat"), bekleme ekranında ve sesli/Telegram komutlarında. Açarken sorulmaz; otomasyonlar hiç sormaz.
- Koruma kartındaki sayılara (açık / çevrimdışı / güç) dokununca yalnız o cihazlar listelenir; tekrar dokununca ya da etikete basınca kalkar.
- Çok kanallı cihazların küçük kartında da kanal düğmeleri var; her kanal detaya girmeden açılıp kapanır.

**İyileştirme**
- Bağlantı kopunca bulut cihazlarının kartları soluklaşır ve "son bilinen" yazar; yerel ağdaki cihazlar normal kalır.
- Yenile, yerleşimi düzenle, yeni alan ve Sonoff ekle ⋮ menüsüne taşındı; ekleme düğmeleri sayfada yalnız ilk alan oluşana kadar durur.
- "Kapalı · 0 W" kalktı: güç yalnız cihaz gerçekten çekiyorsa görünür.

**Düzeltme**
- Aynı cihaz 15 saniye içinde iki kez açılıp kapatılınca kısa süre yanlış durum görünebiliyordu.

## 2.51.0 — 2026-11-25
**Yeni**
- Bekleme ekranı: her cihaz kartı için (⋮ menü → Dokununca) aç/kapat, onay iste ya da kontrol etme seçilebilir; duvar panosundaki derin dondurucu veya pompa yanlışlıkla tek dokunuşla kapanmaz.
- Bekleme ekranı 10 dakika dokunulmazsa kısılır (Ayarlar → Bekleme ekranı → Dokunulmayınca kıs); ilk dokunuş yalnız uyandırır.

**İyileştirme**
- Geceleri karartma artık yalnız yazıları değil ekran ışığını da kısar (ekran koruyucuda da). Gece dokununca bir süre okunacak kadar açılır.
- Bağlantı kopunca üstte son güncelleme saatiyle bir şerit çıkar, bulut cihazlarının kartları soluklaşır; eski durum güncelmiş gibi görünmez. Yerel ağdaki cihazlar normal kalır.
- Dokunulan kart cihaz yanıt verene kadar "Gönderiliyor…" gösterir; bu sırada ikinci dokunuş yok sayılır.
- Bekleme ekranı saniyede bir değil dakikada bir yeniden çizilir: hep açık panoda daha az pil ve ısı.

## 2.50.4 — 2026-11-25
**İyileştirme**
- Bekleme ekranı her telefonda Roboto yazı tipini (Home Assistant'ın yazısı) kullanır; sistem yazısı farklı olsa da.
- Yerleşim düzenleme Home Assistant gibi: her kartta ⋮ düğmesi boyut ızgarasını (bir hücreye dokunun: genişlik × yükseklik) ve Kaldır'ı açar. Kart büyürken yerinde kalır, altında kalan kartlar boş yere geçer. × ve köşe tutamağı kalktı.
- Liste kartları bir satır daha gösterir.

## 2.50.0 — 2026-11-25
**Yeni**
- Bekleme ekranı Home Assistant kart düzenine geçti: 56 dp satırlar ve 8 dp aralık, ince kenarlı 12 dp köşeli #1C1C1C kartlar; cihaz, sensör ve durum için "tile" kartı (36 dp yuvarlak simge, ad üstte durum altta), son hareketler/yakında/kurallar için büyük başlıklı varlık kartı, ortalı saat kartı, sıcaklığı sağda hava kartı ve güç için gösterge kartı. Kayıtlı düzeniniz yeni satırlara kendiliğinden çevrilir.

## 2.49.2 — 2026-11-25
**Yeni**
- Bekleme ekranı sakin bir ev panosu düzenine geçti: düz koyu kartlar, önce cihaz adı altında durumu, açık cihazın simgesi türüne göre renkli (ışık ve priz sarı, su mavi, soğutma camgöbeği, ısıtma turuncu), durum yanında anlık watt, zeminde hareketli ışık yok.
- Kutular uygulamadaki gibi yer değiştirir: basılı tutup başka bir kutunun üstüne bırakın; üst ya da alt kenara sürükleyince sayfa kendiliğinden kayar.
- “Normal ana ekrana dön”: SwitchGuard ana ekranken Cihazlar çubuğundaki, bekleme ekranı menüsündeki ve Ayarlar → Bekleme ekranı'ndaki düğme ana ekranlığı kapatır ve telefonun normal ana ekranını açar.

## 2.48.1 — 2026-11-25
**Düzeltildi**
- SwitchGuard ana ekranken ana sayfada Geri tuşu artık uygulamayı kapatmıyor (uygulama çıkıp hemen geri geliyor gibi görünüyordu).

## 2.48.0 — 2026-11-25
**Yeni**
- Duvar panosu kipi (Ayarlar → Bekleme ekranı): "Ana ekran (launcher) olarak kullan" ana ekran tuşunu SwitchGuard'a bağlar; kapatınca eski ana ekranına dönersin. "Açılışta bekleme ekranı" cihaz kapanıp açılınca bekleme ekranını kendiliğinden açar (ana ekran olarak ya da "Diğer uygulamaların üzerinde göster" izniyle).

## 2.47.1 — 2026-11-24
**Düzeltme**
- homeassistant.local:8123 gibi Home Assistant adresleri HTTP yerine HTTPS ile açılıyordu.
- Ekleme listesi: başlıklarda marka adı iki kez yazılmıyor; Home Assistant satırları sunucu adresi yerine varlık kimliğini gösterir.

## 2.47.0 — 2026-11-24
**Yeni**
- Home Assistant bağlantısı: Cihaz ekle (yerel ağ) → Home Assistant. Yerel adresi, isteğe bağlı dış adresi (Home Assistant Cloud, Tailscale, Cloudflare Tunnel ya da kendi HTTPS adresin) ve uzun ömürlü erişim anahtarını gir; "Bağlantıyı dene" ikisini de sınar. Ardından anahtarlar, ışıklar, fanlar ve yardımcılar eklenebilir; alarmlar ve otomasyonlarla çalışır. Ev Wi-Fi'ında yerel adres, dışarıda dış adres kullanılır. Anahtar yalnızca bu telefonda şifreli tutulur.
- Çok cihaz bulunduğunda ekleme listesinde arama kutusu çıkar.

## 2.46.0 — 2026-11-24
**Yeni**
- Yerel ağdan TP-Link Kasa ve Tapo: Cihaz ekle (yerel ağ) → TP-Link Kasa ya da TP-Link Tapo. Kasa prizler, çoklu prizler ve ampuller kendiliğinden bulunur, hesap gerekmez. Tapo cihazlar "Ağı tara" ile bulunur ve tüm cihazlar için bir kez girilen TP-Link hesap e-postası ve şifresiyle açılır; kontrol ağında kalır. P110/P115 ve enerji ölçen Kasa prizlerde güç okunur.

## 2.45.0 — 2026-11-24
**Yeni**
- Hue bulutu olmadan Philips Hue: Cihaz ekle (yerel ağ) → Philips Hue. Hue Köprüsü kendiliğinden bulunur; düğmesine basıp Eşleştir'e dokun, sonra istediğin ışıkları ve prizleri ekle. Aç/kapa, alarmlar ve otomasyonlar çalışır; elektriği kesilen lamba çevrimdışı görünür.

## 2.44.0 — 2026-11-24
**Yeni**
- Bulutsuz, yerel ağdan Tasmota ve ESPHome cihazlar: Cihaz ekle (yerel ağ) → Tasmota ya da ESPHome. ESPHome cihazlar (web_server açık) kendiliğinden bulunur; Tasmota cihazlar "Ağı tara" ya da IP adresiyle bulunur. Aç/kapa, alarmlar, otomasyonlar ve güç ölçümü çalışır; cihazda web şifresi varsa sorulur.

## 2.43.0 — 2026-11-24
**Yeni**
- Yeni ya da sıfırlanmış Shelly'yi uygulamadan Wi-Fi'a bağlama: Cihaz ekle (yerel ağ) → Shelly → "Yeni ya da sıfırlanmış Shelly mi?". Wi-Fi'ını yaz; telefon kısa süre Shelly'nin kendi ağına bağlanıp bilgileri gönderir ve Shelly listede belirir. Plus, Pro ve yeni modellerde uygulama ardından Shelly'nin kendi açık Wi-Fi ağını ev ağı üzerinden kapatır (kapatamazsa nasıl yapılacağını söyler). Android 10 ve üstü.

## 2.42.0 — 2026-11-23
**Yeni**
- Şifre korumalı Shelly cihazlar eklenebilir: Ekle'ye dokunup cihazın giriş şifresini gir (Gen1'de kullanıcı adı da sorulur). Şifre cihazda doğrulanır, yalnızca bu telefonda şifreli tutulur; yedeğe ve aktarıma girmez.

## 2.41.0 — 2026-11-23
**Yeni**
- Hesap ya da bulut gerektirmeyen Shelly desteği: Cihazlar → Cihaz ekle (yerel ağ) → Shelly. Aynı Wi-Fi'deki Gen1, Plus, Pro, Gen3 ve Gen4 röle ve prizler kendiliğinden bulunur ya da IP adresiyle eklenir. Aç/kapa, alarmlar, otomasyonlar ve güç ölçümü (PM modeller) yerel ağdan çalışır.
- Rehberli ekleme: markayı seç, numaralı adımları izle; misafir ağı, Wi-Fi genişletici, modemde IP bulma ve sabit IP için "Bulamıyor musun?" bölümünü aç.

## 2.38.2 — 2026-11-23
**Düzeltme**
- Yerel ağ kontrolü sorun gidermek için kısa tanılama satırları yazar (bulunan cihaz, komut sonucu ve süresi).

## 2.38.0 — 2026-11-23
**Yeni**
- Yerel ağ kontrolü (Ayarlar → İzleme, varsayılan açık): aynı Wi-Fi'daki eWeLink cihazları kendiliğinden bulunur ve aç/kapa komutu önce doğrudan ağ üzerinden gider; daha hızlıdır, internet olmadan da çalışır. Cihaz yanıt vermezse komut eskisi gibi buluttan gider. İnternet ya da eWeLink sunucusu kesilince açık/kapalı değişiklikleri yerel ağdan okunmaya devam eder; alarmlar ve otomasyonlar çalışır. Cihazda yerel ağ (LAN) kipi olmalı (çoğu SONOFF modelinde var). Bunun için gereken cihaz anahtarları eWeLink cihaz listesinden alınır ve yalnızca bu telefonda şifreli saklanır.

## 2.37.0 — 2026-11-21
**Yeni**
- Canlılık adresi (Ayarlar → İzleme): izleme sağlıklıyken cihaz birkaç dakikada bir (varsayılan 5 dk) healthchecks.io ya da Uptime Kuma adresinizi çağırır. Telefon kapanır ya da izleme durursa o servis size haber verir. Her cihaz için ayrı adres kullanın; bu ayar yedeğe girmez.
- ntfy ve webhook (Uyarılar → ntfy ve webhook): Telegram dışında ikinci haber kanalı. Gerçek alarm başlayınca hemen ntfy konunuza ve/veya webhook adresinize gider, kapatılınca kısa bir mesaj gelir. "Dene" düğmesiyle denenebilir; yerel ağdaki http:// adresleri de çalışır.

## 2.36.0 — 2026-11-21
**Yeni**
- Tuya / Smart Life sensörleri: Tuya'nın standart kodlarını kullanan sıcaklık-nem, kapı, su kaçağı, hareket sensörleri ve pil durumu artık okunuyor; cihaz kartlarında, kurallarda, sensör geçmişinde, sensör uyarılarında ve bekleme ekranında görünür.

## 2.35.0 — 2026-11-21
**Yeni**
- Kurallarda "Saatte" tetikleyicisi: seçilen günlerde belirli saatte (ör. her hafta içi 07:00). Telefon kapalıyken 2 saatten fazla kaçırılan vakit atlanır; yeni kurulan kural o gün geçmiş vakit için çalışmaz.
- Otomasyonlara birden çok eylem: "Eylem ekle" ile cihaz aç/kapa, sahne ya da döngü eylemleri art arda eklenir; her biri öncekinden sonra isteğe bağlı bekleyebilir. Bekleyen adımlar telefon yeniden başlasa da kaybolmaz.

## 2.34.0 — 2026-11-21
**Yeni görünüm**
- Karşılama ekranı üç düğmeyle: eWeLink ile giriş, Tuya ile giriş, Demo ile dene.
- Tam ekran alarm parlak kırmızı ve kaydırarak kapanıyor (TV'de düğme kaldı).
- Uyarı seçimleri renkli (Alarm kırmızı, Bildirim turkuaz); çevrimdışı cihaz kırmızı kartla öne çıkıyor. Uyarılar sekmesinde sessiz saatler anahtarı ve kısa kopmaları yok sayma.
- Cihaz sayfasında büyük "Anlık güç" kartı, gerilim/akım/bugün/bu ay kutucukları ve dokununca açılıp kapanan kanal listesi.
- Kural düzenleyicide EĞER / O ZAMAN blokları, alttan açılan tetikleyici ve eylem seçimi, koşul listesi. Döngülerde süre kaydırıcısı ve yuvarlak gün seçimi.
- Geçmişte Alarm / Çevrimdışı / Otomasyon filtreleri; dışa aktarılan CSV artık paylaşılabiliyor.
- Konum sayfasında harita, güneşin yolu ve dış sıcaklık.

**Güvenlik**
- Başka uygulamalar widget'lar üzerinden cihazlarınızı açıp kapatamaz.
- Wi-Fi aktarım kodu 12 karaktere çıktı; alıcı ilk başarılı aktarımdan sonra kapanır. İki cihazın da bu sürümde olması gerekir.
- Telegram gruplarında aç/kapa varsayılan olarak kapalı; açılırsa yalnızca seçtiğiniz kişiler kullanabilir. Durumu değiştiren komutlar 2 dakikadan eskiyse uygulanmaz.

**Güvenilirlik**
- Sürekli açık cihazlarda (TV kutusu, duvar tableti) izleme zamanla yavaşlamıyor.
- Yavaş ya da kesik internet alarmların işlenmesini geciktirmiyor.
- Biriken bildirimler yeni alarmın gösterilmesini engellemiyor; aynı cihazın aynı olayı tek bildirimde güncellenir.
- Aynı Tuya anahtarları iki cihazdaysa mesaj almayan cihaz artık "Canlı" görünmüyor, 5 dakikada bir yokluyor. Ayarlar → İzleme → Bu cihazda Tuya anlık güncellemeleri ile hangi cihazın alacağını seçebilirsiniz.
- Saati yanlış cihazlarda (ör. TV kutusu) Tuya bağlantısı kurulabiliyor.
- Dosya yedeğine sohbet şablonları, sesli yanıt ve bekleme ekranı düzeni de giriyor; eski bir yedek bunları silmiyor.
## 2.33.1 — 2026-11-18
**Değişiklikler**
- Wear OS saat uygulaması sonlandırıldı ve kaldırıldı. Telefon artık saate hiçbir şey göndermiyor; uygulama Wear OS bağlantı kütüphanesini de içermiyor.
## 2.33.0 — 2026-11-18
**Yeni**
- Uygulama beklenmedik şekilde kapandıysa bir sonraki açılışta bir kez sorun raporu gönderilsin mi diye sorar. Siz göndermedikçe hiçbir şey paylaşılmaz.
## 2.32.1 — 2026-11-15
**Değişiklikler**
- Yapay zekâ ile yardım: istemler artık herkese aynı ve yalnız uygulamanın tarifini içeriyor; cihaz adlarınız eklenmiyor. Yapay zekâ gerektiğinde cihaz adlarını soruyor.
## 2.32.0 — 2026-11-14
**Yeni**
- Ayarlar → Yardım ve hakkında → **Yapay zekâ ile yardım**: ChatGPT, Gemini, Claude ya da herhangi bir yapay zekâ sohbeti için beş hazır istem (Ayar nerede?, Benim için kur, Sohbet komutu yazdır, Evime öneri, Sorun çöz). İstemde uygulamanın menü ve özelliklerinin tarifi var; böylece yapay zekâ ayarları doğru tarif eder ve Sohbet'e yapıştırıp işlem yaptıracağınız komutları yazar. Tek dokunuşla kopyala ya da paylaş. TV'de yok.
## 2.31.4 — 2026-11-14
**Değişiklikler**
- Bekleme ekranı widget'ları tam koyduğunuz yerde kalır: birini taşımak, boyutlandırmak ya da kaldırmak artık diğerlerini boşluk doldurmak için kaydırmaz. Sürüklerken bırakılacak yer çerçeveyle gösterilir (yeşil = boş, kırmızı = dolu); dolu yere bırakılan widget eski yerine döner. Boyutlandırma yalnız boş alana doğru büyür. Yeni cihazlar ilk boş yere gelir.
## 2.31.3 — 2026-11-14
**Yeni (telefon ve tablet)**
- **Bekleme ekranı artık widget ızgarası**, telefon ana ekranı gibi: saat, hava, durum, güç, son hareketler, yakında, kurallar — ve her cihaz (her kanal) ile her sensör ayrı bir widget.
- **İstediğiniz gibi dizin**: bir widget'a basılı tutunca düzenleme açılır, sürükleyip yerini değiştirin; köşedeki tutamağı sürükleyerek boyutlandırın (küçük = simge ve ad, geniş = simge yanında durum, büyük = TV kartı); × kaldırır, "Ekle" geri getirir, "Varsayılana dön" ilk düzene döner. Yeni eklenen cihazlar kendiliğinden sona gelir.
- İnce ızgara (yaklaşık 40 dp hücre: dikey telefonda 8 sütun, yatay telefonda ve tablette daha fazla).
- **TV ile aynı yeni görünüm**: zemindeki yavaş ışık durumu gösterir (turkuaz yolunda, amber dikkat, kırmızı alarm/sorun, gri izleme kapalı), cam kartlar, ince büyük saat.
## 2.31.1 — 2026-11-14
**Düzeltmeler**
- TV ana ekranı: saat ve tarih, dil değiştirilince uygulama yeniden başlatılmadan hemen yeni dile geçer.
## 2.31.0 — 2026-11-14
**Yenilikler (Android TV)**
- **Yeni TV ana ekranı**: koltuktan okunan sade bir pano — büyük saat ve tarih, günün havası (Ayarlar › Konum), canlı durum, kumandayla gezilen cam cihaz kartları, son olay ve odaklanınca adı açılan yalnız simgeli bir çubuk. Zemindeki yavaş, yumuşak ışık durumu söyler (turkuaz her şey yolunda, amber dikkat, kırmızı alarm/sorun, gri izleme kapalı).
- **OK önce sorar**: cihazda OK'a basınca “Kapatılsın mı?” / “Açılsın mı?” çıkar; odak İptal'de başlar, yanlışlıkla iki kez basmak dondurucu ya da pompayı değiştirmez. Ayrıntı için OK'u basılı tutun.
- **TV'de bekleme ekranı ve ekran koruyucu** aynı panoyu (çubuksuz) kullanır: cihazlar OK + onayla açılıp kapanır; Geri kapatır ve TV kaldığı ekrana döner. TV Ayarları › Ekran koruyucu'dan SwitchGuard seçilir.
- Eski cihaz ızgarası TV'de artık gösterilmez (sıralama ve gruplar telefonda).
- TV'de Ayarlar sayfaları geri okuna çıkınca başa kayar; üstteki bilgi kartları okunur.
- Telefon arayüzü değişmedi.
## 2.30.6 — 2026-11-13
**Yenilikler**
- **Sensör geçmişi**: sıcaklık, nem, ışık ve pil değerleri güç ölçümleri gibi kaydedilir (izleme açıkken; değişince ya da en geç 10 dakikada bir, 400 gün saklanır). Cihaz sayfasında 24 saat / 7 gün / 30 gün grafiği, en düşük, en yüksek ve ortalama; grafiğe dokununca o anın değeri görünür.
## 2.30.5 — 2026-11-13
**Yenilikler**
- **Koşullarda sensör, güç ve dış sıcaklık**: “Ve şu koşullardaysa…” artık yalnız açık/kapalı/çevrimiçi değil; sensör değeri üstünde/altında (oda sıcaklığı, nem, ışık, pil), sensör etkin/sakin (kapı açık, hareket, su kaçağı), cihaz gücü üstünde/altında ve dış sıcaklık üstünde/altında da seçilebilir.
- **Birden çok koşul**: bir kurala istediğin kadar koşul eklenir; “Hepsi sağlansın” (ve) ya da “Biri yeterli” (veya). Ör. “Gün batınca, salon 20 °C altındaysa ve dışarısı 5 °C altındaysa kombiyi aç”.
- Çevrimdışı cihazın eski sensör/güç değeri koşulu sağlamaz; eski tek koşullu kurallar olduğu gibi çalışır.
## 2.30.4 — 2026-11-13
**Yenilikler**
- **eWeLink sensörleri**: sıcaklık/nem (TH16, THR316/320, SNZB-02 ailesi), kapı (DW2, SNZB-04), hareket/varlık (SNZB-03, SNZB-06P), su kaçağı (SNZB-05) ve pil değerleri okunur; cihaz kartında görünür (“23,5 °C · 55 %”, “Kapı açık”). Model tablosu AlexxIT/SonoffLAN'dan (MIT).
- **Sensörlü otomasyon**: yeni olaylar “Sensör üstünde / altında” (ör. oda 26 °C'yi geçince klimayı aç; histerezisli, bir kez tetiklenir) ve “Sensör algıladı / normal” (kapı açılınca alarm, hareket olunca ışığı aç).
- Wi-Fi kapı sensörü (DW2) artık yanlışlıkla aç/kapa düğmeli röle gibi görünmez.
- **Sensör uyarıları** (Uyarılar › cihaz): kapı açılınca / hareket / su kaçağı / pil azalınca için tek dokunuşla Alarm-Bildirim-Yok; sıcaklık ve nem için en az/en çok sınırı. Koşullu uyarılar listesinde de görünür. Yalnız sensör olan cihazda açıldı/kapandı kuralları gizlenir.
- **Bekleme ekranı**: yeni “Sensörler” bloğu (büyük sıcaklık/nem, kapı açık/su kaçağı kırmızı, pil azsa uyarı) ve açık kuralların listesi (ad + Eğer → O zaman). Sensörler artık aç/kapa kutucuğu olarak görünmez.
- Sohbette “sıcaklık” oda sensörlerini de söyler. Sensör cihazları termometre/kapı simgesiyle görünür. Eşik alanı sensörün şu anki değeriyle dolar.
- Demo: sıcaklık/nem sensörü ve kapı sensörü eklendi (değerleri oynar); demo kapanınca demo cihazlara bağlı kurallar da silinir; Demo satırının tamamına dokunmak anahtarı çevirir; “Demo ve Pro” başlığı “Demo” oldu.

## 2.29.1 — 2026-11-10
**Değişiklikler**
- **Konum onayı**: herhangi bir konum izni istenmeden önce (bölgeler, “Bu cihazın konumunu kullan”, haritada “Bulunduğum yer”) konumun ne için kullanıldığını anlatan ayrı bir pencere açılır; sistem izin penceresi yalnızca “Kabul ediyorum”a dokununca gelir. “Hayır, teşekkürler” hiçbir izin istemez.

## 2.29.0 — 2026-11-10
**Değişiklikler**
- **Herkese tam sürüm**: Pro ve uygulama içi satın alma kaldırıldı; bütün cihazlar izlenir.

## 2.28.1 — 2026-11-10
**Yeni**
- **Sesli komut**: Cihazlar’ın üst çubuğundaki mikrofon sohbeti açar; mikrofona dokunup söyleyin ya da yazın, yanıt sesli okunur. Doğal cümleler anlaşılır: “Mutfağın ışığını kapat”, “Mutfaktaki ışığı kapatır mısın”, “Pompayı çalıştır / durdur”, “Pompanın ikinci kanalını aç”, “Pompa iki aç”.
- Tek cümlede hem aç hem kapat: “Bahçeyi aç, garajı ve salonu kapat” (Telegram’da da çalışır).
- **Süreli komut**: “Mutfağı 10 dakika sonra kapat”, “Klimayı yarım saat sonra kapat”, “Pompayı 20 dakikalığına aç”. Geri sayım Otomasyon sekmesinde döngü olarak görünür, oradan durdurulabilir; bitince kendiliğinden silinir.
- **Hepsini kapat / aç**: bütün cihazlara birden komut; yanlışlıkla olmasın diye önce kaç anahtarın etkileneceğini söyler ve “Evet” bekler.
- **Sesle döngü**: “Sulama döngüsünü başlat / durdur”.
- Soru sorulunca mikrofon kendiliğinden yeniden açılır: “Hangi kanal?” → “iki”; birden çok cihaz eşleşince adını söylemeniz yeter.
- Yeni sorular: “Neler açık?”, “Durum özeti” (hava, açık cihazlar, çevrimdışı olanlar, anlık güç, yakında çalışacak işler), “Günün özeti”.
- **Bekleme ekranında bütün cihazlar**: her cihaz (çok kanallıda her kanal, gruplar dahil) bir kutucuk; dokununca açılır ya da kapanır. Telefon kilitliyse önce kilidi açmanızı ister.
- **Bekleme ekranında üç düğme**: mikrofon (sesli komut), **durumu sesli oku** (şu an hava nasıl, hangi cihazlar açık, hangileri çevrimdışı, ne kadar güç çekiliyor, önümüzdeki işler) ve **günün özeti**. Metin ekranda da görünür; dokununca kapanır ve okuma kesilir.
- **Günün özeti daha ayrıntılı**: alarm ve kopma sayısı, toplam tüketim ve tahmini maliyet, dünün aynı saatine kadarki tüketim, cihaz cihaz kaç kez açıldığı / ne kadar açık kaldığı / ne harcadığı, en uzun açık kalan ve şu an açık olanlar. Günlük özet bildirimi de bu ayrıntıyla gelir; sohbette ve bekleme ekranında sesli okunur.
- **Daha çok hazır şablon**: Durum özeti, Neler açık, Işıkları kapat, Işıkları aç, Hepsini kapat, Günün özeti. En sık kullandığınız şablon en başa geçer.
- Cihazın adında “ışık/lamba” geçmese de bulunur: “Yatak odasının ışığını aç” → “Yatak Odası”.
- Uygulama Türkçe ya da İngilizce dışında bir dildeyken mikrofon İngilizce dinler (komutlar yalnız bu iki dilde anlaşılır).

**Düzeltmeler**
- Benzer başlayan adlar karışmıyor: “ısıtıcıyı aç” artık “Işık” adlı cihazı açmaz.
- Rusça: telefonda pil kısıtlaması uyarısı "Düzeltmek için seçin" (TV ifadesi) diyordu; artık "Düzeltmek için dokunun" diyor.

## 2.26.1 — 2026-11-07
**Düzeltmeler**
- Alt menü etiketleri uzun dillerde (Almanca, Fransızca, Ukraynaca…) iki satıra bölünmüyor; yazı tek satıra sığacak kadar küçülür.
- Çeviri düzeltmeleri: Tayca'da "alarm" çalar saat anlamındaydı; Çince'de sohbet komut örnekleri çevrilmişti (komutlar yalnız İngilizce/Türkçe); Rusça/Ukraynaca karşılaştırma cümleleri, Lehçe/Fransızca dilbilgisi ve birkaç dilde daha doğal terimler.

## 2.26.0 — 2026-11-07
**Yeni**
- **20 dil**: uygulama artık İngilizce, Türkçe, Almanca, İspanyolca, Portekizce (Brezilya), Fransızca, İtalyanca, Felemenkçe, Lehçe, Rusça, Ukraynaca, Arapça, Hintçe, Endonezce, Vietnamca, Tayca, Çince (Basitleştirilmiş ve Geleneksel), Japonca ve Korece. Ayarlar → Dil'den seçilir; Arapça sağdan sola düzende. Sohbet ve Telegram komutları yine İngilizce ya da Türkçe anlaşılır.

**Düzeltmeler**
- Uzun seçim listeleri (dil listesi gibi) artık ekrandan taşmıyor, kaydırılıyor.
- Tüm diller her kurulumda geliyor; Google Play'den kurulunca da uygulama içinden dil değiştirmek çalışır.

## 2.25.0 — 6 Kasım 2026
**Yenilikler**
- **Bekleme ekranı**: şarjdaki telefon ya da tablet için tam ekran pano — büyük saat ve tarih, günün hava durumu (en düşük/en yüksek, yağış olasılığı), kritik durum (alarm, bağlantı, çevrimdışı cihazlar, evde/dışarıda), anlık toplam güç yarım daire göstergede + son 6 saatin eğrisi ve bugünkü kWh, son hareketler ve önümüzdeki 24 saatte çalışacak işler (gün doğumu/batımı otomasyonları, döngüler, saatli şablonlar). Kilit ekranının üstünde de görünür; ekran yanmasın diye her dakika hafifçe kayar, geceleri soluklaşır. Cihazlar’ın üst çubuğundan ya da Ayarlar → Bekleme ekranı’ndan açılır.
- Bekleme ekranı Android **ekran koruyucusu** olarak da seçilebilir: şarjdayken kilit ekranının yerine kendiliğinden görünür.

## 2.24.1 — 6 Kasım 2026
**Yenilikler**
- Döngüler otomasyonda: “O zaman” altında **Döngüyü başlat / Döngüyü durdur** (ör. gün batınca “Bahçe ışıkları” döngüsünü başlat, eve girince sulamayı durdur); “Eğer” altında **Döngü başlayınca / Döngü bitince** (ör. sulama bitince bildirim gönder ya da sıradaki döngüyü başlat). Uyarılar’da da döngü bitince alarm/bildirim kurulabilir.

## 2.24.0 — 6 Kasım 2026
**Yenilikler**
- Döngü ve zamanlayıcılar (Otomasyon sekmesi): hazır kalıplarla kurulur — **Geri sayım** (“30 dk sonra kapat / aç”), **Aç, sonra kapat** (açılsın, süre kadar açık kalsın, kapansın), **Aç/kapa döngüsü** (ör. 15 dk açık, 45 dk kapalı), **Sırayla** (vanalar tek tek) ya da her adımda her cihaz için aç/kapat/dokunma seçilen **Özel adımlar**. Süreler saniye, dakika ya da saat; tekrar sayısı ya da durdurana kadar.
- Başlama: düğmeyle, seçili günlerde belirli saatte (ör. her gün 07:00'de aç, 20 dk sonra kapat) ya da saat aralığı boyunca (aralık bitince durur, gece yarısını geçebilir). Bitince hepsini kapat, aç, olduğu gibi bırak ya da önceki duruma döndür.
- Gelişmiş: süreye rastgele sapma (tatilde ışıklar evde biri varmış gibi), yalnız evdeyken/dışarıdayken kendiliğinden başlama, elle değiştirilince durma. Kartta canlı geri sayım, adım ve tur; Geçmiş'e başladı/bitti yazılır. Gruplarla, eWeLink ve Tuya cihazlarıyla çalışır; komut gidemezse yeniden denenir.
- Otomasyon düzenleyicide “Eğer” olayları ve koşullar küçük kutucuklar halinde, daha az yer kaplıyor.

## 2.23.2 — 6 Kasım 2026
**Düzeltmeler**
- Otomasyon bir cihazı açamaz ya da kapatamazsa (ör. cihaz o an buluttan kısa süre koptuğunda eWeLink 4002) komut 30 sn, 1, 2 ve 3 dk sonra yeniden denenir; cihaz yeniden bağlanınca beklemeden denenir. Hepsi başarısız olursa “AÇILMADI / KAPANMADI” bildirimi gelir.
- Grup otomasyonunda hata veren cihaz Geçmiş'e grup adıyla değil kendi adıyla yazılır.

## 2.23.1 — 6 Kasım 2026
**Yenilikler**
- Sesle sohbet: Sohbet'te mikrofona dokunup komutu söyleyin — “Mutfağı kapat”, “Bahçe açık mı?”, “Kaç watt?”. Yazılmış mesaj gibi çalışır, yanıt sesli okunur (üst çubuktaki hoparlör düğmesi sesli yanıtı kapatır). Android'in konuşma tanımasını kullanır; uygulama mikrofon izni istemez.
- Sesli komut widget'ı: ana ekranda tek kutucuk — dokunun, komutu söyleyin, uygulansın; genişletince son komut ve yanıt görünür.
- Grup widget'ı (büyük): bir grup seçin, içindeki her cihaz ayrı kutuda tek dokunuşla açılıp kapansın; üstte Hepsini aç / Hepsini kapat.
- Widget'lar güç ölçen cihazların anlık watt değerini gösterir (“Açık · 125 W”); grup widget'ında grubun toplamı da yazar.

**Düzeltmeler**
- Bölgeler: konum ya da Google Konum Doğruluğu kapalıyken Android bölgeleri izleyemiyor, varışlar sessizce kaçıyordu. Ayarlar → Konum ve bölgeler (ve bölge otomasyonu düzenleyicisi) artık bunu söylüyor; Aç düğmesi tek dokunuşla açtırıyor.

## 2.21.1 — 30 Ekim 2026
**Yenilikler**
- Bölgeler: haritada bir alan çizin (eviniz, atölye); oraya varınca ya da ayrılınca otomasyon çalışsın — eve dönerken şofbeni açın, çıkınca her şeyi kapatın. Android'in bölge izlemesini kullanır; konumunuz telefonda kalır. Ayarlar → Konum ve bölgeler'den kurulur (konum eskiden Akıllı uyarılar'ın içindeydi).
- Kritik alarmda ara (Ayarlar): Kritik bir cihaz alarm çaldırınca seçtiğiniz kişiler bu telefonun hattından da aranır; alarm kapatılana ya da Telegram'dan “Gördüm” denene dek 2 dakika arayla en çok 3 kez. Arama uyandırmak içindir; ne olduğu aynı anda giden Telegram mesajında yazar.
- Kademeli haberde kişiye “Hemen”, yani alarm çalar çalmaz haber verilebilir.
- Sohbet: mesajlarda gönderen ve saat, yazıyor göstergesi, anlık dış sıcaklık; konum ayarlı değilse Konum ayarla düğmesi.

**Düzeltmeler**
- Çevrimdışı cihazın son güç değeri artık şimdiki değermiş gibi gösterilmiyor (sohbet, cihaz enerji kartı, saat).

## 2.18.0 — 2026-10-29
**Yeni**
- Sohbetle komut: cihazlarınıza düz cümleyle yazın; Telegram'da ya da uygulamadaki yeni sohbet ekranında (Cihazlar → sohbet simgesi). “salon ve mutfağı kapat”, “tüm ışıkları kapat”, “pompa açık mı”, “klima kaç watt” (şimdiki, bugünkü ve son 7 günden öğrenilen olağan tüketim), “kaç derece”, “akşam sahnesi”, “evdeyim” / “dışarıdayım”. Telegram'a /watt ve /sicaklik eklendi; /ac ve /kapat virgülle ayrılmış birden çok cihaz alır.
- Sohbet şablonları: yazı kutusunun altında tek dokunuşla gönderilen hazır mesajlar. Kendi şablonunuzu ekleyin, basılı tutarak düzenleyin ya da silin. Şablon kendiliğinden de çalışabilir: her gün belli saatte (seçilen günlerde) ya da bir olay olunca — cihaz açılınca/kapanınca, çevrimdışı olunca, güç bir değerin üstüne/altına çıkınca, dış sıcaklık, gün doğumu ya da batımı.

## 2.17.0 — 27 Ekim 2026
**Yenilikler**
- Uyarı kategorileri: her cihaz Kritik, Önemli ya da Normal'dir. Cihaz sayfasından seçebilir ya da Otomatik bırakabilirsiniz — bir olayında Alarm seçili cihaz Kritik, yalnız bildirim gönderen Önemli olur. Uyarılar sekmesi cihazları kategoriye göre süzer ve rozet gösterir; Uyarılar → Uyarı ayarları → Uyarı kategorileri'nden her kategori için alarmın sessiz saatlerde de çalıp çalmayacağı seçilir (önceden kritik işaretlenen cihazlar çalmaya devam eder).
- Otomasyonlar ve koşullu uyarılar bir kategoriyle tetiklenebilir: "kritik cihazlardan biri çevrimdışı olunca alarm çal".
- Gruplar: tek düğmeyle birden çok cihazı ya da kanalı açıp kapatın. Gruplar cihazların arasında görünür, otomasyonlarda kullanılabilir; widget, saat ve Telegram'da da (/on, /off, /status) çalışır.
- Cihaz kartlarını basılı tutup sürükleyerek sıralayın; TV'de OK'a basılı tutup yön tuşlarıyla taşıyın.
- GitHub'dan kurulan kopyalar yeni sürüm çıkınca haber verir; Google Play kopyaları Play'in uygulama içi güncellemesini kullanır.

**Düzeltmeler**
- SONOFF POWR316 (ve benzeri cihazlar) yeniden açılıp kapatılabiliyor.

## 2.16.0 — 23 Ekim 2026
**Yenilikler**
- Uygulama kısayolları: SwitchGuard simgesine basılı tutarak uygulamayı açmadan Evdeyim / Dışarıdayım arasında geçebilir ya da ilk üç sahnenizden birini çalıştırabilirsiniz. Sonuç kısa bir mesajla gösterilir ve geçmişe "Uygulama kısayolu" olarak yazılır.
- Bir haftalık kullanımdan sonra SwitchGuard bir kez Google Play puanı isteyebilir (yalnızca izleme açıkken ve alarm çalmıyorken; TV'de ve GitHub'dan kurulan kopyalarda hiç sorulmaz).

**Düzeltmeler**
- Uyarılar sekmesinde Evdeyim / Dışarıdayım'a basınca seçim kaydediliyor ama düğmeler ekranda değişmiyordu.

## 2.15.2 — 23 Ekim 2026
**Düzeltmeler**
- SONOFF MINIR3 gibi tek röleli cihazlar (ve bazı Micro, M5, T5 modelleri) artık 4 kanallı görünmüyor: bulut bunlar için 4 kanal bildiriyor, artık yalnızca gerçek kanallar gösteriliyor. Açıp kapatma eskisi gibi çalışıyor.

## 2.15.1 — 22 Ekim 2026
**Düzeltmeler**
- Konum donanımı olmayan cihazlara (bazı Android TV'ler ve tabletler) SwitchGuard yeniden kurulabiliyor. Konum yalnızca, isteğe bağlı olarak, gün doğumu/batımı ve sıcaklık kuralları için kullanılır.

## 2.15.0 — 22 Ekim 2026
**Akıllı uyarılar** (Uyarılar → Uyarı ayarları → Akıllı uyarılar)
- Elektrik kesintisi: izlenen cihazların hepsi aynı anda çevrimdışı olursa cihaz başına ayrı ayrı değil, tek bir "elektrik kesildi" uyarısı gelir; elektrik gelince süresiyle birlikte haber verilir. Yerinde prize takılı bırakılan bir telefon ya da tablet de elektrik algılayıcısı olabilir: bir dakika şarjdan çıkarsa kesinti sayılır, internet yokken bile (mesaj Telegram ile mobil veriden gider).
- Evde / Dışarıda ve tatil modu: evdeyken kritik olmayan cihazların alarmı bildirime döner; kurallar yalnızca dışarıdayken çalışabilir; tatilde her alarm çalar ve her sabah rapor gelir. Uyarılar sekmesinden, widget'tan, saatten ya da Telegram'dan değiştirilir.
- Anormal tüketim: her sabah dün, önceki iki haftayla karşılaştırılır; çok yüksek (arıza) ya da çok düşük (neredeyse hiç çalışmamış dondurucu) tüketim bildirilir. İsteğe bağlı aylık bütçe.
- Her pazartesi 09:00'da haftalık rapor: kesintiler, alarmlar ve tepki süresi, bağlantı kopmaları ve tüketim, önceki haftayla karşılaştırmalı.

**Telegram**
- Komutlar: /durum, /gordum, /ac ad, /kapat ad, /sahne ad, /evde, /disarida. Alarm mesajındaki "Gördüm" düğmesi alarmı üstlenir.
- Kademeli haber: N dakika sonra bir kişiye, hâlâ kimse ilgilenmediyse M dakika sonra başka birine.
- Bekçi: sabitlenmiş bir mesaj SwitchGuard'ın çalıştığını gösterir; telefon durursa karşı taraf bunu anlar.

**Otomasyon**
- Yeni tetikleyiciler: gün doğumu ve gün batımı (kaydırmalı), şundan sıcak / şundan soğuk (dış sıcaklık Open-Meteo'dan) ve gücün en az N dakika eşiğin üstünde/altında kalması.
- Sınırlar: yalnızca belirli saat ve günlerde, yalnızca evde ya da dışarıdayken ve "başka bir cihaz açık/kapalıysa".
- Sahneler: tek dokunuşla birden çok cihazı aç/kapat (widget, saat ve Telegram'dan da).

**Enerji**
- Cihaz başına kWh fiyatı; tek zamanlı ya da üç zamanlı (gündüz / puant / gece) tarife.
- Bekleme tüketimi: cihazın hiç altına inmediği güç ve aylık maliyeti.
- Raporlar yenilendi: günlük özet, haftalık rapor ve enerji raporu uygulamada, PDF'te ve Telegram'da aynı düzende — özet kartları, grafik, sade dille öne çıkanlar, "ne yapmalı", ayrıntılar ve terimler.
- Haftalık raporda her cihazın Wi-Fi sinyali ve neden koptuğu.

**Yeni**
- Cihaz widget'ı: bir cihazı ya da kanalı tek dokunuşla açıp kapatır.
- Wear OS saat uygulaması: alarm bilekte, kapatma, cihaz açıp kapatma ve sahne çalıştırma.

## 2.14.0 — 21 Ekim 2026
**Enerji geçmişi ve rapor**
- Enerji ölçen cihazların sayfasında Gün · Ay · Yıl seçilerek geçmiş tüketim görülür; oklarla önceki günlere, aylara, yıllara gidilir. Grafik günde saat saat, ayda gün gün, yılda ay ay gösterir; bir çubuğa dokununca o dilimin tüketimi, en yüksek gücü ve maliyeti yazılır.
- Her dönem için toplam, ortalama güç, en yüksek güç (zamanıyla), günlük/aylık ortalama ve en çok tüketen saat/gün/ay.
- kWh fiyatı girilirse tahmini maliyet gösterilir.
- Rapor al: seçili dönem PDF (yazdırmak, paylaşmak) ya da CSV (Excel) olarak kaydedilir. Raporda özet, grafik, her saat/gün/ay için tüketim, pay, ortalama ve en yüksek güç, zirve anı, ölçülen süre, maliyet ve anahtarın kaç kez açılıp ne kadar açık kaldığı bulunur.

**Güvenlik**
- eWeLink bölgesi yalnızca bilinen sunuculardan (eu, us, as, cn) biri olabilir; giriş bilgileri başka bir sunucuya gönderilemez.
- Wi-Fi ile başka cihaza aktarmada gelen veri boyutu sınırlandı; bozuk ya da kötü niyetli bir gönderici uygulamanın belleğini dolduramaz.

**Altyapı**
- Android 17 (API 37) hedefleniyor; derleme araçları ve kütüphaneler güncellendi (AGP 9.4, Kotlin 2.4, Compose 2026.09).

## 2.13.0 — 17 Ekim 2026
**Uyarıların kendi sekmesi var**
- Menü artık Cihazlar · Uyarılar · Otomasyon · Geçmiş · Ayarlar. SwitchGuard'ın asıl işi uyarmak; uyarıyla ilgili her şey tek yerde:
  - durum kartı: "Alarm hazır", izleme kapalı ya da alarmı engelleyebilecek ayarlar; Test alarmı düğmesi;
  - cihaz uyarıları: her cihazın hangi değişiklikte alarm ya da bildirim verdiği (kritik cihazlar işaretli); dokununca o cihazın uyarı kuralları açılır;
  - koşullu uyarılar: cihaz bir süre açık ya da kapalı kalınca veya gücü değişince uyar;
  - uyarı ayarları: Alarm, Sessiz saatler ve İkinci kişiye haber ver, Ayarlar'dan buraya taşındı.
- Otomasyon sekmesinde artık yalnızca cihazı açan ya da kapatan kurallar var. Yeni koşullu uyarı varsayılan olarak alarm çalar.

**İzleme**
- Anlık bağlantı çalışırken tek bir başarısız bulut kontrolü (ör. ağ değişiminde tek bir zaman aşımı) artık "İnternet yok" göstermiyor; kontrol 15 sn, 30 sn, 1 dk ve 2 dk sonra yeniden deneniyor. Önceden koruma kartı, alarmlar gelmeye devam etse de 5 dakikaya kadar sorun gösteriyordu.
- Yalnızca kendisiyle paylaşılmış cihazları olan hesaplar (ör. ikinci cihazda kullanılan hesap) artık 30 saniyede bir kontrol yerine anlık bağlantıyla izleniyor.

## 2.12.3 — 17 Ekim 2026
**Düzeltmeler**
- Günlük özet: izleme kapalıyken uygulamadan açılıp kapatılan cihaz (ya da demo kapatılıp yeniden açılınca demo cihazı) bütün gün açık sayılabiliyordu. Bu değişiklikler de artık kaydediliyor.

## 2.12.2 — 17 Ekim 2026
**Düzeltmeler**
- Ayarlar → Günlük özet → "Bugünün özetini şimdi göster" özeti küçük bir pencerede açıyor. Önceden bildirim gönderiyordu; telefonda durum çubuğunda yalnızca simge görünüyor, TV'de hiç görünmüyordu.
- Otomasyonlar: "açıkken gücü düşerse" otomasyonunda "açıldıktan sonra bekle" 0 dakikaysa, düzenleyici açılınca 2 dakika görünüyor ve Kaydet'e basılınca 2 olarak kaydediliyordu. Kayıtlı 0 artık korunuyor.

## 2.12.1 — 16 Ekim 2026
**Düzeltmeler**
- TV: saat seçimi (sessiz saatlerin başlangıcı ve bitişi, günlük özet saati, cihaz zamanlayıcıları) artık kumandayla yapılabiliyor. Sistemin saat kadranı kumandayla kullanılamıyordu; TV'de uygulama artık kendi saat seçicisini gösteriyor: yukarı ve aşağı saati ya da dakikayı değiştirir, saatteyken OK dakikaya geçer, dakikadayken OK kaydeder, Geri tuşu vazgeçer. Telefon ve tablette alışılmış saat penceresi kalıyor.
- TV: telefondan alma adımları artık Ayarlar → Yedekleme ve aktarım → Başka cihaza aktar yolunu gösteriyor.

## 2.12.0 — 15 Ekim 2026
**Yeni görünüm**
- Cihazlar ekranı artık bir akıllı ev uygulaması gibi: cihazlar ızgarada kutucuklar halinde (telefonda satırda iki tane). Her kutucukta cihazın neyi kontrol ettiğine uyan bir simge (ışık, su ya da pompa, dondurucu, ısıtma, fan, kapı, priz; adından tahmin ediliyor), durumu, gücü ve yuvarlak bir güç düğmesi var. Açık cihazın kutucuğu SwitchGuard yeşiliyle parlıyor; çevrimdışı cihaz soluk ve kırmızı noktalı görünüyor.
- Çok kanallı cihazlar (4CH, SPM, DualR3) her kanal için ayrı düğmesi olan geniş bir kutucukla gösteriliyor; cihazı açmadan istediğiniz kanalı açıp kapatabilirsiniz. Güç ölçen kanallar watt değerini de gösteriyor.
- En üstteki koruma kartı izlemenin canlı olup olmadığını, kaç cihazın açık ya da çevrimdışı olduğunu ve toplam gücü gösteriyor.
- Cihaz sayfası: ortada büyük bir güç düğmesi (çok kanallı cihazlarda büyük kanal düğmeleri), üstünde bağlantı, izleme ve güç bilgisi.
- Otomasyonlar "Eğer … / O zaman …" diye okunuyor; eylemin renkli simgesi yanında.
- Otomasyon düzenleyici açılır listeler yerine cihaz kartları, olay ve işlem kutucukları, numaralı kanal düğmeleri ve dakikalar için − / + kullanıyor; Kaydet'in üstünde "Eğer / O zaman" özeti var.
- Geçmiş'te her olayın simgesi renkli bir daire içinde: alarmlar kırmızı, bildirimler turkuaz.
- Tam ekran alarmda zilin çevresinden dışa yayılan halkalar var.
- Uygulama renklerini artık duvar kâğıdından almıyor, açık ve koyu temada SwitchGuard'ın kendi renklerini kullanıyor; her telefonda aynı görünüyor.

**Daha sade ayarlar**
- Ayarlar artık kısa bir kategori listesi: Hesaplar, Alarm, Sessiz saatler, İkinci kişiye haber ver, Günlük özet, İzleme, İzinler, Yedekleme ve aktarım, Dil, Yardım ve hakkında. Birine dokununca kendi sayfası açılıyor. Her satırda tek satırlık bir özet var, örneğin turuncu renkte "2 izin eksik".
- Ayarlar sekmesine yeniden dokununca listeye dönülüyor. TV'de kumanda, açtığınız satıra geri geliyor.

**Cihazları düzenle**
- Kart boyutu artık "Küçük kart" (yarım satır) ya da "Büyük kart" (tam satır). Çok kanallı cihazlar büyük, diğerleri küçük başlıyor.

## 2.11.0 — 14 Ekim 2026
**İkinci kişiye haber ver (Telegram)**
- Alarm seçtiğiniz süre (2, 5, 10, 15 ya da 30 dakika) içinde kapatılmazsa seçtiğiniz kişilere ya da aile grubunuza Telegram mesajı gidiyor; alarm kapatılınca da "kapatıldı" mesajı gidiyor. Gece telefon başka odada kalsa bile evdeki biri ya da komşunuz haberdar oluyor (Ayarlar → Alarm → İkinci kişiye haber ver).
- Mesajları sizin oluşturduğunuz Telegram botu gönderiyor; arada başka sunucu yok ve ücretsiz. Kurulum pencereniz adım adım götürüyor: BotFather'dan bot oluşturma, anahtarı deneme, kişilerin bota Başlat'a dokunması, "Kişileri bul", deneme mesajı.
- Test alarmları kimseye mesaj göndermiyor. İnternet yoksa dakikada bir yeniden deneniyor; her deneme ve hata Geçmiş'te görünüyor.

**TV: anahtarları telefondan girin**
- TV'de App ID/Secret, Tuya Access ID/Secret ve Telegram bot anahtarı alanlarının yanında "Telefondan gir" düğmesi var. TV bir QR kodu gösteriyor; telefonun kamerasıyla okutup açılan sayfaya anahtarları yapıştırıyorsunuz, kumandayla uzun anahtar yazmanız gerekmiyor. Telefonda SwitchGuard kurulu olması gerekmiyor.
- Bilgiler telefonun tarayıcısında QR koddaki tek seferlik anahtarla şifreleniyor ve doğrudan TV'ye gidiyor; ev ağınızdan çıkmıyor.

## 2.10.2 — 14 Ekim 2026
**İkiz uygulama uyarısı**
- Telefonun Çift uygulama (ikiz uygulama) özelliğiyle açılmış ikinci bir SwitchGuard kopyası artık fark ediliyor. Yan yana çalışan iki kopya her alarmı iki kez çalar, aynı eWeLink hesabını kullanınca birbirinin oturumunu kapatır; Xiaomi telefonlarda izinler de kapalı görünür. İkiz kopyada "Bu, SwitchGuard'ın ikinci kopyası", ana kopyada "Telefonda ikinci bir SwitchGuard var" uyarısı çıkıyor ve nasıl kaldırılacağını anlatıyor. İki kopyayı bilerek kullananlar uyarıyı kapatabilir.
- Xiaomi, OPPO, realme, OnePlus, Samsung ve vivo ikiz uygulamaları ile Android 14+ klon profili ve özel alan tanınıyor.

**Test alarmı**
- Test alarmı artık sesli ya da sessiz (yalnızca ekran) çalabiliyor. Sessiz testte ses ve titreşim olmuyor; gece kimseyi uyandırmadan alarm ekranını ve bildirimi görebilirsiniz.
- "10 saniye sonra çal" seçeneği: bu sürede telefonu kilitleyip alarm ekranının kilit ekranında açıldığını görebilirsiniz. TV'de başka bir uygulamaya geçip alarmın onun üstüne geldiğini görebilirsiniz.
- Sessiz test sürerken gerçek bir alarm gelirse ses yine çalıyor.

## 2.10.1 — 13 Ekim 2026
**Xiaomi telefonlar**
- Xiaomi (MIUI / HyperOS), tam ekran izni açık olsa bile "Kilit ekranında görüntüle" ve "Arka planda çalışırken yeni pencereler açın" izinleri kapalıyken alarm ekranının kilit ekranında açılmasını engelliyor. Uygulama artık bu iki izni okuyor, "Alarm size ulaşmayabilir" kartında, Ayarlar'da ve ilk kurulumda gösteriyor; "Düzelt" düğmesi doğrudan Xiaomi'nin "Diğer izinler" sayfasını açıyor.
- Otomatik başlatmanın açık olup olmadığı Xiaomi'de artık okunuyor; "Yaptım" diye onaylamanız gerekmiyor.

**Alarm sesi**
- Alarm çalarken telefonun ses tuşları artık alarmın sesini ayarlıyor (SwitchGuard ekranı açıkken); önceden medya sesini değiştiriyordu.
- "Alarm tam seste çalsın" açıkken, alarm çalarken sesi kısarsanız alarmı kapatınca alarm sesi eski seviyesine dönüyor. Önceden ses zaten en yüksekteyse kısık kalıyor, telefonun saat alarmı da kısık çalıyordu.

**TV**
- Ana ekranda kumandayla kartın içindeki aç/kapa anahtarına ve "4 kanal" satırına gidilebiliyor; önceden odak bunları atlıyor, Tamam tuşu her zaman cihazın sayfasını açıyordu. Cihaz sayfası artık kartın başlığından açılıyor.
- Anahtara basınca odak yerinde kalıyor (önceden yan menüye atlıyordu).
- Cihaz sayfasından dönünce odak aynı karta dönüyor.

**Telefon ve tablet**
- Cihaz sayfasından dönünce liste en başa atlamıyor; kaydırma konumu ve açık kanal grupları korunuyor.

## 2.10.0 — 12 Ekim 2026
**Takip eden alarm**
- Düzelmezse yeniden çal: alarmı kapattıktan sonra cihaz alarmı çaldıran durumda kalırsa (hâlâ kapalı, hâlâ açık ya da kopuk) alarm 10, 30 veya 60 dakikada bir yeniden çalar (Ayarlar → Alarm). Cihaz normale dönünce, izlenmeyince ya da o olay artık alarm vermeyince hatırlatma kendiliğinden biter.

**Yedek ve geçmiş**
- Şifreli yedek: kuralları, otomasyonları, ayarları ve Tuya ile eWeLink anahtarlarınızı şifreli bir dosyaya kaydedin, yeni telefonda geri yükleyin (Ayarlar → Yedekleme). Giriş oturumları dosyaya hiçbir zaman yazılmaz. Geri yüklemeden önce dosyanın içeriğinin özeti gösterilir.
- Geçmişi Excel ya da Google E-Tablolar'da doğrudan açılan bir CSV dosyası olarak dışa aktarın: son 24 saat, 7 gün, 30 gün ya da tümü; tüm cihazlar ya da seçili cihaz (Geçmiş → Dışa aktar).

**Bir bakışta**
- Ana ekran widget'ı: izlemenin çalışıp çalışmadığını gösterir; alarm çalarken kırmızı, sorun varken turuncu olur.
- Hızlı Ayarlar kutucuğu: izlemeyi bildirim panelinden açıp kapatın (telefon kilitliyse önce kilidi açmanız istenir).

**Kalite ve gizlilik**
- Uygulama anahtarları ve giriş token'ları artık telefonun güvenli donanımında tutulan bir anahtarla (Android Keystore) şifreleniyor. Mevcut değerler kendiliğinden şifrelenir.
- Uygulama çökerse ayrıntılar telefonda saklanır. "Hata raporu gönder" (Ayarlar → Hakkında) bunları ve tanılama bilgilerini içeren bir e-posta hazırlar; siz göndermeden hiçbir şey paylaşılmaz.
- İngilizce metinlerde tekil/çoğul doğru kullanılıyor ("1 device", "2 devices").
- Çok cihazla daha hızlı: ayarlar her canlı güncellemede yeniden okunmuyor.
- Otomatik denetimler (birim testleri, lint, derleme) ve şifreleme, alarm bildirimi ile ses yükseltme için cihaz üstü testler.

## 2.9.0 — 11 Ekim 2026
**Sessizce susmayan alarm**
- Kritik cihaz: cihaz sayfasındaki yeni anahtar, o cihazın alarmlarını sessiz saatlerde de çaldırır (ör. gece çalışan bir taşma sensörü).
- İzleme kesintiye uğradıysa (telefon SwitchGuard'ı durdurdu ya da telefon kapalıydı) aradaki süre Geçmiş'e yazılır ve bildirim gelir; çünkü o sürede olan değişiklikler kaçırılmış olabilir. Telefon izlemeyi kapatırsa bir bekçi onu yeniden başlatır.
- SwitchGuard cihazlarınızı uzun süre göremezse (internet yok, bulut hatası, oturum düştü) 10 dakika sonra uyarı verir (Ayarlar → İzleme'den değiştirilebilir); izleme düzelince de haber verir.
- Bekleyen "koptu" alarmları ve otomasyon süreleri ("N dakikadır açık", gecikmeli eylemler) artık izleme yeniden başlasa ya da uygulama güncellense de kaybolmuyor.
- eWeLink'ten nadiren, yanıltıcı bir "başka cihazda giriş yapıldı" mesajıyla çıkış yapılması düzeltildi: uygulama ile izleme oturumu artık aynı anda yenilemiyor ve eWeLink sunucusunun geçici hataları çıkış yaptırmıyor.

**Gerçek bir alarm ekranı**
- Telefon kilitliyken ya da ekran kapalıyken alarm, büyük "Alarmı kapat" düğmeli tam ekran bir alarm sayfasıyla açılır (Android 14 ve sonrasında bir kez izin istenir).
- Alarm tam seste çalar ve müziği/videoyu duraklatır; alarmı kapatınca alarm ses seviyeniz eski haline döner (Ayarlar → Alarm → Alarm tam seste çalsın).
- Geçmiş, alarmın ne zaman ve ne kadar sürede kapatıldığını (tepki süresi) gösterir.
- Ana ekrandaki yeni kart, alarmın size ulaşmasını engelleyebilecek telefon ayarlarını gösterir: bildirimler kapalı, alarm bildirimleri kısılmış, Rahatsız Etmeyin tamamen sessiz, alarm sesi sıfır, pil kısıtlaması, tam ekran ya da otomatik başlatma izni eksik. Her birinin tek dokunuşla düzeltmesi var. Kart yalnızca bir sorun varken görünür.

**Tablet ve Android TV**
- Tablet ve Chromebook: yan gezinme çubuğu, ızgara halinde cihazlar ve rahat okunan genişlik.
- Android TV: SwitchGuard TV başlatıcısında görünür, her yerde kumandayla kullanılır ve koyu tema kullanır. Alarm, o an açık olan her şeyin üstüne çıkar ve kapatılana kadar geri gelir.
- Kurulumunuzu telefondan TV'ye ya da tablete Wi-Fi üzerinden 6 haneli kodla aktarın (Ayarlar → Başka cihaza aktar). eWeLink girişleri kopyalanmaz: her cihazın kendi eWeLink hesabı olmalıdır.
- eWeLink girişi TV kumandasıyla yapılabilir; çevrimiçi/çevrimdışı etiketleri Türkçe.

**Lisans**
- Kaynak kodun lisansı GPL-3.0'dan PolyForm Noncommercial 1.0.0'a geçiyor: kişisel ve ticari olmayan kullanım serbest kalıyor, kodu satmak veya ticari amaçla kullanmak yasak. 2.8.3 ve önceki sürümler GPL-3.0 altında kalır. Resmi sürümleri işletmeler dahil herkes kullanmaya devam edebilir.

## 2.8.3 — 4 Ekim 2026
**Bakım**
- Google Play'in eski bulduğu bir iç kütüphane güncellendi (androidx.fragment 1.1.0 → 1.9.1, Google Play hizmetleri üzerinden geliyordu). Görünür bir değişiklik yok.

## 2.8.2 — 3 Ekim 2026
**Daha fazla telefon markası için arka planda başlatma yardımı**
- Xiaomi'nin yanı sıra Samsung, Huawei/Honor, Oppo/Realme/OnePlus, Vivo/iQOO, Tecno/Infinix ve Asus telefonlarda da Ayarlar → İzinler'de "Arka planda başlatma" satırı var: markaya özel talimat ve doğru ayar ekranına kısayol.
- Aynı kart kurulum sihirbazının izinler adımında da gösteriliyor; böylece izleme telefon yeniden başlayınca sürer ve telefon uygulamayı uyutmaz.
- Markanın ayar ekranı açılamazsa uygulama bilgi sayfası açılır.

## 2.8.1 — 3 Ekim 2026
**Paylaşılan Tuya cihazları için ipucu**
- Tuya bağlantı penceresinde artık şu not var: size yalnızca paylaşılmış cihazlar görünmeyebilir; cihaz sahibinin sizi Smart Life'ta ev üyesi olarak eklemesi gerekir (Ben → Ev Yönetimi → Üye Ekle).
- Tuya bağlanıp hiç cihaz bulunamazsa pencere kapanmaz; nedenleri ve ev üyeliği ipucu gösterilir.
- Cihaz listesi boşken Tuya bağlıysa aynı ipucu listede de görünür.

## 2.8.0 — 1 Ekim 2026
**Hesap olmadan deneme (demo)**
- Kurulumda yeni **"Hesap olmadan dene (demo)"** seçeneği; Ayarlar → Hesap'ta **Demo cihazlar** anahtarı.
- Tüm özellikleriyle üç sanal cihaz: güç ölçen dondurucu prizi, kanal başına güç ölçen 4 kanallı pompa paneli ve bahçe ışığı.
- Demo cihazın sayfasında **olay canlandırma**: dışarıdan aç/kapat, bağlantıyı kopar/geri getir, kanalın gücünü düşür. Kurallar, alarm, otomasyonlar, geçmiş ve enerji gerçek cihazdaki gibi çalışır.
- İki örnek otomasyon: "Pompa durdu" (alarm) ve "Bahçe ışığı açık kaldı" (bildirim).
- Demo cihazlar ücretsiz sürümün tek cihaz sınırına sayılmaz.
- Kurulumda **"Şimdilik atla"**: hesap bağlamadan uygulamaya göz atılabilir.
- **Test alarmı** artık izleme kapalıyken de çalışır.

## 2.7.0 — 1 Ekim 2026
**Cihazları düzenleme**
- Cihazlar ekranında **Cihazları düzenle** modu (üstteki ayar simgesi ya da bir karta uzun basarak).
- **Öncelikli cihazlar:** yıldızla işaretlenen cihazlar her zaman en üstte, "Öncelikli" başlığı altında.
- **Sıralama:** yukarı/aşağı oklarla cihazların yeri değiştirilebilir.
- **Küçük / büyük kart:** küçük kart tek satırda ad, durum, güç ve aç/kapa anahtarını gösterir.
- **Kategoriler:** "Rögarlar", "Aydınlatma" gibi kategoriler oluşturma, yeniden adlandırma, sıralama, silme; cihazları kategorilere atama; başlığa dokunarak grubu katlama.

## 2.6.2 — 1 Ekim 2026
- eWeLink ve Tuya için **resimli kurulum rehberleri** (Türkçe/İngilizce, GitHub'da).
- Ayarlar → Hakkında'ya rehber bağlantıları; kurulum sihirbazına "Resimli rehberi aç" düğmesi.
- Düzeltme: durum kartında ara sıra görünen "Güncellendi: … saniye **sonra**" yazısı.
- Enerji notu markadan bağımsız hale getirildi.

## 2.6.1 — 1 Ekim 2026
- İlk kurulumda **"Cihazlarınız nerede?"** adımı: eWeLink ya da Tuya / Smart Life yolu.
- Tuya için adım adım Cloud projesi rehberi ve bağlantı adımı.
- **Güç düşüşü alarmı** artık tek kanallı güç ölçerli prizlerde de çalışıyor (Tuya prizler, eWeLink POW).
- Gizlilik politikası Tuya'yı kapsayacak şekilde güncellendi.

## 2.6.0 — 1 Ekim 2026
**Tuya / Smart Life desteği**
- Smart Life ve Tuya Smart cihazları, kullanıcının kendi ücretsiz Tuya Cloud projesiyle izlenir.
- Tuya mesaj servisi (Pulsar) ile **1 saniyenin altında** anlık alarm.
- eWeLink ve Tuya cihazları aynı listede; alarm, kural, otomasyon ve geçmiş ikisinde de aynı.
- Tuya deneme süresi dolarsa ya da anahtarlar hatalıysa uyarı.
- Ayarlar → Hesap → Tuya / Smart Life bağlantı ekranı.

## 2.5.2 — 1 Ekim 2026
- Ayarlar → Hakkında → **İletişim ve geri bildirim** (switchguardapp@gmail.com).

## 2.5.1 — 1 Ekim 2026
- **Geçmiş seçili dilde** gösteriliyor; eski kayıtlar da otomatik çevrildi.
- Dil değişince yeni bildirimler de hemen yeni dilde.

## 2.5.0 — 1 Ekim 2026
- Uygulama içi **dil seçimi**: Telefonun dili / English / Türkçe.

## 2.4.0 — 1 Ekim 2026
- Yeni otomasyon: **"Açıkken gücü şunun altına düşerse"** (SONOFF SPM-4Relay / DUALR3 kanalları için); açılış payı ve süre ayarı.

## 2.3.1 — 30 Eylül 2026
- Düzeltme: bazı App ID'lerde anlık bağlantı kurulamıyor ve kısa açılıp kapanmalar kaçıyordu.
- Geçmiş sekmesinde görülmemiş olay rozeti.
- Xiaomi telefonlar için "Otomatik başlatma" ayarı; uygulama açılınca izleme servisi gerekirse yeniden başlar.

## 2.3.0 — 30 Eylül 2026
- **SwitchGuard Pro** (Google Play üzerinden tek seferlik satın alma): ücretsiz sürüm 1 cihazı, Pro tüm cihazları izler.
- Düzeltme: diğer sekmelerden geri tuşu Cihazlar'a döner.

## 2.2.0 — 30 Eylül 2026
- **Cihaza özel alarm sesi.**
- eWeLink oturumu başka telefonda açılınca **"İzleme durdu — oturum kapandı"** uyarısı.
- Açık kaynak lisans (GPL-3.0).

## 2.1.0 — 29 Eylül 2026
- **Enerji izleme:** güç, gerilim, akım; günlük/aylık tüketim ve 7 günlük grafik.
- **Otomasyonlar:** "şu süre açık/kapalı kalınca", güç eşikleri, cihaz aç/kapa, alarm/bildirim.
- eWeLink **cihaz zamanlayıcıları** ve **günlük özet** bildirimi.
- Çok kanallı cihazlarda kanallar açılır/kapanır özet satırında.
- Düzeltme: uygulamadan aç/kapa sonrası durumun eski değere dönmesi.

## 2.0.1 — 29 Eylül 2026
- Düzeltme: koyu temada okunamayan yazılar.

## 2.0.0 — 29 Eylül 2026
**SwitchGuard**
- Yeni ad ve Material 3 tasarım; Türkçe ve İngilizce.
- eWeLink WebSocket ile **anlık izleme**, kopukluğa karşı periyodik yedek kontrol.
- Cihaz başına kurallar (alarm / bildirim / yok), sessiz saatler, kısa kopmaları yok sayma.
- Uygulamadan aç/kapa, olay geçmişi, logo ve mağaza görselleri.

## 1.0 — 29 Eylül 2026
- İlk sürüm ("eWeLink Alarm"): eWeLink cihazlarının aç/kapa ve çevrimiçi durumunu izleyip alarm çalan basit uygulama.
