# Uzaktan erişim rehberi / Remote access guide

Bu metin uygulamada (Ayarlar → Yardım), Windows sürümünde, sitede ve README'de aynı içerikle kullanılır.
Kişisel veri yok; IP örnekleri genel. Diğer dillere bu şablondan çevrilir.

---

## TR — Evden uzaktayken cihazlarıma nasıl bağlanırım?

**Önce bakın: belki hiçbir şey yapmanıza gerek yoktur.**
eWeLink (Sonoff) ve Tuya / Smart Life cihazları internet üzerinden çalışır. Bunlara dünyanın her yerinden zaten bağlanırsınız.

Bu rehber yalnızca **yerel ağda çalışan** cihazlar içindir: Shelly, Tasmota, ESPHome, Home Assistant, kameralar.

**Neden modemde port açmıyoruz?**
- Birçok ev interneti (özellikle 4.5G/5G ve fiber paylaşımlı hatlar) dışarıdan erişime kapalıdır, port açmak işe yaramaz.
- İşe yarasa bile cihazlarınızı tüm internete açar, güvenli değildir.

**Önerilen yol: Tailscale (ücretsiz, kurulumu 10 dakika)**
Tailscale telefonunuzla eviniz arasında özel ve şifreli bir bağlantı kurar.

1. **Evde sürekli açık kalan bir cihaz seçin.** Bilgisayar, Raspberry Pi ya da Tailscale destekleyen bir modem/router olabilir. Bu cihaz "köprü" olacak.
2. **Köprü cihaza Tailscale'i kurun** (tailscale.com/download) ve bir hesapla (Google, Microsoft, Apple) giriş yapın.
3. **Ev ağınızı paylaşın.** Tailscale ayarlarında "Subnet routes" bölümüne ev ağınızı yazın. Örnek: `192.168.1.0/24`. Ev ağınızı modeminizin adresinden öğrenebilirsiniz: modem 192.168.1.1 ise ağınız 192.168.1.0/24'tür.
4. **Onaylayın.** Bilgisayardan login.tailscale.com adresine girin → Machines → köprü cihazın yanındaki menü:
   - "Edit route settings" → ev ağınızı işaretleyin.
   - "Disable key expiry" → açın (yoksa birkaç ayda bir bağlantı düşer).
5. **Telefonunuza Tailscale'i kurun**, aynı hesapla giriş yapın ve açık bırakın.
6. **Cihazlarınıza sabit adres verin.** Modem ayarlarında (DHCP / adres rezervasyonu) her cihaza sabit IP verin, adres değişmesin.
7. **SwitchGuard'da cihazları evdeki adresleriyle ekleyin** (ör. 192.168.1.50). Başka bir şey yapmanız gerekmez.

**Sonuç:** Evdeyken de dışarıdayken de aynı adres çalışır. Eve gelince hiçbir ayarı değiştirmeniz gerekmez.

**Bilmeniz gerekenler**
- Köprü cihaz kapanırsa ya da ev interneti kesilirse, dışarıdan yalnızca yerel cihazlara ulaşamazsınız. eWeLink ve Tuya etkilenmez.
- Tailscale telefonda VPN olarak görünür. Bu normaldir.
- **İnternetiniz evden geçmez.** Telefon yalnızca ev cihazlarına bağlanırken evin bağlantısını kullanır. YouTube, WhatsApp gibi her şey telefonun kendi bağlantısından (mobil veri ya da bulunduğunuz yerin Wi-Fi'si) gider. Evin kotası harcanmaz, internetiniz yavaşlamaz. (Tailscale'deki "Exit node" özelliği tüm interneti evden geçirir; bu kurulum için gerekmez, açmayın.)
- Bulunduğunuz yerin ağı da sizin ev ağınızla aynı adresleri kullanıyorsa (ör. ikisi de 192.168.1.x) ev cihazlarına ulaşılamayabilir. Böyle bir durumda mobil veriye geçin.
- Bağlanamıyorsanız: telefonda Tailscale açık mı, köprü cihaz açık mı, 4. adımdaki onay verildi mi, bunlara bakın.

---

## EN — How do I reach my devices when I'm away from home?

**First check: you may not need anything.**
eWeLink (Sonoff) and Tuya / Smart Life devices work over the internet. You can already reach them from anywhere.

This guide is only for **local-network devices**: Shelly, Tasmota, ESPHome, Home Assistant, cameras.

**Why not open a port on the router?**
- Many home connections (especially 4G/5G and shared fibre lines) can't be reached from outside, so port forwarding doesn't work.
- Even when it works, it exposes your devices to the whole internet, which isn't safe.

**Recommended: Tailscale (free, about 10 minutes)**
Tailscale creates a private, encrypted link between your phone and your home.

1. **Pick a device that's always on at home.** It can be a PC, a Raspberry Pi or a router that supports Tailscale. This device will be the "bridge".
2. **Install Tailscale on the bridge** (tailscale.com/download) and sign in with an account (Google, Microsoft or Apple).
3. **Share your home network.** In Tailscale settings, under "Subnet routes", enter your home network, e.g. `192.168.1.0/24`. You can work it out from your router's address: if the router is 192.168.1.1, your network is 192.168.1.0/24.
4. **Approve it.** On a computer, go to login.tailscale.com → Machines → the menu next to the bridge:
   - "Edit route settings" → tick your home network.
   - "Disable key expiry" → turn it on (otherwise the link drops every few months).
5. **Install Tailscale on your phone**, sign in with the same account and leave it on.
6. **Give your devices fixed addresses.** In the router settings (DHCP / address reservation), give each device a fixed IP so it doesn't change.
7. **Add the devices in SwitchGuard using their home addresses** (e.g. 192.168.1.50). Nothing else is needed.

**Result:** The same address works at home and away. When you get home, you don't need to change any settings.

**Good to know**
- If the bridge is off or the home internet is down, you can't reach the local devices from outside. eWeLink and Tuya keep working.
- Tailscale shows up as a VPN on the phone. That's normal.
- **Your internet doesn't go through your home.** The phone uses the home connection only to reach your home devices. Everything else (YouTube, WhatsApp, etc.) uses the phone's own connection (mobile data or the Wi-Fi where you are). It doesn't use your home data allowance or slow your internet down. (Tailscale's "Exit node" feature sends all traffic through home; this setup doesn't need it, so leave it off.)
- If the network you're on uses the same addresses as your home network (e.g. both 192.168.1.x), you may not reach your home devices. If that happens, switch to mobile data.
- Can't connect? Check that Tailscale is on on the phone, the bridge is on, and the approval in step 4 was done.
