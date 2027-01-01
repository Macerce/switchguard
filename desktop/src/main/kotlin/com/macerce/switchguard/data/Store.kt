package com.macerce.switchguard.data

import com.macerce.switchguard.core.Automation
import com.macerce.switchguard.core.ChatTemplate
import com.macerce.switchguard.core.Cloud
import com.macerce.switchguard.core.Demo
import com.macerce.switchguard.core.DeviceCategory
import com.macerce.switchguard.core.DeviceGroup
import com.macerce.switchguard.core.DeviceLayout
import com.macerce.switchguard.core.DeviceParser
import com.macerce.switchguard.core.DeviceRules
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.EwelinkRegion
import com.macerce.switchguard.core.Presence
import com.macerce.switchguard.core.Scene
import com.macerce.switchguard.core.Tariff
import com.macerce.switchguard.core.QuietHours
import com.macerce.switchguard.core.Recipient
import com.macerce.switchguard.desktop.Log
import com.macerce.switchguard.desktop.data.SecretCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption

/**
 * Uygulamanın tüm kalıcı ayar ve durumu. Telefondaki `Store` ile aynı özellik adları, türleri, varsayılanları ve
 * JSON anahtarları; saklama `SharedPreferences` yerine tek bir JSON dosyası ([file]).
 *
 * Bellekte bir [JSONObject] tutulur; okuma ve yazmaların hepsi tek kilit altındadır (arayüz ve izleme iş
 * parçacıkları birlikte kullanır). Her yazma, bütün içeriği geçici dosyaya yazıp atomik taşıma ile asıl dosyanın
 * yerine koyar, sonra [version]'ı artırır; arayüz [version] değiştikçe yeniden çizilir.
 *
 * Gizli alanlar ([SECRET_KEYS]) diske yalnızca [secrets] ile kodlanmış olarak yazılır.
 */
