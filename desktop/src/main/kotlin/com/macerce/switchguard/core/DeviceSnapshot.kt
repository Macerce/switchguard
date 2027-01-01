package com.macerce.switchguard.core

/** Cihazın bağlı olduğu bulut. */
enum class Cloud {
    EWELINK, TUYA, DEMO,
    /** Hesaba bağlı olmayan, yerel ağdan (mDNS) eklenmiş Sonoff (DIY/şifresiz LAN kipi); bkz. [LocalDevice]. */
    LAN,
    /** Kullanıcının tanımladığı yardımcı (sanal anahtar, sayaç, zamanlayıcı); bkz. [Helper]. Komutu buluta gitmez. */
    HELPER,
}

/**
 * Bir cihazın belirli bir andaki durumu.
 * [switches]: kanal numarası → açık mı. Tek kanallı cihazlarda tek anahtar 0'dır.
 * [power]/[voltage]/[current]: yalnızca enerji ölçen cihazlarda (POW, S40, DualR3...) dolu,
 * W / V / A cinsinden. Ölçüm yapmayan cihazlarda null kalır ve enerji arayüzü hiç gösterilmez.
 */
data class DeviceSnapshot(
    val id: String,
    val name: String,
    val online: Boolean,
    val switches: Map<Int, Boolean>,
    val uiid: Int = 0,
    val power: Double? = null,
    val voltage: Double? = null,
    val current: Double? = null,
    /** Kanal numarası → güç (W); yalnızca kanal başına ölçen cihazlarda (SPM-4Relay, DualR3) dolu. */
    val channelPower: Map<Int, Double> = emptyMap(),
    val cloud: Cloud = Cloud.EWELINK,
    /** Tuya: kanal numarası → veri noktası kodu ("switch_1", "switch" ...); komut gönderirken gerekir. */
    val switchCodes: Map<Int, String> = emptyMap(),
    /** Wi-Fi sinyal gücü (dBm, ör. -62); cihaz bildirmiyorsa null (eWeLink "rssi"). */
    val rssi: Int? = null,
    /** Sensör değerleri (sıcaklık, nem, kapı ...); ikili olanlarda 1.0 = etkin. Bkz. [Sensors]. */
    val sensors: Map<SensorKind, Double> = emptyMap(),
    /** Dimmer parlaklığı (%, 1–100); parlaklık ayarı olmayan cihazda null. Bkz. [Dimmer]. */
    val brightness: Int? = null,
    /** Parlaklığın cihazdaki adı (Tuya DP kodu ya da eWeLink parametresi); komut gönderirken gerekir. */
    val levelKey: String? = null,
    /** 3D yazıcı durumu (yalnız yazıcılarda; kalıcı kaydedilmez). */
    val printer: PrinterInfo? = null,
    /** Tuya kategori kodu (dj, cz, jtmspro, videolock ...); diğer bulutlarda null. */
    val category: String? = null,
    /** Tuya akıllı kilidin son durumu; kilit olmayan cihazda null. Bkz. [TuyaLock]. */
    val lock: TuyaLockState? = null,
    /** Alt cihazın ana birimi (SPM-4Relay → SPM-Main deviceid); bağımsız cihazda null. */
    val parentId: String? = null,
    /** Kanal numarası → kullanıcının verdiği ad (eWeLink `ck_channel_name`, eWeLink uygulamasıyla ortak). */
    val channelNames: Map<Int, String> = emptyMap(),
    /**
     * Ana ekranda kendi kartı olan tek kanal ("Kanalları ayrı kart olarak göster"): kopya yalnız o kanalı taşır,
     * komut yine gerçek cihaza o kanal numarasıyla gider. Kaydedilmez; yalnız ekranda üretilir ([channelView]).
     */
    val viewChannel: Int? = null,
) {
    val dimmable: Boolean get() = brightness != null

    val isMultiChannel: Boolean get() = switches.size > 1
    val hasSensors: Boolean get() = sensors.isNotEmpty()
    /** Alt cihazları yöneten ana birim (SPM-Main, Zigbee köprüsü): kendi rölesi yok, yalnız çevrimiçi durumu izlenir. */
    val isHub: Boolean get() = uiid in HUB_UIIDS
    /** Yalnızca sensör, ölçer ya da ana birim: açılıp kapatılacak rölesi yok (kapı, hareket, sıcaklık sensörü, Shelly EM, SPM-Main). */
    val sensorOnly: Boolean get() = switches.isEmpty() && (sensors.isNotEmpty() || power != null || isHub)
    fun sensorActive(kind: SensorKind): Boolean? = sensors[kind]?.let { it >= 0.5 }
    /** Komutlar `switches` dizisiyle gider (tek kanallı olsa da diziyle çalışan modeller dahil). */
    val usesSwitchArray: Boolean get() = isMultiChannel || viewChannel != null || uiid in CHANNEL_LIMITS || uiid in SWITCH_ARRAY_UIIDS
    val hasEnergy: Boolean get() = power != null
    /**
     * Kanalın gücü ölçülebiliyor mu: kanal başına ölçen cihazlar (veri geldiyse ya da SPM/DualR3 gibi
     * veriyi ancak istenince gönderen bilinen modeller) ve tek kanallı güç ölçerler (POW, Tuya prizler).
     */
    val hasChannelPower: Boolean
        get() = channelPower.isNotEmpty() || uiid in CHANNEL_METERING_UIIDS || (!isMultiChannel && hasEnergy)

    /** Çok kanallı cihazın tek kanalı kendi kartı için: ad [label], durum, güç yalnız o kanalınki. */
    fun channelView(channel: Int, label: String): DeviceSnapshot = copy(
        name = label,
        switches = mapOf(channel to (switches[channel] ?: false)),
        power = channelPower[channel],
        voltage = null,
        current = null,
        channelPower = channelPower[channel]?.let { mapOf(channel to it) }.orEmpty(),
        viewChannel = channel,
    )

    /** Kanalın anlık gücü (W): kanal başına ölçen cihazda o kanalınki, tek kanallı güç ölçerde cihazın toplamı. */
    fun channelPowerOf(channel: Int): Double? =
        channelPower[channel] ?: if (!isMultiChannel && channel == 0) power else null

    companion object {
        /**
         * Rölesiz ana birimler: SPM-Main (128; SPM-4Relay alt cihazlarını RS-485 ile yönetir), Zigbee Bridge (66),
         * ZBBridge-P (168). Bulutta ayrı cihaz olarak gelir ama açılıp kapatılmaz (eWeLink'te de düğmesi yok).
         */
        val HUB_UIIDS = setOf(66, 128, 168)

        /** DualR3 (126), SPM-4Relay (130). */
        val CHANNEL_METERING_UIIDS = setOf(126, 130)

        /**
         * Bulutta her zaman 4 kanallık `switches` dizisi gönderen ama daha az rölesi olan modeller → gerçek kanal
         * sayısı: Micro (77), MINIR3 (138), M5-1C (160), T5-1C (209), M5-2C (161), T5-2C (210), M5-3C (162), T5-3C (211).
         */
        val CHANNEL_LIMITS = mapOf(77 to 1, 138 to 1, 160 to 1, 209 to 1, 161 to 2, 210 to 2, 162 to 3, 211 to 3)

        /** Tek rölesi olduğu hâlde düz `switch` komutunu reddedip (4002) yalnızca `switches` dizisini kabul eden modeller: POWR316/POWR320D (190). */
        val SWITCH_ARRAY_UIIDS = setOf(190)

        /** Modelin gerçek kanal sayısından fazlasını atar (bkz. [CHANNEL_LIMITS]). */
        fun limitChannels(uiid: Int, switches: Map<Int, Boolean>): Map<Int, Boolean> {
            val n = CHANNEL_LIMITS[uiid] ?: return switches
            return if (switches.keys.all { it < n }) switches else switches.filterKeys { it < n }.toSortedMap()
        }
    }
}
