package com.macerce.switchguard.core

/**
 * Cihaza nereden ulaşılır: SwitchGuard telefonda çalışır; bazı cihazlarla yalnız aynı Wi-Fi'deyken (yerel ağ),
 * bazılarıyla üreticinin bulutu üzerinden her yerden konuşur. Kullanıcıya "evde / dışarıda çalışır mı" diye gösterilir.
 */
enum class Reach {
    /** Yalnız ev ağında: telefon aynı Wi-Fi'deyken görülür ve kontrol edilir; dışarıdayken durumu bilinmez. */
    LOCAL,
    /** İnternet (üretici bulutu) üzerinden: her yerden; internet ya da üretici sunucusu kesilince çalışmaz. */
    CLOUD,
    /** Evde yerel ağdan (hızlı, internetsiz de), dışarıda internetten. */
    BOTH;

    val atHome: Boolean get() = true
    val away: Boolean get() = this != LOCAL
    /** İnternet kesilse de evde çalışır. */
    val offlineAtHome: Boolean get() = this != CLOUD

    companion object {
        /**
         * Cihazın erişim yolu. [local]: yerel ağdan eklenmiş cihazın kaydı (yoksa bulut cihazı). [route]: eWeLink
         * cihazının kontrol yolu ([ControlRoute]; yerel ağ kontrolü kapalıysa CLOUD). [tuyaLocalKey]: Tuya cihazının
         * yerel anahtarı var. [haRemote]: Home Assistant'a dış adres yazılmış. [printerRemote]: yazıcıya dış adres
         * ya da bulut. Yardımcı ve deneme cihazlarında null (telefonun içinde, ağ gerekmez).
         */
        fun of(
            d: DeviceSnapshot,
            local: LocalDevice? = null,
            route: ControlRoute = ControlRoute.AUTO,
            tuyaLocalKey: Boolean = false,
            haRemote: Boolean = false,
            printerRemote: Boolean = false,
        ): Reach? = when (d.cloud) {
            Cloud.HELPER, Cloud.DEMO -> null
            Cloud.EWELINK -> when (route) {
                ControlRoute.CLOUD -> CLOUD
                ControlRoute.LAN -> BOTH // komut yerelden; durum ve ölçüm yine buluttan da gelir
                ControlRoute.AUTO -> BOTH
            }
            Cloud.TUYA -> if (tuyaLocalKey) BOTH else CLOUD
            Cloud.LAN -> when {
                local == null -> LOCAL
                local.brand == LocalDevice.BRAND_HA -> if (haRemote) BOTH else LOCAL
                local.isPrinter -> if (printerRemote) BOTH else LOCAL
                else -> LOCAL
            }
        }
    }
}