class Store internal constructor(
    private val file: Path,
    private val secrets: SecretCodec,
    /** Bozuk dosyanın yedek adındaki zaman damgası; testler sabitleyebilsin diye ayrı verilir. */
    private val clock: () -> Long,
) {
    constructor(file: Path, secrets: SecretCodec) : this(file, secrets, System::currentTimeMillis)

    private val lock = Any()

    /** Anahtar → çözülemeyen saklı gizli değer ([secret]); değer değişince (yeni giriş) yeniden denenir. */
    private val undecodable = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val root: JSONObject = load()

    init {
        // Kaldırılan kamera özelliğinin kayıtları (adres ve şifreler) diskte kalmasın.
        if (REMOVED_KEYS.any { root.has(it) }) { REMOVED_KEYS.forEach { root.remove(it) }; persist() }
    }

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version

    // --- Depolama ---

    /**
     * Dosyayı okur. Yalnızca gerçek bir ayrıştırma hatası (JSON değil, üst düzey nesne değil) dosyayı kenara
     * alıp boş başlatır. Okuma hatası (kilitli ya da geçici okunamayan dosya) iyi bir dosyayı yok etmesin diye
     * birkaç kez denenir, sonra IOException olarak dışarı atılır; hiçbir durumda boş başlanıp asıl dosyanın
     * üzerine yazılmaz.
     */
    private fun load(): JSONObject {
        val bytes = try {
            readWithRetry()
        } catch (_: NoSuchFileException) {
            return JSONObject() // ilk açılış
        }
        return try {
            JSONObject(String(bytes, UTF_8).let { if (it.startsWith(BOM)) it.substring(1) else it })
        } catch (e: JSONException) {
            quarantine(e)
            JSONObject()
        }
    }

    private fun readWithRetry(): ByteArray {
        var attempt = 1
        while (true) {
            try {
                return Files.readAllBytes(file)
            } catch (e: NoSuchFileException) {
                throw e
            } catch (e: IOException) {
                if (attempt >= READ_ATTEMPTS) throw e
                Log.w(TAG, "reading $file failed ($e), retrying")
                try {
                    Thread.sleep(READ_RETRY_DELAY_MS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw e
                }
                attempt++
            }
        }
    }

    /** Ayrıştırılamayan dosyayı incelenebilsin diye kenara alır. Taşınamazsa fırlatır: asıl dosya korunur. */
    private fun quarantine(cause: JSONException) {
        val backup = file.resolveSibling("${file.fileName}.corrupt-${clock()}")
        try {
            Files.move(file, backup, REPLACE_EXISTING)
        } catch (e: IOException) {
            throw IOException("$file is not valid JSON ($cause) and could not be moved to $backup; leaving it untouched", e)
        }
        Log.w(TAG, "$file is not valid JSON ($cause); moved to $backup, starting empty")
    }

    /** [lock] altında çağrılır. Yazılamazsa bellekteki durum geçerli kalır; sonraki yazma her şeyi yeniden yazar. */
    private fun persist() {
        val tmp = file.resolveSibling("${file.fileName}.tmp")
        try {
            Files.createDirectories(file.toAbsolutePath().parent)
            val buf = ByteBuffer.wrap(root.toString(2).toByteArray(UTF_8))
            FileChannel.open(tmp, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE).use { ch ->
                while (buf.hasRemaining()) ch.write(buf)
                ch.force(true) // elektrik kesilirse taşıma sonrası boş dosya kalmasın
            }
            try {
                Files.move(tmp, file, ATOMIC_MOVE, REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tmp, file, REPLACE_EXISTING)
            }
        } catch (e: IOException) {
            Log.w(TAG, "could not write $file: $e")
            runCatching { Files.deleteIfExists(tmp) }
        }
    }

    /** Alanları değiştirir, diske yazar, sürümü artırır; hepsi tek kilit altında. */
    private fun edit(block: JSONObject.() -> Unit): Unit = synchronized(lock) {
        root.block()
        persist()
        _version.value++
    }

    private fun str(key: String, def: String = "") = synchronized(lock) { root.optString(key, def) }
    private fun strOrNull(key: String): String? = synchronized(lock) { if (root.isNull(key)) null else root.optString(key) }
    private fun bool(key: String, def: Boolean) = synchronized(lock) { root.optBoolean(key, def) }
    private fun int(key: String, def: Int) = synchronized(lock) { root.optInt(key, def) }
    private fun long(key: String, def: Long) = synchronized(lock) { root.optLong(key, def) }

    /**
     * Gizli alanı açar. DPAPI bazen bir anlık çözemeyebilir (ör. oturum açılışında profil henüz hazır değil): "çıkış
     * yapılmış" sayılmadan önce kısa bir bekleyişten sonra bir kez daha denenir; yine olmazsa boş döner ve günlüğe
     * yalnızca anahtar adı yazılır. Kalıcı olarak çözülemeyen değer (ör. başka bilgisayardan kopyalanmış) hatırlanır:
     * her okumada yeniden beklenmez, günlüğe bir kez yazılır.
     */
    private fun secret(key: String): String {
        check(key in SECRET_KEYS) { "$key is not a secret key" }
        val stored = str(key)
        if (stored.isEmpty()) return ""
        secrets.decode(stored)?.let { return it }
        if (undecodable[key] == stored) return ""

        try {
            Thread.sleep(SECRET_RETRY_DELAY_MS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        secrets.decode(stored)?.let { return it }
        undecodable[key] = stored
        Log.w(TAG, "could not decode secret '$key'")
        return ""
    }

    private fun setSecret(key: String, plain: String) {
        check(key in SECRET_KEYS) { "$key is not a secret key" }
        edit { if (plain.isEmpty()) remove(key) else put(key, secrets.encode(plain)) }
    }

    // --- Yedek (masaüstü) ---

    /**
     * [keys] içindeki ayarların taşınabilir kopyası (yedek dosyası için): değerler saklandığı türle; gizli alanlar
     * çözülmüş düz metin (yedek dosyasının kendisi şifrelidir, DPAPI başka bilgisayarda açılmaz). Olmayan anahtar yazılmaz.
     */
    fun exportSettings(keys: Set<String>): JSONObject = synchronized(lock) {
        val out = JSONObject()
        for (k in keys) {
            if (!root.has(k)) continue
            if (k in SECRET_KEYS) secret(k).takeIf { it.isNotEmpty() }?.let { out.put(k, it) } else out.put(k, root.get(k))
        }
        out
    }

    /**
     * Geri yükleme: [keys] ∪ [clear] anahtarları silinir, sonra [values] içindeki [keys] anahtarları yazılır (gizliler
     * bu bilgisayarın [secrets]'ı ile yeniden kodlanır). Tek kilit, tek dosya yazımı: yarım kalmış bir karışım olmaz.
     */
    fun replaceSettings(values: JSONObject, keys: Set<String>, clear: Set<String>): Unit = edit {
        (keys + clear).forEach { remove(it) }
        // Bellekteki canlı durum da geçersiz (bkz. [snapshots]).
        liveSnapshots = null
        snapshotPending?.cancel(false)
        snapshotPending = null
        for (k in keys) {
            if (!values.has(k) || values.isNull(k)) continue
            val v = values.get(k)
            if (k in SECRET_KEYS) v.toString().takeIf { it.isNotEmpty() }?.let { put(k, secrets.encode(it)) } else put(k, v)
        }
    }

    // --- Hesap ---
    var appId: String
        get() = str("appId")
        set(v) = edit { put("appId", v.trim()) }
    var appSecret: String
        get() = secret("appSecret")
        set(v) = setSecret("appSecret", v.trim())
    var redirectUrl: String
        get() = str("redirectUrl", DEFAULT_REDIRECT)
        set(v) = edit { put("redirectUrl", v.trim().ifEmpty { DEFAULT_REDIRECT }) }
    var region: String
        // Sunucu adresine yazılır: geri yüklenen yedekten bilinmeyen bir değer gelse de varsayılana düşer.
        get() = EwelinkRegion.parse(str("region")) ?: EwelinkRegion.DEFAULT
        set(v) = edit { put("region", EwelinkRegion.parse(v) ?: EwelinkRegion.DEFAULT) }
    var accessToken: String
        get() = secret("at")
        set(v) = setSecret("at", v)
    var refreshToken: String
        get() = secret("rt")
        set(v) = setSecret("rt", v)
    /** WebSocket el sıkışması için kullanıcının apikey'i. */
    var userApiKey: String
        get() = secret("apikey")
        set(v) = setSecret("apikey", v)
    var accountEmail: String
        get() = str("email")
        set(v) = edit { put("email", v) }

    /** Bu cihaz başka bir cihazdan kurulum aldı mı (kurulum sihirbazında "İleri" için). */
    var transferReceived: Boolean
        get() = bool("transferReceived", false)
        set(v) = edit { put("transferReceived", v) }

    /** Kurulumu başka cihazdan aktarıldıysa, gönderen cihazın eWeLink hesabı (aynı hesapla giriş uyarısı için). */
    var transferSource: String
        get() = str("transferSource")
        set(v) = edit { put("transferSource", v) }

    val hasCredentials get() = appId.isNotEmpty() && appSecret.isNotEmpty()
    /** Şifre çözmeden bakılır (sık çağrılır); çözülemeyen token ilk istekte oturum hatasına döner. */
    val isLoggedIn get() = str("at").isNotEmpty()

    /** Kayıtlı bir gizli değer (App Secret, token, Tuya Secret, bot anahtarı) bu bilgisayarda çözülemedi: yeniden girilmeli. */
    val secretsUnreadable: Boolean get() = synchronized(lock) { undecodable.any { (k, v) -> root.optString(k) == v } }

    fun logout(): Unit = edit { remove("at"); remove("rt"); remove("apikey"); remove("email"); remove("lanKeys") }

    // --- Tuya (Smart Life) ---
    var tuyaAccessId: String
        get() = str("tuyaId")
        set(v) = edit { put("tuyaId", v.trim()) }
    var tuyaSecret: String
        get() = secret("tuyaSecret")
        set(v) = setSecret("tuyaSecret", v.trim())
    /** Veri merkezi: eu, us, cn, in. */
    var tuyaRegion: String
        get() = str("tuyaRegion", "eu")
        set(v) = edit { put("tuyaRegion", v) }
    var tuyaToken: String
        get() = secret("tuyaToken")
        set(v) = setSecret("tuyaToken", v)
    var tuyaTokenExpiry: Long
        get() = long("tuyaTokenExp", 0)
        set(v) = edit { put("tuyaTokenExp", v) }
    /** Ürün kimliği → (DP kodu → scale). Ürün tanımı her ürün için bir kez çekilir. */
    var tuyaScales: Map<String, Map<String, Int>>
        get() = strOrNull("tuyaScales")?.let { json ->
            runCatching {
                val o = JSONObject(json)
                o.keys().asSequence().associateWith { pid ->
                    val m = o.getJSONObject(pid)
                    m.keys().asSequence().associateWith { m.getInt(it) }
                }
            }.getOrNull()
        } ?: emptyMap()
        set(v) = edit { put("tuyaScales", JSONObject(v.mapValues { JSONObject(it.value) }).toString()) }

    /** Tuya kilidi → taranmış ürün tanımı ([com.macerce.switchguard.core.TuyaSpec.toJson]); "Yeniden tara" ile tazelenir. */
    var tuyaLockSpecs: Map<String, String>
        get() = strOrNull("tuyaLockSpecs")?.let { json ->
            runCatching { JSONObject(json).let { o -> o.keys().asSequence().associateWith { o.getString(it) } } }.getOrNull()
        } ?: emptyMap()
        set(v) = edit { put("tuyaLockSpecs", JSONObject(v).toString()) }

    /** Şifre çözmeden bakılır: anahtar okunamazsa Tuya "bağlı değil" görünmez, kimlik hatası verir. */
    val hasTuya get() = tuyaAccessId.isNotEmpty() && str("tuyaSecret").isNotEmpty()
    /** eWeLink'e giriş yapılmış, Tuya bağlanmış ya da demo açık: izlenecek en az bir kaynak var. */
    val hasAnyAccount get() = isLoggedIn || hasTuya || demoMode

    // --- Demo ---
    /** Hesapsız deneme için sanal cihazlar açık mı (bkz. [Demo]). */
    var demoMode: Boolean
        get() = bool("demo", false)
        set(v) = edit { put("demo", v) }

    /** Demo cihazlarını ve örnek otomasyonlarını ekler; zaten varsa dokunmaz. */
    /** Demo açıkken sonradan eklenen demo cihazlarını (sensörler) ekler; otomasyonlara dokunmaz. */
    fun addMissingDemoDevices(names: Demo.Names): Unit = synchronized(lock) {
        if (!demoMode) return
        val have = snapshots.map { it.id }.toSet()
        val missing = Demo.devices(names).filter { it.id !in have }
        if (missing.isNotEmpty()) snapshots = snapshots + missing
    }

    fun enableDemo(names: Demo.Names): Unit = synchronized(lock) {
        demoMode = true
        // Eksik demo cihazları eklenir (yeni sürümle gelen sensörler, demo zaten açıkken de).
        val have = snapshots.map { it.id }.toSet()
        Demo.devices(names).filter { it.id !in have }.takeIf { it.isNotEmpty() }?.let { snapshots = snapshots + it }
        val existing = automations.map { it.id }.toSet()
        automations = automations + Demo.automations(names).filter { it.id !in existing }
    }

    /** Demo cihazlarını, kurallarını ve örnek otomasyonlarını kaldırır. */
    fun disableDemo(): Unit = synchronized(lock) {
        demoMode = false
        snapshots = snapshots.filter { it.cloud != Cloud.DEMO }
        rules = rules.filterKeys { !Demo.isDemo(it) }
        // Demo cihazlarına bağlı (kullanıcının kurduğu, sensör uyarıları dahil) kurallar da gider: cihazsız kalmasınlar.
        automations = automations.filterNot {
            Demo.isDemoAutomation(it) || Demo.isDemo(it.trigger.deviceId) || (it.action.kind.usesDevice && Demo.isDemo(it.action.deviceId)) ||
                it.conditions.any { c -> c.kind.usesDevice && Demo.isDemo(c.deviceId) }
        }
    }

    fun disconnectTuya(): Unit = synchronized(lock) {
        edit { remove("tuyaId"); remove("tuyaSecret"); remove("tuyaToken"); remove("tuyaTokenExp"); remove("tuyaScales"); remove("tuyaDpCodes"); remove("tuyaLocalSeen"); remove("tuyaLocalKeys"); remove("tuyaLockSpecs") }
        snapshots = snapshots.filter { it.cloud != Cloud.TUYA }
    }

    /** Oturum kullanıcı istemeden düştü (ör. aynı hesapla başka cihazda giriş). Giriş yapınca silinir. */
    var sessionLost: Boolean
        get() = bool("sessionLost", false)
        set(v) = edit { put("sessionLost", v) }

    var onboardingDone: Boolean
        get() = bool("onboardingDone", false)
        set(v) = edit { put("onboardingDone", v) }

    // --- İzleme ---
    var monitoringEnabled: Boolean
        get() = bool("monitoring", false)
        set(v) = edit { put("monitoring", v) }
    /** Açıkken bilgisayarın uykuya geçmesi engellenir: en güvenilir, en çok enerji harcayan mod. */
    var alwaysAwake: Boolean
        get() = bool("alwaysAwake", true)
        set(v) = edit { put("alwaysAwake", v) }
    /** WebSocket kullanılamazsa yedek sorgulama aralığı. */
    var pollIntervalSec: Int
        get() = int("pollIntervalSec", 30)
        set(v) = edit { put("pollIntervalSec", v.coerceAtLeast(MIN_POLL)) }
    /** İzleme bu kadar dakika kör kalırsa (internet/bulut yok) uyar; 0 = kapalı. */
    var blindAlertMin: Int
        get() = int("blindAlertMin", 10)
        set(v) = edit { put("blindAlertMin", v.coerceAtLeast(0)) }
    /** Offline olayını bu kadar bekletip kısa kopmaları yok say (0 = hemen). */
    var offlineGraceSec: Int
        get() = int("offlineGraceSec", 0)
        set(v) = edit { put("offlineGraceSec", v.coerceAtLeast(0)) }

    // --- Uygulama ---
    /** Windows'la birlikte başlat. */
    var autostart: Boolean
        get() = bool("autostart", true)
        set(v) = edit { put("autostart", v) }
    /** Tuya cihazlarını canlı (WebSocket/MQTT) izle; kapalıysa yalnızca sorgulama. */
    var tuyaLive: Boolean
        get() = bool("tuyaLive", false)
        set(v) = edit { put("tuyaLive", v) }
    /** eWeLink cihazlarını yerel ağdan da izle ve önce yerel ağdan aç/kapa (bulut kapalıyken de çalışır). */
    var lanControl: Boolean
        get() = bool("lanControl", true)
        set(v) = edit { put("lanControl", v) }
    /** Cihazlar ekranındaki "alan oluştur" davet kartı gizlendi. */
    var areasInviteDismissed: Boolean
        get() = bool("areasInviteDismissed", false)
        set(v) = edit { put("areasInviteDismissed", v) }
    /** Yerel ağdan eklenen cihazlar (Sonoff, Shelly, Tasmota …); kaydedilince kartları da Cihazlar listesine işlenir. */
    var localDevices: List<com.macerce.switchguard.core.LocalDevice>
        get() = com.macerce.switchguard.core.LocalDevice.listFromJson(strOrNull("localDevices"))
        set(v) {
            edit { put("localDevices", com.macerce.switchguard.core.LocalDevice.listToJson(v)) }
            snapshots = com.macerce.switchguard.core.LocalDevice.merge(snapshots, v) { com.macerce.switchguard.api.LocalLan.reading(it) }
        }
    /** eWeLink cihazı başına kontrol yolu (yoksa [com.macerce.switchguard.core.ControlRoute.AUTO]). */
    var lanRoutes: Map<String, com.macerce.switchguard.core.ControlRoute>
        get() = runCatching {
            JSONObject(str("lanRoutes", "{}")).let { o ->
                o.keys().asSequence().mapNotNull { k -> com.macerce.switchguard.core.ControlRoute.from(o.getString(k))?.let { k to it } }.toMap()
            }
        }.getOrDefault(emptyMap())
        set(v) = edit { put("lanRoutes", JSONObject(v.filterValues { it != com.macerce.switchguard.core.ControlRoute.AUTO }.mapValues { it.value.name }).toString()) }
    /** Cihazın kontrol yolu; yerel ağ kontrolü kapalıysa her cihaz yalnız buluttur. */
    fun routeOf(deviceId: String): com.macerce.switchguard.core.ControlRoute =
        if (!lanControl) com.macerce.switchguard.core.ControlRoute.CLOUD
        else lanRoutes[deviceId] ?: com.macerce.switchguard.core.ControlRoute.AUTO
    /** Cihaz kimliği → devicekey (yerel ağ şifrelemesi; cihaz listesinden gelir, gizli saklanır). */
    /** Tuya yerel ağ anahtarları (cihaz → 16 karakter). Gizli; yedeğe girmez, buluttan yeniden okunur. */
    var tuyaLocalKeys: Map<String, String>
        get() = secret("tuyaLocalKeys").takeIf { it.isNotEmpty() }?.let { text ->
            runCatching { JSONObject(text).let { o -> o.keys().asSequence().associateWith { o.getString(it) } } }.getOrNull()
        }.orEmpty()
        set(v) = setSecret("tuyaLocalKeys", if (v.isEmpty()) "" else JSONObject(v).toString())

    /** Tuya cihazı → (DP kimliği → durum kodu); yerel ağdan gelen DP'leri adlandırmak için. */
    var tuyaDpCodes: Map<String, Map<String, String>>
        get() = runCatching {
            val o = JSONObject(strOrNull("tuyaDpCodes") ?: "{}")
            o.keys().asSequence().associateWith { id -> o.getJSONObject(id).let { m -> m.keys().asSequence().associateWith { m.getString(it) } } }
        }.getOrDefault(emptyMap())
        set(v) = edit { put("tuyaDpCodes", JSONObject(v.mapValues { JSONObject(it.value) }).toString()) }

    /** Tuya cihazlarının yerel ağda son görüldüğü adres ve sürüm ("ip|sürüm"). */
    var tuyaLocalSeen: Map<String, String>
        get() = runCatching {
            val o = JSONObject(strOrNull("tuyaLocalSeen") ?: "{}")
            o.keys().asSequence().associateWith { o.getString(it) }
        }.getOrDefault(emptyMap())
        set(v) = edit { put("tuyaLocalSeen", JSONObject(v).toString()) }

    /** Yerelden okunan Tuya prizlerinin arandığı Wi-Fi ağı ve sabit IP'si (bkz. NetworkPin); telefondaki gibi. */
    var devicePins: Map<String, com.macerce.switchguard.core.NetworkPin>
        get() = com.macerce.switchguard.core.NetworkPin.mapFromJson(strOrNull("devicePins"))
        set(v) = edit { put("devicePins", com.macerce.switchguard.core.NetworkPin.mapToJson(v)) }

    var lanKeys: Map<String, String>
        get() = secret("lanKeys").takeIf { it.isNotEmpty() }?.let { text ->
            runCatching { JSONObject(text).let { o -> o.keys().asSequence().associateWith { o.getString(it) } } }.getOrNull()
        }.orEmpty()
        set(v) = setSecret("lanKeys", if (v.isEmpty()) "" else JSONObject(v).toString())
    /** Şifreli Shelly'lerin (ve diğer yerel markaların) giriş bilgileri. Gizli; yedeğe girmez. */
    var shellyAuth: Map<String, com.macerce.switchguard.core.ShellyAuth.Credentials>
        get() = com.macerce.switchguard.core.ShellyAuth.mapFromJson(secret("shellyAuth"))
        set(v) = setSecret("shellyAuth", if (v.isEmpty()) "" else com.macerce.switchguard.core.ShellyAuth.mapToJson(v))
    /** Cihaza nereden ulaşılır (evde/dışarıda; bkz. [com.macerce.switchguard.core.Reach]). */
    fun reachOf(d: DeviceSnapshot): com.macerce.switchguard.core.Reach? {
        val local = localDevices.firstOrNull { it.id == d.id }
        return com.macerce.switchguard.core.Reach.of(
            d, local, routeOf(d.id),
            tuyaLocalKey = d.id in tuyaLocalKeys,
            haRemote = haServer?.remote?.isNotBlank() == true,
        )
    }
    /** Home Assistant sunucusu (yerel/dış adres + erişim anahtarı). Gizli; yedeğe girmez. */
    var haServer: com.macerce.switchguard.core.HaProtocol.Server?
        get() = com.macerce.switchguard.core.HaProtocol.serverFromJson(secret("haServer").ifEmpty { null })
        set(v) = setSecret("haServer", v?.toJson().orEmpty())
    /** Arayüz dili; boş = sistem dili. */
    var language: String
        get() = str("language")
        set(v) = edit { put("language", v) }
    /** "system", "light" ya da "dark". */
    var theme: String
        get() = str("theme", "system")
        set(v) = edit { put("theme", v) }

    // --- Alarm ---
    /** null = varsayılan alarm sesi. */
    var alarmSoundUri: String?
        get() = strOrNull("alarmSound")
        set(v) = edit { if (v == null) remove("alarmSound") else put("alarmSound", v) }
    /** Masaüstü: bildirim sesi (telefonda yok); null ise yerleşik varsayılan. */
    var notifySoundUri: String?
        get() = strOrNull("notifySound")
        set(v) = edit { if (v == null) remove("notifySound") else put("notifySound", v) }
    var alarmVolume: Float
        get() = synchronized(lock) { root.optDouble("alarmVolume", 1.0).toFloat() }
        // Float'ı en kısa ondalık gösterimiyle yaz (0.05f → 0.05, 0.05000000074505806 değil).
        set(v) = edit { put("alarmVolume", v.coerceIn(0.05f, 1f).toString().toDouble()) }
    /** Alarm kapatıldı ama durum sürüyorsa bu kadar dakika sonra yeniden çal; 0 = kapalı. */
    var reminderMin: Int
        get() = int("reminderMin", 0)
        set(v) = edit { put("reminderMin", v.coerceAtLeast(0)) }

    // --- İkinci kişiye haber ver (Telegram) ---
    /** Kullanıcının kendi Telegram botunun anahtarı (BotFather). */
    var telegramToken: String
        get() = secret("tgToken")
        set(v) = setSecret("tgToken", v.trim())
    var telegramRecipients: List<Recipient>
        get() = Recipient.listFromJson(strOrNull("tgChats"))
        set(v) = edit { put("tgChats", Recipient.listToJson(v)) }
    /** Botun kullanıcı adı ("t.me/<ad>" bağlantısı için); anahtar denenince kaydedilir. */
    var telegramBot: String
        get() = str("tgBot")
        set(v) = edit { put("tgBot", v) }
    /** Alarm bu kadar dakika kapatılmazsa haber ver; 0 = kapalı. */
    var escalateMin: Int
        get() = int("escalateMin", 0)
        set(v) = edit { put("escalateMin", v.coerceAtLeast(0)) }
    /** Haber verme açık ve gönderilebilir durumda (anahtar ve en az bir kişi var). Şifre çözmeden bakılır. */
    val escalationReady get() = escalateMin > 0 && str("tgToken").isNotEmpty() && telegramRecipients.isNotEmpty()

    fun disableEscalation(): Unit = edit { remove("tgToken"); remove("tgBot"); remove("tgChats"); remove("escalateMin"); remove("wdMode") }

    /** Telegram'dan /durum, /ac, /kapat komutları ve "Gördüm" düğmesi. */
    var telegramCommands: Boolean
        get() = bool("tgCommands", true)
        set(v) = edit { put("tgCommands", v) }
    /** Telegram'dan cihaz açıp kapatmaya izin (varsayılan kapalı: yalnızca durum sorulabilir). */
    /** Telegram gruplarında son yazan kişiler (sohbet → [kimlik, ad]); yalnızca "kim kontrol edebilir" seçimi için. */
    var telegramSenders: Map<Long, List<Pair<Long, String>>>
        get() = runCatching {
            val o = JSONObject(str("tgSenders").ifEmpty { "{}" })
            o.keys().asSequence().associate { chat ->
                val a = o.getJSONArray(chat)
                chat.toLong() to (0 until a.length()).map { i -> a.getJSONObject(i).let { it.getLong("id") to it.optString("name") } }
            }
        }.getOrDefault(emptyMap())
        set(v) = edit {
            val o = JSONObject()
            v.forEach { (chat, list) ->
                o.put(chat.toString(), org.json.JSONArray(list.map { (id, name) -> JSONObject().put("id", id).put("name", name) }))
            }
            put("tgSenders", o.toString())
        }
    /** Dış canlılık adresi (healthchecks.io, Uptime Kuma); boş = kapalı. Cihaza özel: yedeğe girmez. */
    var heartbeatUrl: String
        get() = str("hbUrl")
        set(v) = edit { put("hbUrl", v.trim()) }
    /** Canlılık isteklerinin aralığı (dakika). */
    var heartbeatMin: Int
        get() = int("hbMin", com.macerce.switchguard.core.Heartbeat.DEFAULT_MIN)
        set(v) = edit { put("hbMin", v) }
    /** Alarmda ntfy konu adresi (https://ntfy.sh/konu); boş = kapalı. */
    var ntfyUrl: String
        get() = str("ntfyUrl")
        set(v) = edit { put("ntfyUrl", v.trim()) }
    /** Alarmda JSON gönderilecek webhook adresi; boş = kapalı. */
    var webhookUrl: String
        get() = str("webhookUrl")
        set(v) = edit { put("webhookUrl", v.trim()) }
    var telegramControl: Boolean
        get() = bool("tgControl", false)
        set(v) = edit { put("tgControl", v) }
    /** Elektrik kesintisi, tüketim, bekçi ve haftalık rapor Telegram'a da yazılsın. */
    var telegramForward: Boolean
        get() = bool("tgForward", true)
        set(v) = edit { put("tgForward", v) }
    /** Bekçi rolü: [WATCHDOG_OFF], [WATCHDOG_SEND] (bu cihaz sinyal verir) ya da [WATCHDOG_WATCH] (diğerini denetler). */
    var watchdogMode: Int
        get() = int("wdMode", WATCHDOG_OFF)
        set(v) = edit { put("wdMode", v) }
    /** Denetleyen: diğer cihaz bu kadar dakika sinyal vermezse alarm. */
    var watchdogMin: Int
        get() = int("wdMin", 60)
        set(v) = edit { put("wdMin", v.coerceAtLeast(15)) }
    /** Kademeli haber: kişi/grup → kaç dakika sonra (yoksa [escalateMin]). */
    var telegramStages: Map<Long, Int>
        get() = runCatching { JSONObject(str("tgStages", "{}")).let { o -> o.keys().asSequence().associate { it.toLong() to o.getInt(it) } } }
            .getOrDefault(emptyMap())
        set(v) = edit { put("tgStages", JSONObject(v.mapKeys { it.key.toString() }).toString()) }
    fun stageFor(chatId: Long): Int = telegramStages[chatId] ?: escalateMin

    // --- Akıllı uyarılar ---
    /** İzlenen cihazların hepsi birlikte koparsa tek "elektrik kesildi" olayı. */
    var outageDetect: Boolean
        get() = bool("outageDetect", true)
        set(v) = edit { put("outageDetect", v) }
    /** Bir cihaz dün ortalamasından belirgin fazla/az enerji harcadıysa bildir. */
    var energyAnomaly: Boolean
        get() = bool("energyAnomaly", true)
        set(v) = edit { put("energyAnomaly", v) }
    /** Aylık tahmini maliyet bunu geçince bildir; 0 = kapalı ([energyPrice] gerekir). */
    var monthlyBudget: Double
        get() = str("budget").toDoubleOrNull() ?: 0.0
        set(v) = edit { put("budget", v.coerceAtLeast(0.0).toString()) }
    /** Masaüstü: bu bilgisayar (prize takılı dizüstü) prizden çıkınca elektrik kesintisi say. Yalnızca bu bilgisayara ait. */
    var chargerOutage: Boolean
        get() = bool("chargerOutage", false)
        set(v) = edit { put("chargerOutage", v) }
    /**
     * Bu bilgisayar cihazlarla aynı evde, aynı elektrikte. Prizdeyken elektrik var demektir: tek tek kopmalar kesinti
     * algılaması için bekletilmeden hemen verilir.
     */
    var samePower: Boolean
        get() = bool("samePower", false)
        set(v) = edit { put("samePower", v) }

    /** Evde / Dışarıda modu (true = dışarıda). Tatilde her zaman dışarıda sayılır ([isAway]). */
    var awayMode: Boolean
        get() = bool("away", false)
        set(v) = edit { put("away", v) }
    /** Evdeyken kritik olmayan cihazların alarmı bildirime düşer (sessiz saat gibi). */
    var softenAtHome: Boolean
        get() = bool("softenAtHome", false)
        set(v) = edit { put("softenAtHome", v) }
    /** Tatil modunun bittiği an (ms); 0 = kapalı. */
    var vacationUntil: Long
        get() = long("vacationUntil", 0)
        set(v) = edit { put("vacationUntil", v) }
    fun isAway(now: Long = System.currentTimeMillis()) = Presence.away(awayMode, vacationUntil, now)
    fun onVacation(now: Long = System.currentTimeMillis()) = Presence.vacation(vacationUntil, now)

    var scenes: List<Scene>
        get() = Scene.listFromJson(strOrNull("scenes"))
        set(v) = edit { put("scenes", Scene.listToJson(v)) }
    fun saveScene(s: Scene): Unit = synchronized(lock) {
        val list = scenes
        scenes = if (list.any { it.id == s.id }) list.map { if (it.id == s.id) s else it } else list + s
    }
    fun deleteScene(id: String): Unit = synchronized(lock) { scenes = scenes.filterNot { it.id == id } }

    /** Gruplar: tek düğmeyle açılıp kapanan cihaz kümeleri (bkz. [DeviceGroup]). */
    /** Sohbet şablonları; hiç kaydedilmediyse null (hazır şablonlar gösterilir, bkz. ChatRunner.defaults). */
    var chatTemplates: List<ChatTemplate>?
        get() = ChatTemplate.listFromJson(strOrNull("chatTemplates"))
        set(v) = edit { if (v == null) remove("chatTemplates") else put("chatTemplates", ChatTemplate.listToJson(v)) }

    /** Şablon kimliği → kaç kez kullanıldığı; en çok kullanılan şablon en başta gösterilir. */
    var chatTemplateUses: Map<String, Int>
        get() = runCatching { JSONObject(strOrNull("chatTemplateUses") ?: "{}").let { o -> o.keys().asSequence().associateWith { o.optInt(it) } } }
            .getOrDefault(emptyMap())
        set(v) = edit { put("chatTemplateUses", JSONObject(v as Map<*, *>).toString()) }

    /**
     * Kullanıcıya daha önce sunulmuş hazır şablonlar; listede yoksa silinmiştir, geri eklenmez. İlk altısı 0.9.0'dan
     * beri vardı: şablonlarını düzenlemiş eski kullanıcıda onlar "görülmüş" sayılır.
     */
    var chatDefaultsSeen: Set<String>
        get() = strOrNull("chatDefaultsSeen")?.let { runCatching { org.json.JSONArray(it).let { a -> (0 until a.length()).map(a::getString).toSet() } }.getOrNull() }
            ?: setOf("d-status", "d-power", "d-temp", "d-home", "d-away", "d-help")
        set(v) = edit { put("chatDefaultsSeen", org.json.JSONArray(v.toList()).toString()) }

    /** Sohbette sesle verilen komutun yanıtı sesli okunsun. */
    var chatSpeak: Boolean
        get() = bool("chatSpeak", true)
        set(v) = edit { put("chatSpeak", v) }

    /** Kullanıcının kurduğu gruplar. */
    var userGroups: List<DeviceGroup>
        get() = DeviceGroup.listFromJson(strOrNull("groups"))
        set(v) = edit { put("groups", DeviceGroup.listToJson(v)) }
    /** Kullanıcının grupları + alanların kendiliğinden oluşan grupları (bkz. [DeviceGroup.areaGroups]). */
    val groups: List<DeviceGroup>
        get() = userGroups + DeviceGroup.areaGroups(deviceLayout, snapshots)
    fun saveGroup(g: DeviceGroup): Unit = synchronized(lock) {
        val list = userGroups
        userGroups = if (list.any { it.id == g.id }) list.map { if (it.id == g.id) g else it } else list + g
    }
    fun deleteGroup(id: String): Unit = synchronized(lock) { userGroups = userGroups.filterNot { it.id == id } }

    /** Elle kapatılırken onay istenen cihazlar (bkz. [com.macerce.switchguard.core.ConfirmOff]). */
    var confirmOff: Set<String>
        get() = strSet("confirmOff")
        set(v) = edit { put("confirmOff", org.json.JSONArray(v.toList()).toString()) }
    /** Üzerinde döngü/kural sürerken elle aç/kapada sorulMAYAN cihazlar; varsayılan sorulur (bkz. [com.macerce.switchguard.core.BusyGuard]). */
    var busyAskOff: Set<String>
        get() = strSet("busyAskOff")
        set(v) = edit { put("busyAskOff", org.json.JSONArray(v.toList()).toString()) }
    /** Üzerinde döngü/kural sürerken toplu işlemlerin (grup, alan, sahne, "hepsi") dokunmadığı cihazlar. */
    var bulkKeep: Set<String>
        get() = strSet("bulkKeep")
        set(v) = edit { put("bulkKeep", org.json.JSONArray(v.toList()).toString()) }

    private fun strSet(key: String): Set<String> =
        runCatching { org.json.JSONArray(str(key, "[]")).let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } }.getOrDefault(emptySet())

    /**
     * QR komutlarını imzalayan bu kurulumun anahtarı (32 bayt, base64); ilk istenince üretilir. Yedeğe girer: yeni
     * telefona geri yüklenince duvardaki eski kodlar yine sormadan çalışır.
     */
    val qrKey: ByteArray
        @Synchronized get() {
            val saved = str("qrKey")
            if (saved.isNotEmpty()) runCatching { return java.util.Base64.getDecoder().decode(saved) }
            val fresh = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
            edit { put("qrKey", java.util.Base64.getEncoder().encodeToString(fresh)) }
            return fresh
        }

    /** [deviceId] (cihaz, grup ya da alan) [on] yapılırken önce sorulmalı mı. */
    fun needsConfirm(deviceId: String, on: Boolean): Boolean {
        val ids = confirmOff
        if (on || ids.isEmpty()) return false
        return com.macerce.switchguard.core.ConfirmOff.needed(deviceId, on, ids, groups, snapshots.associateBy { it.id })
    }

    /** Kural yardımcıları (sanal anahtar, sayaç, zamanlayıcı; değerleriyle). */
    var helpers: List<com.macerce.switchguard.core.Helper>
        get() = com.macerce.switchguard.core.Helpers.fromJson(strOrNull("helpers"))
        set(v) = edit { put("helpers", com.macerce.switchguard.core.Helpers.toJson(v)) }

    /** Kural motoru ve düzenleyici için: cihazlar + gruplar + yardımcılar. */
    val snapshotsForRules: List<DeviceSnapshot>
        get() = rulesSnapshots(snapshots, helpers)

    fun rulesSnapshots(devices: List<DeviceSnapshot>, helpers: List<com.macerce.switchguard.core.Helper>): List<DeviceSnapshot> =
        DeviceGroup.withGroups(devices, groups) + helpers.map { it.snapshot() }

    /** Döngüler ve zamanlayıcılar (bkz. [com.macerce.switchguard.core.Cycle]). */
    var cycles: List<com.macerce.switchguard.core.Cycle>
        get() = com.macerce.switchguard.core.Cycle.listFromJson(strOrNull("cycles"))
        set(v) = edit { put("cycles", com.macerce.switchguard.core.Cycle.listToJson(v)) }
    fun saveCycle(c: com.macerce.switchguard.core.Cycle): Unit = synchronized(lock) {
        val list = cycles
        cycles = if (list.any { it.id == c.id }) list.map { if (it.id == c.id) c else it } else list + c
    }
    fun deleteCycle(id: String): Unit = synchronized(lock) { cycles = cycles.filterNot { it.id == id } }
    /** Süren döngüler (motor yazar, ekran okur; uygulama yeniden açılsa da kalır). */
    var cycleRuns: Map<String, com.macerce.switchguard.core.CycleRun>
        get() = com.macerce.switchguard.core.CycleRun.mapFromJson(strOrNull("cycleRuns"))
        set(v) = edit { put("cycleRuns", com.macerce.switchguard.core.CycleRun.mapToJson(v)) }
    /** Döngü → kendiliğinden başladığı son fırsat (aynı fırsatta ikinci kez başlamasın). */
    var cycleDone: Map<String, Long>
        get() = runCatching { JSONObject(str("cycleDone", "{}")).let { o -> o.keys().asSequence().associateWith { o.getLong(it) } } }.getOrDefault(emptyMap())
        set(v) = edit { put("cycleDone", JSONObject(v).toString()) }

    /** Bekleme ekranı 23:00–07:00 arası soluklaşsın. */
    var standbyDim: Boolean
        get() = bool("standbyDim", true)
        set(v) = edit { put("standbyDim", v) }

    /** Bekleme ekranı uzun süre dokunulmayınca gündüz de kısılsın. */
    var standbyIdleDim: Boolean
        get() = bool("standbyIdleDim", true)
        set(v) = edit { put("standbyIdleDim", v) }

    /** Bekleme ekranında kart başına dokunuş modu ([com.macerce.switchguard.core.StandbyControl] metni). */
    var standbyControl: String?
        get() = strOrNull("standbyControl")
        set(v) = edit { put("standbyControl", v ?: JSONObject.NULL) }

    /** Bekleme ekranı widget düzeni ([com.macerce.switchguard.core.StandbyGrid] metni); null = varsayılan. */
    var standbyGrid: String?
        get() = strOrNull("standbyGrid")
        set(v) = edit { put("standbyGrid", v ?: JSONObject.NULL) }

    /** Gerçek cihazlar + grupların sanal cihazları (otomasyon, Cihazlar ekranı, Telegram). */
    val snapshotsWithGroups: List<DeviceSnapshot>
        get() = DeviceGroup.withGroups(snapshots, groups)

    /** Gün doğumu/batımı ve hava sıcaklığı kuralları için konum; null = girilmedi. */
    var latitude: Double?
        get() = str("lat").toDoubleOrNull()
        set(v) = edit { put("lat", v?.toString() ?: "") }
    var longitude: Double?
        get() = str("lon").toDoubleOrNull()
        set(v) = edit { put("lon", v?.toString() ?: "") }

    /** Pazartesi sabahı geçen haftanın raporu. */
    var weeklyReport: Boolean
        get() = bool("weeklyReport", false)
        set(v) = edit { put("weeklyReport", v) }

    // --- Enerji ---
    /** Enerji raporunda maliyet için kWh birim fiyatı (yerel para birimi); 0 = maliyet gösterilmez. */
    var energyPrice: Double
        get() = str("energyPrice").toDoubleOrNull() ?: 0.0
        set(v) = edit { put("energyPrice", v.coerceAtLeast(0.0).toString()) }
    /** Cihaza özel kWh fiyatları (cihaz → fiyat); olmayan cihaz [energyPrice]'ı kullanır. */
    var devicePrices: Map<String, Double>
        get() = runCatching { JSONObject(str("devicePrices", "{}")).let { o -> o.keys().asSequence().associateWith { o.getDouble(it) } } }
            .getOrDefault(emptyMap())
        set(v) = edit { put("devicePrices", JSONObject(v.filterValues { it > 0 }).toString()) }
    /** Cihazın kWh fiyatı: kendi fiyatı, yoksa varsayılan; 0 = maliyet hesaplanmaz. */
    fun priceFor(deviceId: String): Double = devicePrices[deviceId] ?: energyPrice
    /** Varsayılan tarife üç zamanlı mı (gündüz/puant/gece); değilse [energyPrice] tek fiyat. */
    var threeZone: Boolean
        get() = bool("threeZone", false)
        set(v) = edit { put("threeZone", v) }
    var priceDay: Double
        get() = str("priceDay").toDoubleOrNull() ?: 0.0
        set(v) = edit { put("priceDay", v.coerceAtLeast(0.0).toString()) }
    var pricePeak: Double
        get() = str("pricePeak").toDoubleOrNull() ?: 0.0
        set(v) = edit { put("pricePeak", v.coerceAtLeast(0.0).toString()) }
    var priceNight: Double
        get() = str("priceNight").toDoubleOrNull() ?: 0.0
        set(v) = edit { put("priceNight", v.coerceAtLeast(0.0).toString()) }
    /** Cihazın tarifesi: kendi fiyatı varsa tek fiyat, yoksa varsayılan (tek ya da üç zamanlı). */
    fun tariffFor(deviceId: String): Tariff = devicePrices[deviceId]?.let { Tariff.Flat(it) }
        ?: if (threeZone) Tariff.ThreeZone(priceDay, pricePeak, priceNight) else Tariff.Flat(energyPrice)
    /** Hiçbir cihaz için fiyat yok: maliyet hesaplanamaz. */
    val hasAnyPrice get() = energyPrice > 0 || devicePrices.isNotEmpty() || (threeZone && (priceDay > 0 || pricePeak > 0 || priceNight > 0))
    /** [price] null ya da 0 ise cihazın kendi fiyatı kalkar (varsayılan kullanılır). */
    fun setDevicePrice(deviceId: String, price: Double?): Unit = synchronized(lock) {
        devicePrices = if (price == null || price <= 0) devicePrices - deviceId else devicePrices + (deviceId to price)
    }

    var quietHours: QuietHours
        get() = QuietHours(
            bool("quietEnabled", false),
            int("quietStart", 23 * 60),
            int("quietEnd", 7 * 60),
        )
        set(v) = edit {
            put("quietEnabled", v.enabled); put("quietStart", v.startMinute); put("quietEnd", v.endMinute)
        }

    // --- Cihazlar ---
    /** Son bilinen cihaz durumları; boşsa henüz temel alınmış durum yok demektir. */
    /**
     * Cihazların canlı durumu. Bellekte tutulur; yalnız ölçüm değişikliği (güç, gerilim, akım, sinyal, sayısal sensör)
     * diske en çok [SNAPSHOT_WRITE_MS]'de bir yazılır (güç ölçen cihazlar birkaç saniyede bir değer yollar: ayar dosyası
     * her seferinde baştan yazılmasın). Aç/kapa, çevrimiçi, ad, cihaz listesi ve ikili sensör değişince hemen yazılır.
     */
    /**
     * Kullanıcının bu uygulamada verdiği kanal adları: cihaz → (kanal → ad). eWeLink'in etiket yazma ucu bu App ID'ye
     * kapalı (407), bu yüzden adlar burada tutulur ve eWeLink'teki adın (`ck_channel_name`) önüne geçer.
     */
    var channelNames: Map<String, Map<Int, String>>
        get() = runCatching {
            val o = JSONObject(str("channelNames", "{}"))
            o.keys().asSequence().associateWith { id ->
                val m = o.getJSONObject(id)
                m.keys().asSequence().mapNotNull { k -> k.toIntOrNull()?.let { it to m.getString(k) } }.toMap()
            }
        }.getOrDefault(emptyMap())
        set(v) = edit {
            val o = JSONObject()
            v.filterValues { it.isNotEmpty() }.forEach { (id, m) -> o.put(id, JSONObject().apply { m.forEach { (k, n) -> put(k.toString(), n) } }) }
            put("channelNames", o.toString())
        }

    /** Kanal adlarını yazar (boş ad silinir) ve ekrandaki cihaza hemen uygular. */
    fun setChannelNames(deviceId: String, names: Map<Int, String>) {
        val clean = names.mapValues { it.value.trim() }.filterValues { it.isNotEmpty() }.toSortedMap()
        channelNames = channelNames - deviceId + (if (clean.isEmpty()) emptyMap() else mapOf(deviceId to clean))
        snapshots = snapshots.map { if (it.id == deviceId) it.copy(channelNames = clean) else it }
    }

    private fun withChannelNames(list: List<DeviceSnapshot>): List<DeviceSnapshot> {
        val local = channelNames
        if (local.isEmpty()) return list
        return list.map { d -> local[d.id]?.let { if (d.channelNames == it) d else d.copy(channelNames = it) } ?: d }
    }

    var snapshots: List<DeviceSnapshot>
        get() = liveSnapshots ?: synchronized(lock) {
            liveSnapshots ?: (strOrNull("snapshots")?.let {
                runCatching { DeviceParser.snapshotsFromJson(it) }.getOrNull()
            } ?: emptyList()).also { liveSnapshots = it }
        }
        set(value) = synchronized(lock) {
            val v = withChannelNames(value)
            val old = liveSnapshots
            liveSnapshots = v
            root.put("snapshots", DeviceParser.snapshotsToJson(v))
            if (old != null && com.macerce.switchguard.core.SnapshotDiff.onlyReadings(old, v)) {
                _version.value++
                scheduleSnapshotWrite()
            } else {
                snapshotPending?.cancel(false)
                snapshotPending = null
                persist()
                _version.value++
            }
            ensureSafetyAlerts(v)
        }

    /** Kendiliğinden alarm kurulmuş can güvenliği sensörleri ([com.macerce.switchguard.core.SensorAlerts.id]); silinen uyarı geri eklenmez. */
    var safetyAlertsSeen: Set<String>
        get() = strOrNull("safetyAlertsSeen")?.let { runCatching { org.json.JSONArray(it).let { a -> (0 until a.length()).map(a::getString).toSet() } }.getOrNull() } ?: emptySet()
        set(v) = edit { put("safetyAlertsSeen", org.json.JSONArray(v.toList()).toString()) }

    /** Duman/gaz/CO/arıza bildiren cihaz ilk görülünce "etkinleşince alarm" uyarısı kurulur (telefondaki gibi). */
    private fun ensureSafetyAlerts(list: List<DeviceSnapshot>) {
        val seen = safetyAlertsSeen
        val fresh = list.flatMap { d -> d.sensors.keys.filter { it.safety }.map { d to it } }
            .filter { (d, k) -> com.macerce.switchguard.core.SensorAlerts.id(d.id, k) !in seen }
        if (fresh.isEmpty()) return
        val have = automations.map { it.id }.toSet()
        for ((d, k) in fresh) {
            val id = com.macerce.switchguard.core.SensorAlerts.id(d.id, k)
            if (id in have) continue
            com.macerce.switchguard.core.SensorAlerts.simple(d.id, d.name, k, com.macerce.switchguard.core.ActionKind.ALARM)?.let(::saveAutomation)
        }
        safetyAlertsSeen = seen + fresh.map { (d, k) -> com.macerce.switchguard.core.SensorAlerts.id(d.id, k) }
    }

    @Volatile private var liveSnapshots: List<DeviceSnapshot>? = null
    private var snapshotPending: java.util.concurrent.ScheduledFuture<*>? = null

    private fun scheduleSnapshotWrite() {
        if (snapshotPending != null) return
        snapshotPending = snapshotWriter.schedule({ synchronized(lock) { snapshotPending = null; persist() } }, SNAPSHOT_WRITE_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
    }

    /** Bekleyen ölçüm yazımını hemen yapar (uygulama kapanırken). */
    fun flushSnapshots(): Unit = synchronized(lock) {
        if (snapshotPending == null) return
        snapshotPending?.cancel(false)
        snapshotPending = null
        persist()
    }

    /** Cihazlar ekranının düzeni: sıra, öncelikliler, küçük kartlar, kategoriler. */
    var deviceLayout: DeviceLayout
        get() = DeviceLayout.fromJson(strOrNull("layout"))
        set(v) = edit { put("layout", v.toJson()) }

    /** Mekânlar (ev, iş yeri): kat planı, kapılar ve plana yerleştirilmiş cihazlar. Silinen alanlar plandan düşer. */
    var sites: List<com.macerce.switchguard.core.Site>
        get() {
            val all = com.macerce.switchguard.core.Site.listFromJson(strOrNull("sites"))
                .map { s -> s.copy(pins = s.pins.filterNot { it.deviceId.startsWith("cam:") }) }
            val ids = deviceLayout.categories.map { it.id }.toSet()
            return com.macerce.switchguard.core.Site.prune(all, ids)
        }
        set(v) = edit { put("sites", com.macerce.switchguard.core.Site.listToJson(v)) }

    fun saveSite(site: com.macerce.switchguard.core.Site) {
        val list = sites
        val i = list.indexOfFirst { it.id == site.id }
        sites = if (i < 0) list + site else list.toMutableList().also { it[i] = site }
    }

    /** Kilitler, garaj kapıları, bahçe kapıları ve panjurlar (rölelere bağlı roller). */
    var accessDevices: List<com.macerce.switchguard.core.AccessDevice>
        get() = com.macerce.switchguard.core.AccessDevice.listFromJson(strOrNull("access"))
        set(v) = edit { put("access", com.macerce.switchguard.core.AccessDevice.listToJson(v)) }

    fun saveAccess(a: com.macerce.switchguard.core.AccessDevice) {
        val list = accessDevices
        val i = list.indexOfFirst { it.id == a.id }
        accessDevices = if (i < 0) list + a else list.toMutableList().also { it[i] = a }
    }

    fun deleteAccess(id: String) {
        accessDevices = accessDevices.filterNot { it.id == id }
        sites = sites.map { it.removePin(com.macerce.switchguard.core.AccessDevice.PREFIX + id) }
    }

    /** Panjurların tahmini konumu (%); bu bilgisayarda hesaplanır, yedeğe girmez. */
    var accessPos: Map<String, Int>
        get() = strOrNull("accessPos")?.let { runCatching { JSONObject(it).let { o -> o.keys().asSequence().associateWith { k -> o.getInt(k) } } }.getOrNull() }.orEmpty()
        set(v) = edit { put("accessPos", JSONObject(v).toString()) }

    var rules: Map<String, DeviceRules>
        get() = strOrNull("rules")?.let {
            runCatching { DeviceRules.mapFromJson(it) }.getOrNull()
        } ?: emptyMap()
        set(v) = edit { put("rules", DeviceRules.mapToJson(v)) }

    fun rulesFor(deviceId: String) = rules[deviceId] ?: DeviceRules()

    /** Cihazın uyarı kategorisi (seçilen ya da kurallardan çıkan). */
    fun categoryOf(deviceId: String): DeviceCategory = rulesFor(deviceId).effectiveCategory

    /** Sessiz saatlerde de alarm çalan uyarı kategorileri (Uyarılar → Kategoriler); seçilmemişse eski davranışa uyan varsayılan. */
    var quietBypass: Set<DeviceCategory>
        get() = strOrNull("quietBypass")?.let { DeviceCategory.setFromString(it) }
            ?: DeviceCategory.quietDefault(quietHours.enabled, rules.values.any { it.category == DeviceCategory.CRITICAL })
        set(v) = edit { put("quietBypass", DeviceCategory.setToString(v)) }

    /** Cihazın alarmı sessiz saatlerde de çalar mı (kategorisine göre). */
    fun bypassesQuiet(deviceId: String): Boolean = categoryOf(deviceId) in quietBypass

    /** Motorun değerlendirdiği otomasyonlar: kategori tetikleyicileri cihazlara açılmış (bkz. [DeviceCategory.expand]). */
    fun engineAutomations(devices: List<DeviceSnapshot> = snapshots): List<Automation> {
        val all = rules
        // Ek tetikleyiciler tetikleyici başına kopyaya, kategori tetikleyicileri cihaz başına kopyaya açılır.
        val units = automations.flatMap { it.units() }
        return DeviceCategory.expand(units, devices) { id -> (all[id] ?: DeviceRules()).effectiveCategory } +
            ChatTemplate.automations(chatTemplates.orEmpty())
    }
    fun setRules(deviceId: String, r: DeviceRules): Unit = synchronized(lock) { rules = rules + (deviceId to r) }
    /** Gerçekten izlenen cihazlar: kuralı açık olanlar (tam sürüm, cihaz sınırı yok). */
    fun monitoredIds(): Set<String> {
        val all = rules
        return snapshots.map { it.id }.filter { (all[it] ?: DeviceRules()).monitored }.toSet()
    }

    /** Geçmiş sekmesinde görülen son olayın kimliği; sonrakiler "görülmemiş" sayılır. Hiç ayarlanmadıysa null. */
    var historySeenId: Long?
        get() = synchronized(lock) { if (root.isNull("historySeen")) null else root.optLong("historySeen") }
        set(v) = edit { if (v == null) remove("historySeen") else put("historySeen", v) }

    // --- Otomasyon ---
    var automations: List<Automation>
        get() = strOrNull("automations")?.let {
            runCatching { Automation.listFromJson(it) }.getOrNull()
        } ?: emptyList()
        set(v) = edit { put("automations", Automation.listToJson(v)) }

    fun saveAutomation(a: Automation): Unit = synchronized(lock) {
        val list = automations
        automations = if (list.any { it.id == a.id }) list.map { if (it.id == a.id) a else it } else list + a
    }

    fun deleteAutomation(id: String): Unit = synchronized(lock) { automations = automations.filterNot { it.id == id } }

    /** Cihaza zamanlayıcı olarak yazılmış kurallar: "kuralId|cihazId" kayıtları. */
    private var ruleOnDevice: Set<String>
        get() = runCatching { org.json.JSONArray(str("ruleOnDevice", "[]")).let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } }.getOrDefault(emptySet())
        set(v) = edit { put("ruleOnDevice", org.json.JSONArray(v.toList()).toString()) }

    /** Kuralın zamanlayıcılarının yazıldığı cihazlar (boşsa cihaza yazılmamış). */
    fun ruleDevices(ruleId: String): Set<String> =
        ruleOnDevice.mapNotNullTo(mutableSetOf()) { r -> r.split('|', limit = 2).takeIf { it.size == 2 && it[0] == ruleId }?.get(1) }

    fun setRuleDevices(ruleId: String, deviceIds: Set<String>): Unit = synchronized(lock) {
        ruleOnDevice = ruleOnDevice.filterNot { it.startsWith("$ruleId|") }.toSet() + deviceIds.map { "$ruleId|$it" }
    }

    // --- Günlük özet ---
    var dailySummaryEnabled: Boolean
        get() = bool("summaryEnabled", false)
        set(v) = edit { put("summaryEnabled", v) }
    /** Özetin gönderileceği saat (günün dakikası). */
    var dailySummaryMinute: Int
        get() = int("summaryMinute", 21 * 60)
        set(v) = edit { put("summaryMinute", v) }

    /** Kullanıcı kapatana kadar alarmda gösterilen satırlar. */
    var pendingAlarm: List<String>
        get() = str("pendingAlarm").split('\n').filter { it.isNotEmpty() }
        set(v) = edit { put("pendingAlarm", v.takeLast(MAX_ALARM_LINES).joinToString("\n")) }

    companion object {
        const val DEFAULT_REDIRECT = "https://127.0.0.1"
        const val MIN_POLL = 15
        const val MAX_ALARM_LINES = 20
        const val WATCHDOG_OFF = 0
        const val WATCHDOG_SEND = 1
        const val WATCHDOG_WATCH = 2
        private const val TAG = "Store"

        /** Not Defteri gibi araçların eklediği UTF-8 işareti. */
        private val BOM = Char(0xFEFF)
        private const val READ_ATTEMPTS = 3
        private const val READ_RETRY_DELAY_MS = 200L
        private const val SECRET_RETRY_DELAY_MS = 50L

        /** Artık kullanılmayan anahtarlar; açılışta silinir. */
        private val REMOVED_KEYS = listOf("cameras", "cameraPass")

        /** Diske yalnızca [SecretCodec] ile kodlanarak yazılan alanlar. */
        val SECRET_KEYS: Set<String> = setOf("appSecret", "at", "rt", "apikey", "tuyaSecret", "tuyaToken", "tgToken", "lanKeys", "shellyAuth", "haServer", "tuyaLocalKeys")
        /** Yalnız ölçüm değişen canlı durumun diske yazılma aralığı. */
        const val SNAPSHOT_WRITE_MS = 30_000L
        private val snapshotWriter = java.util.concurrent.Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "store-write").apply { isDaemon = true } }
    }
}
