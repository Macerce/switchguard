# Changelog

[Türkçe](CHANGELOG.tr.md)

Newest first. Versions are **major.minor.patch**: patch = fixes, minor = new features.

---

## 2.88.0 — 2026-12-24
**New**
- If a loop or automation is running on a device, the app asks before you turn it on or off by hand and names what is running. It covers the app, areas and groups, the standby screen, TV, QR codes and voice/chat commands. On by default; switch it off per device in the device details.
- Device details → "Protect from bulk actions": while a loop or automation is running on the device, groups, areas, scenes and "all" commands leave it alone. Skipped devices are written to the history. Off by default.

## 2.87.3 — 2026-12-23
**Improved**
- First Google Play and GitHub release of the smart lock support (2.87.1–2.87.2), combined with the clearer location explanation from 2.86.2. The privacy policy now describes how lock data, photos and passwords are handled.
- Website and privacy policy links open the new site, switchguardapp.com. New QR codes use the new address; codes you already printed keep working.
- Turkish capital letters are written correctly in headings ("CİHAZ", "ÇEVRİMDIŞI").

## 2.87.2 — 2026-12-18
**New**
- Live camera view on Tuya video/camera door locks (`videolock` and camera locks, HLS), with mute/unmute, fullscreen, 90° rotation and one-tap live frame capture.
- One-tap "Take photo" on `videolock` models without a photo-only DP (`SmartLock_Wbrl`) now captures a current snapshot from the live stream automatically; rotated cloud snapshots (`angle`) are corrected and can also be rotated manually.

**Fixed**
- Remote locking on Tuya `videolock` models (e.g. `SmartLock_Wbrl`) now uses the Smart Lock ticket/door-operate flow instead of the ignored `manual_lock` DP, with fallback to DP commands on other lock models and extended state polling after lock/unlock.
- Door history and unsupported-feature errors (`2009` on models without dynamic passwords) now sign query parameters in canonical alphabetical order and show clear messages without false authentication warnings.

## 2.87.1 — 2026-12-18
**New**
- Full support for Tuya smart door locks, including locks shared from another account through home sharing. The device page shows lock state, door open/closed, battery, sleep state and the last unlock method.
- Remote unlock (with a confirmation dialog) and lock. When someone requests a remote unlock at the door, a countdown strip and a notification appear.
- Camera locks: take a snapshot, decrypt and show the photo, zoom, save and share.
- Door history (fingerprint, password, card, face, app...), lock settings (auto-lock, volume, doorbell tone, photo mode, sleep...) and passwords (5-minute dynamic password, timed guest password). Every button and setting appears only if that lock supports it; features are read from the lock and refreshed with "Rescan features".
- Lock alarms: duress, tampering, impact and wrong attempts are critical (the alarm sounds if the device is monitored); doorbell, door left open and low battery arrive as notifications. An old alarm kept in the lock's memory does not ring again on startup.

## 2.86.2 — 2026-12-21
**Fixed**
- The location permission explanation now states plainly, for each use, which data is collected, what it is used for, when it is collected and who it is shared with (sunrise/sunset and weather, zone automations, zone map), so the purpose of location use is clear before Android asks for permission.

## 2.86.1 — 2026-12-17
**New**
- Voice and typed commands understand chained, conditional and event-based sentences: "turn on the light in 5 minutes, then turn it off 20 minutes later", "at 18:30 turn on the garden", "turn on the living room if the pump is on", "when the door turns on, turn on the hall light", "every day at 7:00 turn on the boiler", "at sunset turn on the garden". Event-based ones are added as rules in the Automation tab; pending ones stop with "cancel timers".
- New template "Power warning light": when a device's power rises above or drops below a threshold, the alarm sounds and a chosen light blinks; on/off times, how many blinks and stopping when power is back to normal are adjustable.

**Changed**
- On the Devices screen every card (multi-channel relay cards included) can be held and dragged, also into another area. If a card is released without moving, the screen says what to do.
- The standby screen uses the same spacious, glass-like design as the Devices screen.
- The door, lock, garage and shutter window is now full screen with numbered steps: each step says what to choose, and anything missing is shown above Save.
- 3D printer support and the 3D house view were removed (the floor plan keeps its top view).
- Location permission windows: the background location use (zone automations, even when the app is closed) is shown first, in bold, in a highlighted box.

## 2.86.0 — 2026-12-17
**New — redesigned look**
- Every screen has a new, softer design: glass-like cards, gentle gradients, a floating bottom bar and smoother transitions, in both dark and light themes. New app icon.

**Removed**
- Security cameras (live view, multi-view, playback, Synology) have been removed from the app. Switches, sensors, automations, places and everything else work as before.

## 2.85.2 — 2026-12-16
**Changed**
- Every location permission window now lists all the ways SwitchGuard uses location (sun and temperature rules, background zone automations, map), whichever feature asks for it.

## 2.85.1 — 2026-12-16
**New**
- Cameras follow the network: on the home Wi-Fi they connect to the local address, and when Wi-Fi drops they reconnect through the remote address by themselves. For Synology, enter the NAS's local IP as the address and your QuickConnect ID as the remote address.

- Synology over QuickConnect: the relay address from the first QuickConnect answer is tried directly (faster), and when the NAS can't be reached the real reason is shown instead of a misleading stream error.

**Fixed**
- The camera add/edit windows (including Recorder NVR/DVR) no longer bounce up and down while typing with the keyboard open.

## 2.85.0 — 2026-12-15
**New — Synology QuickConnect**
- Instead of the NAS IP address you can type your QuickConnect ID. On the home network live view is full video; away from home it is lighter MJPEG video over Synology's relay (the same route the DS cam app uses), and recordings play normally.
- For full-quality live view from anywhere, the camera window explains how to use Tailscale (install it on the NAS and the phone, then enter the NAS's 100.x.x.x address).

## 2.84.0 — 2026-12-15
**New — Synology Surveillance Station**
- Add cameras from a Synology NAS: choose "Synology Surveillance Station", enter the NAS address and your DSM account. The Recorder (NVR/DVR) option adds every Surveillance Station camera by name, in its own folder.
- Live view uses the stream the NAS shares; works remotely too with the external address.
- Playback: recordings on the NAS are listed on the timeline and play one after another.
- Cameras card on the Devices screen can be moved to the top or the bottom (⋮ menu on the card).

## 2.83.0 — 2026-12-15
**New — camera multi-view and playback**
- Multi-view: watch cameras in a 1, 4, 9 or 16 split; swipe for the next page. Tap a picture to select it (sound, photo and playback follow it), double-tap to enlarge it.
- Turn the phone sideways for full screen (live, multi-view and playback); controls appear when you tap.
- Playback from the camera's memory card or a DVR/NVR: Hikvision, Dahua and Uniview, plus ONVIF Profile G recorders. Day picker, a draggable timeline that shows recorded parts (Hikvision, Dahua), 30 s back/forward, pause and photo.
- NAS or other recorders: enter a playback address with time placeholders in the camera settings.
- Devices screen: a Cameras card with previews, Multi-view, and Add: a single camera or a whole recorder (NVR/DVR) with all its channels at once, in its own folder.
- Cameras page shows folders; a folder can be watched together, renamed or deleted.

## 2.82.0 — 2026-12-13
**Changed — simpler Devices screen**
- One calm status plate at the top: monitoring state and last update on one line, home power as a large figure, device counts beside it. Tap the power figure for Home energy.
- An offline device shows as a single amber strip right under the plate; tap it to list offline devices.
- Areas are now a row of chips (All · Area · On · Offline · + New area) instead of large cards. Picking an area shows its devices with "All on / All off" and a ⋯ menu (choose devices, exclude, rename).
- Devices are list rows: icon, name, state and an on/off button. Multi-channel devices show each channel on its own line with its number, name, state, power and button.
- Places (floor plans), cameras and doors moved to the end of the list as a single shortcut row; they are also in the ⋮ menu.
- The small/large card setting is gone (every device is one row). Edit layout keeps priority, order, hide and area.

## 2.81.1 — 2026-12-15
**Fixed**
- Camera live view: with some cameras (e.g. Uniview) that send the stream time in a non-standard form, live video failed with "IO_UNSPECIFIED" and only the thumbnail showed. Live video now opens on these cameras; an unrecognised time value is treated as live.

## 2.81.0 — 2026-12-13
**New**
- **Sensor silence alert**: a sensor that looks online but has sent no new value for a chosen time (default 2 h for temperature/humidity, 24 h for door/motion/water) triggers an alarm or notification once; history notes when data comes in again. Set it on the device page under Sensor alerts, or use the new "when sensor data stops" trigger in rules.
- **Scan a QR command in one tap**: new app-icon shortcut and a Quick Settings tile open the in-app QR scanner.
- **Remote access step by step**: a guide for reaching Shelly, Tasmota, ESPHome, Home Assistant and cameras when away (Tailscale, no port forwarding). Settings → Help, "What works from where?", and Add device (LAN).

**Fix**
- Turkish percentages no longer get a fixed suffix ("%99'i") in energy insights and the battery alert.

## 2.80.0 — 2026-12-13
**New**
- **Rule rehearsal**: in the rule editor, the flask button shows what the rule would do at a chosen time with the devices' current states — which conditions pass, when each action would run, and other rules that switch the same device the other way. No command is sent.
- **Command tracking**: an automation command that fails now keeps a single history entry that is updated through every retry and the final result; a pending retry can be cancelled from the history.
- **Energy data source**: device energy reports (screen, PDF, CSV) state where the numbers come from — power readings, the device's own counter, or both — with the last sync time and coverage, so missing data is not mistaken for zero use.
- **Devices**: an offline device is shown at the top with the time it was last connected; the power figure is labelled "Main meter" when a main meter supplies it.
- **Rule editor**: a fixed "IF … THEN …" summary at the top; tapping a line opens that trigger or action.
- **Standby board**: "Upcoming" also lists fixed-time rules and extra triggers; rules whose conditions are checked at that moment are marked "Planned".

**Fixes**
- Automation retries no longer stop after the second failed attempt (third attempt and the final warning now happen; also for cycles and loop guard). A late result of an older command no longer re-schedules it after a newer command.
- A channel power "below" rule no longer fires on the last reading kept while the device is offline; the timer restarts when the connection comes back.
- A rule whose time has passed but is blocked by its time window or a condition no longer wakes the service every 50 ms; it waits for the window to open or a state change.
- Standby board: each channel card shows that channel's own power (not the device total) and starts with the channel number so long names stay distinguishable.
- Home power is computed the same way on Home energy, Devices, the standby board, TV and the briefing (main meter if present, otherwise the plugs).
- SPM: a first sync just after midnight no longer moves part of today's energy into yesterday; day and range reports now add up the same.
- Report coverage can no longer exceed the period (e.g. 90 minutes in an hour); counter time is only counted up to the last sync.
- Stopping monitoring now asks first, explains what stops, and offers "Silence only" while an alarm is active (48 dp labelled button).
- AI help: cameras (RTSP/ONVIF) are described correctly instead of being listed as unsupported.

## 2.79.2 — 2026-12-13
**Fix**
- **Power-on state** rows now look like the rest of the app (same On / Off / Last state capsule as the alert rules, with proper card spacing).

## 2.79.0 — 2026-12-13
**New**
- **Power-on state**: on the device page, choose what each relay does when power comes back after an outage — **On**, **Off** or **Last state**. This is the device's own setting (it works even when the phone is off). Shown for eWeLink devices that report it (single-channel `startup`, multi-channel per channel) and for Tuya devices with `relay_status`.

## 2.78.0 — 2026-12-12
**New**
- **SPM energy from the relay units' own memory, per channel and in total**: each SPM-4Relay keeps the daily energy of each of its 4 channels for the last 180 days. The app now asks for it every hour the way the eWeLink app does (over the real-time connection), fills in the past 180 days on the first run and builds the daily / weekly / monthly / yearly reports from it, so they no longer depend on live wattage while the app is in the background. On the device page, "All" or a single channel can be picked; the PDF/CSV report follows the choice. Works for up to 32 relay units (128 channels) on one SPM-Main; requests are spaced out and unanswered channels are asked again.

## 2.77.0 — 2026-12-12
**Improvement**
- **eWeLink energy reports from the device's own meter**: power meters such as the POWR316 count their energy themselves (monthly kWh counter, kept in the cloud). The app now reads this counter every hour (one request per device) and from every real-time and local-network message, and the daily / weekly / monthly / yearly reports use it. Until now the report multiplied wattage by time, and in the background (no live power request) the last reading could be held for a long time, so the report could be too high or too low. Earlier periods still use the wattage readings.

## 2.76.0 — 2026-12-12
**Improvement**
- **Live eWeLink power the way the eWeLink app does it**: the live-power request now goes over the existing real-time connection instead of a separate cloud request, every 50 seconds for a 60-second window (like the eWeLink app), so it no longer counts against eWeLink's request limit. The device answers within a second and then reports each change itself. Models whose format is not yet known are asked once the old way first. On the same Wi-Fi, readings also keep coming straight from the device over the local network (POWR316: about every 2 seconds while the load changes).

## 2.75.0 — 2026-12-11
**Fix**
- **eWeLink power readings no longer freeze**: the eWeLink cloud sends live power (POWR3/POWR316, S40, SPM, DUALR3…) only when asked. Until now the app asked only for channel-power rules and while a device page was open, so "power above / below" rules, power conditions, the device list and home-screen widgets could keep an old value (tested on a POWR316: the server it powers went from 5 to 79 W, the list stayed at 6 W). Now power is requested for every rule that reads it, for devices shown in widgets (only while the phone screen is on, to stay within eWeLink request limits) and while the device list is on screen; widgets hide a reading that is more than 3 minutes old instead of showing a frozen one, and a widget no longer keeps an old wattage when the last change arrived within its 15-second refresh limit (it stayed at 69 W after the load ended). The "no power data" warning now covers all power rules.

**New**
- **Energy report for any date range**: Export report › Choose a date range… exports PDF or CSV for the days you pick (one day hour by hour, longer ranges day by day), not only a day, month or year.

## 2.74.0 — 2026-12-11
**New**
- **Bulk commands with exceptions** (chat, voice, Telegram): "turn off all lights except kitchen" or "salon hariç tüm ışıkları kapat" switches every matching device except the named one. "Everything" commands still ask for confirmation and do not take exceptions.

**Improvements**
- **Lower memory use** (Google Play memory guidelines): camera snapshots are decoded at the size they are shown (thumbnails at most 640 px, full view 1920 px) instead of full camera resolution; camera thumbnails and image streams stop fetching while the app is in the background; the map tile cache is limited by size and released when the app is hidden, so the monitoring service keeps less memory.

## 2.73.3 — 2026-12-09
**Fix**
- **Home Assistant**: when adding a Home Assistant entity from "Add device (local network)", the Save button stayed disabled, so the entity could not be added. The hidden address field (the server URL) was being checked as an IP address; it is now checked only when the field is shown.

## 2.73.2 — 2026-12-07
**Fix**
- **Google Play availability**: the QR scanner's portrait-only screen and the local-network Wi-Fi permissions had made portrait screens and Wi-Fi hardware required, so Android TV boxes, Ethernet-only devices and cars could no longer install the app. Both are optional again, and OpenGL ES 3.0 is no longer declared (devices without it show the floor plan as a flat isometric drawing instead of 3D); the Play bundle includes x86/x86_64 again (Chromebooks).
- Settings › Privacy policy opens the policy on the SwitchGuard website (same address as on Google Play; now also covers cameras and QR commands).
- ONVIF camera search no longer crashes on devices without Wi-Fi hardware.

## 2.73.1 — 2026-12-06
**Fix**
- **QR scan crash**: tapping "Scan a QR command" closed the app; the scanner now opens (and if it can't, a message is shown instead of a crash).

## 2.73.0 — 2026-12-06
**New**
- **QR commands** (Settings › QR commands): turn one task into a QR code and stick it where you need it — turn a device or channel on/off/toggle, set a dimmer's brightness, run a scene, run/enable/disable an automation, start/stop a cycle, open a lock or gate, open/close/position/stop a shutter or garage door, or set Home/Away. Scan it with the phone camera or the in-app scanner. Codes made on this phone run straight away; codes made elsewhere (or critical ones such as unlocking a door) ask first. Share the code as a printable image.

## 2.72.0 — 2026-12-05
**Improvement**
- **One history line per cycle run**: History no longer lists every relay switch a cycle makes. Each run is a single line that updates while it runs — e.g. "Cycle “Pool” finished · 14:09–14:40 · 24 switches". Failed commands are still listed.
- **SPM-4Relay over the local network (trial)**: commands are tried on the local network first (the relay unit's own address, then SPM-Main) and fall back to the cloud.

## 2.71.1 — 2026-12-05
**Fixed**
- **SPM-4Relay state on the cards**: the eWeLink cloud answers commands to SPM relays with error 4002 even though the relay switches, and it does not report the change back. SwitchGuard now reads the relay's state after a 4002, counts the command as done when the relay switched, and shows the new state on the card right away (before, cards did not change, and cycles and rules retried commands that had already worked).

## 2.71.0 — 2026-12-05
**New**
- **Cycle delay**: a "Delay" setting under the cycle's Advanced options (1–10 s with the buttons, longer by tapping the value). When the cycle moves on, the relay switching on starts first and the ones switching off follow after the delay — e.g. pump 2 starts, pump 1 stops 5 s later.

**Fixed**
- **Cycle transitions**: without a delay, switch-offs now always go before switch-ons. When a cycle wrapped around (relay 3 → relay 1), relay 1 used to switch on before relay 3 switched off.

## 2.70.2 — 2026-12-05
**Fixed**
- **Cycle countdown per channel**: on split channel cards (SPM-4Relay …) each channel now shows its own time — a "one after another" cycle shows when that channel's turn comes; channels outside the cycle show nothing (before, every channel of the device showed the same time).

## 2.70.1 — 2026-12-04
**Fixed**
- Unnamed split channel cards now follow a language change without restarting (lint fix that stopped the GitHub build).

## 2.70.0 — 2026-12-04
**New**
- **Show channels as separate cards**: a switch on a multi-channel device's page (SPM-4Relay, 4CH, DualR3 …) puts every channel on its own home-screen card with its own name, power button and (if measured) watts. Tapping the card opens the device page; in edit mode the device stays a single card.
- **Channel-to-channel triggers**: the channel picker in rules and "Linked device" shows channel names ("1 · Pool pump 1"); one channel of a device can switch another. Timers, chat and the "what controls this device" list use channel names too.

**Improvement**
- **Icon guess**: the last word of the name wins, so "Pool light" gets a light icon and "Pool pump" a water icon.

## 2.69.1 — 2026-12-04
**Improvement**
- **Tested devices**: SONOFF SPM-Main + SPM-4Relay added to the list (main unit and connected relay units, on/off of 4 channels, per-channel voltage/power, channel names). Scheduled pool pump and light operation is still being tested.

## 2.69.0 — 2026-12-04
**New**
- **Sonoff SPM (SPM-Main + SPM-4Relay)**: SPM-Main is now shown as a main unit instead of a switch (router icon, no power button, "n sub-devices" on its card). Its page lists the connected relay units (up to 32); a relay unit's page shows its main unit and whether it is online. For the main unit only offline/online alerts can be chosen. On the home screen it is a slim full-width strip.
- **Channel names**: on multi-channel devices (SPM-4Relay, 4CH, DualR3 …) each channel can be named from the device page (e.g. "Pool pump 1", "Pool light"). The name is used on channel buttons, in rules, scenes, groups, cycles, widgets, event history and the daily summary, and is included in backups. Unnamed channels use the name set in the eWeLink app, if any.

**Improvement**
- **No gaps on the home screen**: a half-width card left alone before a wide card is paired with the next half-width card (order is unchanged in edit mode).

**Fix**
- **SPM-4Relay channel power**: live readings only arrived for channel 1; each switched-on channel is now requested separately, so every channel's power updates (including the channel-power-low trigger).

## 2.68.0 — 2026-12-04
**New**
- **Tested devices**: Settings → Help & about → Tested devices lists the models confirmed working in a real installation and which features were tested on each: SONOFF POWR316, SONOFF MINIR4, SONOFF BASICR2 (eWeLink) and the Bilicra Join plug (Tuya / Smart Life). Testing continues and more models will be added.

## 2.67.0 — 2026-12-04
**Improved**
- **Device and area pages open as a sheet**: tapping a device or area card on the Devices screen slides its page up from the bottom while the list behind it dims and blurs (blur on Android 12+). Close it by dragging the handle or pulling down from the top of the page, tapping outside, the close button or Back. A device opened from an area slides over the area page. Tablets with the two-pane layout and TV are unchanged.

## 2.66.1 — 2026-12-04
**Fix**
- **Sonoff POWR316 / POWR320D live power**: the app asked these meters for live readings in a format they reject, so the watts on the device page could stay frozen. Live power now updates while the page is open.

## 2.66.0 — 2026-12-04
**New: what works from where? (local / internet)**
- A **"Where it works"** card on every device page: whether the device works **on the home network only**, **over the internet from anywhere**, or **locally at home and over the internet when away**, with ticks/crosses for at home, away and when the internet is down.
- **"What works from where?"** guide (Settings and device page): brand-by-brand home/away support, the fact that rules run on the phone, and ways to reach local devices when away (a phone at home + Telegram, Home Assistant remote address, Tailscale).
- When none of the local devices are visible (the phone is probably away), the Devices screen explains why.
- The rule editor notes when a rule uses a home-network-only device: "this rule runs while the phone is on the home Wi-Fi".

**New: rules**
- **Trend trigger**: "when the sensor value rises / falls fast" fires once when the value changes at least the given amount per hour over the last 30 minutes (e.g. a freezer warming 3 °C per hour: the door was left open).
- **History condition**: the sensor's **average, lowest or highest** value over the last 1–72 hours is above/below a threshold (e.g. turn on the dehumidifier if the 24-hour humidity average is above 70%).
- **Home Assistant buttons**: HA button / doorbell event entities (`event.*`) can be added; the "Button pressed" trigger works with single/double/triple/long presses.

**New: devices**
- **Smoke, gas and carbon monoxide detectors** (Tuya smoke/gas/methane/CO/multi detectors, Home Assistant smoke/gas/carbon_monoxide sensors). When such a device is first seen, an **alarm alert is set up automatically** and it rings during quiet hours too.
- **Breaker / meter fault alert**: Tuya breakers' fault report (short circuit, leakage current, overpower) shows as "Fault"; an alarm is set up automatically.
- **Three-phase Tuya meters and breakers**: per-phase voltage/current/power is read; total power is shown.
- **Older Tuya devices (device22)** can now be read over the local network; previously they were "not supported".

**Improvement**
- **No false "offline" alarm during firmware updates**: when a Shelly reports that it started updating, SwitchGuard waits up to 10 minutes while it restarts; no alarm if it comes back in time.

## 2.65.0 — 2026-12-03
**New: start rules with a physical button (Shelly)**
- New trigger **"Button pressed"**: a **single, double, triple or long** press on a wall button wired to a Shelly Plus, Pro, Gen3 or Gen4 input starts a rule. For example: double press for an "everything off" scene, long press for a critical alarm (panic button). On devices with several inputs you pick the input. The input must be in button mode on the Shelly.
- Input-only devices such as **Shelly i4** (Plus i4, i4 Gen4) can now be added; they are used for button events.
- SwitchGuard keeps a **local WebSocket** open to Shelly Gen2+ devices: presses and on/off changes arrive instantly instead of waiting for the 5-second poll. Password-protected devices use the saved password; the connection reconnects by itself.
- Two presses in a row both run (the 10-second repeat limit between rules does not apply to buttons).

**Fix**
- **Renamed Shellys were not found on the network**: since Shelly firmware 2.0 the device's network name can be the name you gave it ("Living room"), and SwitchGuard only looked for names starting with "shelly". It now also listens for the Gen2+ `_shelly._tcp` announcement, so the device is found whatever its name.

## 2.64.0 — 2026-12-02
**New: Places, floor plans and a 3D home view**
- **Places** (Home, Workplace, Other): each place has its own floor plan, and areas (rooms) sit inside it. You can start from a sample plan: a home (living room, kitchen, hallway, bedroom and kids' room, bathroom, garage, garden, front door) or a workplace (production line, warehouse, office, corridor, WC, parking, front door, perimeter).
- **Plan editor**: drag rooms to move them, drag their corners to resize (half-metre grid), pick the floor type (room, tiles, corridor, concrete, garden, paved), tap a wall to add a door, and place devices on the plan. Putting a device in a room also assigns it to that area.
- **Real 3D view** (Filament engine: sunlight, soft shadows, ambient occlusion): a cut-away model of the house with simple furniture by room type (bed, sofa, kitchen counter, bathtub, car, trees, racks, production line); a room with a light on gets a warm room light, rooms with a door or water alarm get a red outline, and devices show their live state (on, off, temperature, watts). Tap a device to switch it. Drag to orbit, two fingers to pan and zoom.
- **Zoom into an area**: tap an area and the camera flies to it, the other areas dim and the selected one stands out; tap it again to open the area's page.
- **Home plan on the standby screen**: every place is a standby widget. Tap an area to zoom in; tap again and the app opens, growing out of that area, focused on it.

**New: Cameras**
- Cameras that share their picture over **RTSP or ONVIF**: **ONVIF network search**, templates for Hikvision/HiLook/Annke, Dahua/Amcrest/Lorex, Reolink, Axis, Uniview, Hanwha Wisenet, TP-Link Tapo/VIGI, Foscam, EZVIZ (local RTSP), NVR/DVR channels and custom RTSP addresses. Cameras that only work with their own cloud app are not supported.
- Live view (high/low quality, sound, save photo), ONVIF **PTZ** (pan, tilt, zoom), camera grid (snapshots or live).
- **Remote viewing**: with an external address (DDNS + port forward, or Tailscale/VPN) it is used when the local address can't be reached; the screen shows "Local / Remote".
- Cameras can be placed on the plan and in areas; an area's page shows its cameras.

**New: Door locks, garage doors, gates and shutters**
- Any existing relay (eWeLink, Tuya, Shelly, Home Assistant ...) can act as a **door lock**, **garage door**, **gate / barrier** or **shutter / blind**.
- Locks and doors: pulse (the relay turns on and off again after a set time, or the device's own inching), single-button remote or separate open/close relays, open/closed state from a door sensor, confirmation before running.
- Shutters: up and down relays (never both on), up/stop/down and **go to position** (estimated from the full travel time).
- Controlled from the home screen, the area page and the plan.

## 2.63.0 — 2026-12-02
**New: 3D printers**
- **Bambu Lab** (X1, P1, A1, H2D): on the local network through the printer's own connection (with the access code from its screen; also in "LAN Only" mode) and **remotely with your Bambu Lab account** (cloud). Printers are found automatically; signing in brings your printers with their access codes, so they are watched over the local network at home and through the cloud when away.
- **Prusa (PrusaLink)**, **Creality** (K1, K2, Hi, Ender-3 V3 stock firmware), **Elegoo** (Centauri Carbon, Saturn, Mars), **Klipper/Moonraker** (Voron, Sovol, Qidi ...) and **OctoPrint**. OctoPrint, Klipper and PrusaLink can have a **remote access address** (Tailscale, Cloudflare Tunnel, OctoEverywhere), used when the local address does not answer.
- Printer page: state, progress, layer, **elapsed / remaining time and finish time**, **nozzle, bed and chamber temperatures** (with targets), fans, speed and light. Controls the printer allows: pause / resume / stop, nozzle and bed temperature, speed mode, chamber light.
- **Print history and run times**: every finished print (file, start, duration, result), total print time, completed jobs, longest print. Notifications when a print finishes, fails or pauses.
- Temperatures, progress and time left work as sensors: history charts, sensor alerts and automations (e.g. "turn the plug off when the print finishes", "alarm if the nozzle exceeds 260 °C").

## 2.62.0 — 2026-12-02
**New**
- **Network name and fixed IP per device**: when adding a local device (and later under Network and IP on its page) you can type the Wi-Fi name it lives on and an optional fixed IP. SwitchGuard searches for it only while the phone is on that network; on other networks it isn't searched and no local command is sent to it, so a device with the same IP on another network can never be switched by mistake. Tuya plugs read over the local network get the same card; a fixed IP is tried when the plug doesn't announce itself (protocol version found automatically).
- **Home Assistant panel** (Devices → ⋮ → Home Assistant): all devices grouped by area with their entities, live states, attributes and the last 24 hours; every command Home Assistant offers for an entity (with its options, in your language); devices Home Assistant found on your network and every integration and helper, set up with Home Assistant's own steps (forms, menus, validation, browser sign-in); installed integrations and their status.
- **Dimmers**: a large light panel replaces the power button on dimmable lights (tap to switch, slide to dim, warm glow that follows the level). Works with eWeLink dimmers (D1 and similar), Tuya dimmers and light strips, Home Assistant, Hue and ESPHome lights.
- **Thermostat dial** for Home Assistant climate devices: drag the ring or use − / +, pick Heat, Cool, Auto and other modes; the room temperature is marked on the ring.

**Fixed**
- A local device that was on when added no longer raises a false "turned on" alarm on its first reading.
- A Tuya plug whose local key is rejected is asked for a new key at most every 15 minutes (cloud quota).

## 2.61.1 — 2026-12-01
**Fixed**
- Tuya local network: no connection attempts while the phone has no Wi-Fi/Ethernet (mobile data only); it reconnects as soon as Wi-Fi returns.

## 2.61.0 — 2026-12-01
**New**
- **Tuya on the local network**: Tuya / Smart Life plugs with power metering are read directly over your Wi-Fi when the phone is on the same network (Settings → Monitoring → Local network control): no cloud and no API quota. The plug pushes changes at once; while the app is open its power, current and voltage are re-measured every 5 s, in the background every 30 s while it draws power. The local key is fetched once from your Tuya cloud project. Protocols 3.3, 3.4 and 3.5 are supported. A plug read locally is no longer polled from the cloud.
- **eWeLink**: if a metering device puts its power reading into its local-network announcement, it is now used too.

## 2.60.0 — 2026-12-01
**New**
- **Fetch from cloud** (Home energy): fetches the latest state from eWeLink and Tuya and the Tuya plugs' meter records right away; the report updates when they arrive.
**Improved**
- **Refresh** (Devices → ⋮ and pull down) now also refreshes Tuya devices and the plugs' meter records, not only eWeLink.

## 2.59.1 — 2026-12-01
**Fixed**
- **Tuya API quota**: the close power reading added in 2.58.1 could use up Tuya's free monthly quota (~26,000 requests) within a day while the app stayed open. Plugs are now polled only when Tuya's live messages are not reaching this device (the messages already carry every reading the plug reports), at most every 30 s while the app is open and 60 s in the background, 15 min per run, and never more than 3,000 requests a month.

## 2.59.0 — 2026-12-01
**Improved**
- **Energy reports from the plug's own meter (Tuya)**: daily/weekly/monthly kWh and cost for Tuya plugs are now calculated from the plug's built-in energy counter ("add_ele"), not from the watt readings the app happened to see. Readings are fetched from the Tuya cloud's device log every hour (and when the app opens), so nothing is lost while the phone was off, asleep or offline — the cloud keeps 7 days. Peak watts still come from real readings. Plugs without a counter work as before.

## 2.58.1 — 2026-12-01
**Fixed**
- **Tuya power readings**: watts of a running Tuya plug no longer stay frozen or missing between message-service updates. While the app is open, every switched-on Tuya plug's real reading is fetched from the Tuya cloud every 3 s; in the background a plug drawing 20 W or more is read every 10 s (up to 30 min per run). Only values the device itself reported are shown.

## 2.58.0 — 2026-11-30
**New**
- **Linked device** (Automations → Add → Linked device): in one screen, "when this device turns on, turn that one on too; when it turns off, turn that off" — with an optional turn-off delay, or "turn it off after a set time" instead. Tapping such a rule opens the same simple screen again; "Open in full editor" adds conditions.
- **Countdown on device cards**: when a rule step, a "stayed on for" rule or a running cycle is about to switch a device, its card shows "Off in 4 min 12 s" / "On in …".
- **Type any duration**: tap the value of a − / + picker (delays, durations, offsets, counts) to type an exact number in seconds, minutes or hours instead of stepping through 1-2-3-5-10.

## 2.57.1 — 2026-11-26
**Improved**
- **What controls this device?** can now delete a timer from the device (with a confirmation). Timers added on the device page in SwitchGuard are marked as such; the device page's timer list refreshes after closing the page.

## 2.57.0 — 2026-11-26
**New**
- **What controls this device?** (device page): one tap shows everything that can switch the device — the timers on the device itself (read live; each marked as written by a SwitchGuard rule, by a deleted rule, or set in the eWeLink app) and the SwitchGuard rules (directly or through a group, area, scene or cycle; switching it or only watching it), scenes, cycles, groups and areas.
- The device's timer list also shows which SwitchGuard rule wrote a timer.

## 2.56.2 — 2026-11-26
**Improved**
- **Write to device** keeps track of the timers it wrote. After you change such a rule, the app asks to update the device (or to remove the old timers if the rule can no longer run there); after you delete it, the app asks to remove its timers from the device too. Writing again replaces the old timers instead of leaving extra ones. The rule editor shows a note when a rule is on the device.

## 2.56.1 — 2026-11-26
**Improved**
- Area cards on the home screen use the same style as device cards: when something in the area is on, the card stays calm with an amber icon and a thin amber edge.
- README screenshots renewed (home screen with areas, standby, chat, AI help, home energy, rule editor, two-pane tablet).

## 2.56.0 — 2026-11-26
**New**
- **Home energy** (Devices → ⋮ → Home energy): the whole home in one page — power now, day/month/year total and cost, bar chart, previous period, and each device's share. A Shelly EM / Pro 3EM is used as the main meter: plugs are shown as its parts (nothing counted twice) and the rest appears as "not measured".
- **Home Assistant sensors and climate**: temperature, humidity, battery, light, door/window, motion and leak sensors, and climate entities (on/off plus room temperature and humidity) can be added from Home Assistant. They work in rules, sensor alerts, sensor history and the standby screen.
- **Shelly meters and sensors**: Shelly EM, Pro 3EM, Pro EM and PM Mini (power without a relay), the Plus Add-on temperature/humidity probes, and Gen1 H&T, Door/Window and Flood (read when awake).
- **Share a rule**: in the rule editor, Share gives a text and a QR code; on another phone, Automations → Import rule. Devices are matched by name; the rule is added switched off. Only the rule and device names are inside — no keys or account data.
- **Write to device**: a simple timed rule that only switches eWeLink devices (e.g. "weekdays 07:00 on, 20 min later off") can be written to the device as timers, so it runs even with the phone off. The rule on the phone is then switched off.
- Settings → Help and about → **Website**.

**Improved**
- Device cards follow the standby dashboard: a device that is on keeps a calm card with its icon filled in its colour (lights amber, water blue, heating orange…) and a thin edge in the same colour.
- Rule editor reads in order: IF → ONLY WHEN → THEN; "Add action" sits right under the steps; loop guard and run mode have their own card.
- **Get help from AI** is a full page with large prompt cards that open in place (copy / share); the app description given to the AI now covers local brands, areas, the rule engine, home energy and sharing.
- Large tablets in landscape: Devices list on the left, the selected device on the right.
- Battery: power and signal readings are kept in memory and written to storage at most every 30 s (on/off and online changes are still saved at once).

## 2.55.0 — 2026-11-25
**New — rule engine (Home Assistant style)**
- Several triggers per rule: "when the door opens **or** motion is detected **or** it's 22:00". Each trigger keeps its own state; the run history shows which trigger started the rule, and a new condition "Started by trigger N" lets the steps behave differently per trigger.
- Steps with flow: **Wait** (seconds to hours), **Wait until** a condition holds (with an optional time limit and "stop the rule if time runs out"), **If / else**, **Repeat** (N times or while conditions hold), **Stop**, **Run another rule**. Blocks can be nested up to three levels; steps can be moved up and down.
- New steps: **Toggle** (also for groups and areas), **Set light** (brightness and colour for Hue, ESPHome, Home Assistant and Tapo lights added on the local network), **Send message** to ntfy, webhook or Telegram, and custom notification/alarm text with placeholders {rule}, {device}, {value}, {time}, {date}.
- Conditions: **reverse** any condition ("not"), put conditions into **groups** with their own all/any ("A and (B or C)"), and new kinds: on/off for at least N minutes, time range with days, dark/daylight outside, at home/away, started by trigger.
- **Helpers**: virtual switches (e.g. "Holiday mode"), counters and timers. Rules can switch, count and start them, and use them as triggers and conditions like a device. Helpers have their own strip on the Automations tab and switches/timers can be put on the standby (wall panel) screen.
- **Run mode** when a rule is triggered again while its steps are still running: start over (as before), ignore, queue, or run in parallel (with a limit).
- **Run now** button on every rule card and in the editor: runs the steps immediately, skipping the trigger and conditions.
- Running steps survive app and phone restarts and continue where they were; steps waiting from an older version are carried over.
- Compatibility: a rule that uses "not", condition groups, extra triggers, flow steps or a non-default run mode is saved so that older versions (phone 2.54 and earlier, Windows 0.18 and earlier) skip it instead of running it differently, e.g. with a "not" condition reversed. Update the Windows app before moving such rules to it.

**Fixed**
- Loop protection turned off the device that *triggered* the rule (e.g. a freezer whose "power dropped" started the rule) instead of the devices the rule itself switches. Now only the rule's own targets (devices, group/area members, scene devices, remembered device) are turned off; the triggering device is never touched, and critical devices or devices that ask before turning off are left as they are and named in the alarm. A rule that only sends alarms or notifications just pauses.
- Loop protection on a category rule (e.g. "any critical device") created a disabled copy instead of pausing the rule itself.

## 2.54.1 — 2026-11-25
**New**
- Loop protection for rules: if a rule would run more than the set number of times within an hour (2–10, default 3), it doesn't run again. Its pending steps are cancelled, the device is turned off and left off, an alarm rings and the rule is paused, so a connected appliance isn't damaged by constant on/off switching. Turn the rule back on after checking. On by default (3) in the "Pause, then put back" template; available as an option on every automation.

## 2.54.0 — 2026-11-25
**New**
- Run history for every rule ("why did it run / why didn't it?"): each trigger is logged with the time, the value at that moment, which condition held or failed, and the result of every action. A "Last: 14:02 · Ran" line sits under each rule card; the history button is in the rule editor. Repeated identical blocks collapse into one row.
- Remember / restore state: a rule can remember whether one device (or a scene's devices) is on or off, and a later step in the same rule puts it back. It never applies to the whole account, and only changed channels get a command.
- Ready-made rule templates when adding a rule: forgotten device, on too long, went offline, machine finished, freezer/pump stopped, high consumption, pause-and-restore, sunset on, night off, weekday morning on. Templates that need energy metering only appear if you have such a device.
- Notifications from rules get a "Turn off" button when the triggering device is on (not shown for devices that ask before turning off).
- Multi-relay devices: one tap opens a small panel with a big on/off button per relay; "Details" opens the full device page.
- Scene editor: "Fill from current state".
- Home Assistant: states arrive instantly over WebSocket; polling drops to once a minute while connected and falls back to every 5 s if the connection drops.

## 2.53.0 — 2026-11-25
**New**
- Area cards on the home screen are editable like device cards: long-press and drag to reorder; in edit mode each area gets a toolbar to move it, make it small or large, pick an icon, hide it from the home screen, rename or delete it (devices are kept).
- Area cards have an all on/off button (asks first if a critical device would turn off).
- A large area card lists its switches as chips that turn on/off with one tap, channel by channel.
- Devices can also be hidden from the home screen (eye button in edit mode). They stay monitored and show on their area page; a "Hidden · Show" line at the bottom opens edit mode to bring them back.

## 2.52.0 — 2026-11-25
**New**
- "Ask before turning off" in device details: critical devices (freezer, pump) ask before being switched off — on the home screen, in areas ("all off"), on the standby screen and in voice/Telegram commands. Turning on never asks; automations never ask.
- Tap the numbers on the guard card (on / offline / power) to show only those devices; tap again or the chip to clear.
- Multi-channel devices get channel buttons on small cards too, so each channel can be switched without opening the device.

**Improved**
- When the connection is lost, cloud device cards fade and say "last known"; local-network devices stay normal.
- Refresh, edit layout, new area and add Sonoff moved into the ⋮ menu; the add buttons stay on the page only until the first area exists.
- "Off · 0 W" is gone: power shows only when the device actually draws power.

**Fixed**
- Switching the same device twice within 15 seconds could briefly show the wrong state.

## 2.51.0 — 2026-11-25
**New**
- Standby screen: each device card can be set (⋮ menu → On tap) to turn on/off, ask first, or not control at all — so a freezer or pump on a wall panel can't be switched off by one stray tap.
- Standby screen dims after 10 minutes without a touch (Settings → Standby screen → Dim when untouched); the first touch only wakes it.

**Improved**
- Night dimming now lowers the actual screen brightness (also in the screen saver), not just the text. A touch at night brightens it for a while.
- When the connection is lost, a strip at the top shows it with the last update time and cloud device cards fade, so old states don't look current. Local-network devices stay normal.
- A tapped card shows "Sending…" until the device answers; a second tap meanwhile is ignored.
- The standby screen redraws once a minute instead of every second: less battery and heat on an always-on panel.

## 2.50.4 — 2026-11-25
**Improved**
- Standby screen uses Roboto (the Home Assistant font) on every phone, also where the system font is different.
- Layout editing works like Home Assistant: each card has a ⋮ button that opens a size grid (tap a cell to set width × height) and Remove. The card stays in place while it grows and the cards it covers move to free space. The × and corner handles are gone.
- List cards show one more row.

## 2.50.0 — 2026-11-25
**New**
- Standby screen now uses the Home Assistant card layout: 56 dp rows with 8 dp gaps, #1C1C1C cards with a thin divider border and 12 dp corners, tile cards for devices, sensors and status (36 dp round icon, name above state), an entities-style card with a large title for recent events, upcoming and rules, a centred clock card, a weather card with the temperature on the right and a gauge card for power. Your saved layout is converted to the new rows automatically.

## 2.49.2 — 2026-11-25
**New**
- Standby screen redesigned in a calm home-dashboard style: solid dark cards, device name first with its state underneath, the icon of a device that is on is coloured by type (lights and plugs yellow, water blue, cooling cyan, heating orange), live watts next to the state, no moving glow in the background.
- Tiles swap places like in the app: hold a tile and drop it on another one; the page scrolls by itself when you drag to the top or bottom edge.
- “Back to normal home screen”: when SwitchGuard is the home screen, a button in the Devices bar, the standby menu and Settings → Standby screen turns it off and opens your usual home screen.

## 2.48.1 — 2026-11-25
**Fixed**
- When SwitchGuard is the home screen, Back on the main screen no longer closes the app (it looked like the app exited and came straight back).

## 2.48.0 — 2026-11-25
**New**
- Wall panel mode (Settings → Standby screen): "Use as home screen (launcher)" makes the Home button open SwitchGuard; switch it off to return to your old home screen. "Standby screen at startup" opens the standby screen by itself after the device restarts (as home screen, or with the "Display over other apps" permission).

## 2.47.1 — 2026-11-24
**Fixed**
- Home Assistant addresses like homeassistant.local:8123 were opened over HTTPS instead of HTTP.
- Add list: no repeated brand name in titles; Home Assistant rows show the entity ID instead of the server address.

## 2.47.0 — 2026-11-24
**New**
- Home Assistant connection: Add device (LAN) → Home Assistant. Enter the home address, an optional outside address (Home Assistant Cloud, Tailscale, Cloudflare Tunnel or your own HTTPS address) and a long-lived access token; "Test connection" checks both. Switches, lights, fans and helpers can then be added and work with alarms and automations. On your Wi-Fi the home address is used, elsewhere the outside one. The token is stored encrypted on this phone only.
- The add list has a search box when many devices are found.

## 2.46.0 — 2026-11-24
**New**
- TP-Link Kasa and Tapo over the local network: Add device (LAN) → TP-Link Kasa or TP-Link Tapo. Kasa plugs, power strips and bulbs are found automatically and need no account. Tapo devices are found with "Scan network" and unlock with your TP-Link account email and password, entered once for all devices; control stays on your network. Power readings on P110/P115 and Kasa energy-monitoring plugs.

## 2.45.0 — 2026-11-24
**New**
- Philips Hue without the Hue cloud: Add device (LAN) → Philips Hue. The Hue Bridge is found automatically; press its button and tap Pair, then add the lights and plugs you want. On/off, alarms and automations work; a light whose power is cut shows as offline.

## 2.44.0 — 2026-11-24
**New**
- Tasmota and ESPHome devices on the local network, without any cloud: Add device (LAN) → Tasmota or ESPHome. ESPHome devices (with web_server) are found automatically; Tasmota devices are found with "Scan network" or by IP address. On/off, alarms, automations and power readings work; a web password is asked for when the device has one.

## 2.43.0 — 2026-11-24
**New**
- Connect a new or reset Shelly to Wi-Fi from the app: Add device (LAN) → Shelly → "New or reset Shelly?". Enter your Wi-Fi; the phone briefly joins the Shelly's own network, sends the details and the Shelly appears in the list. On Plus, Pro and newer models the app then turns off the Shelly's own open Wi-Fi over your home network (or tells you how to if it cannot). Android 10 or newer.

## 2.42.0 — 2026-11-23
**New**
- Password-protected Shelly devices can be added: tap Add and enter the device's login password (Gen1 also asks for the user name). The password is checked on the device, kept encrypted on this phone only and is not included in backups or transfers.

## 2.41.0 — 2026-11-23
**New**
- Shelly support without any account or cloud: Devices → Add device (LAN) → Shelly. Gen1, Plus, Pro, Gen3 and Gen4 relays and plugs on the same Wi-Fi are found automatically, or added by IP address. On/off, alarms, automations and power readings (PM models) work over the local network.
- Guided adding: pick the brand, follow the numbered steps, and open "Can't find it?" for help with guest networks, extenders, finding the IP in the router and fixed IPs.

## 2.38.2 — 2026-11-23
**Fixed**
- Local network control writes short diagnostic lines (device found, command result and time) for troubleshooting.

## 2.38.0 — 2026-11-23
**New**
- Local network control (Settings → Monitoring, on by default): eWeLink devices on the same Wi-Fi are found automatically and switched directly over the network first, which is faster and works without internet. If a device does not answer, the command goes through the cloud as before. When the internet or the eWeLink server is down, on/off changes are still picked up from the local network, so alarms and automations keep working. Devices need LAN mode (most SONOFF models have it). The device keys this needs come from your eWeLink device list and are stored encrypted on this phone only.

## 2.37.0 — 2026-11-21
**New**
- Heartbeat URL (Settings → Monitoring): while monitoring is healthy the device calls your healthchecks.io or Uptime Kuma address every few minutes (default 5). If the phone goes off or monitoring stops, that service tells you. Use a separate address per device; this setting is not backed up.
- ntfy and webhook (Alerts → ntfy and webhook): a second way to be told besides Telegram. A real alarm is sent at once to your ntfy topic and/or webhook, and a short message follows when it is dismissed. Use "Try" to test; http:// addresses on your home network work too.

## 2.36.0 — 2026-11-21
**New**
- Tuya / Smart Life sensors: temperature-humidity, door, water leak and motion sensors and battery level that use Tuya's standard codes are now read; they show on device tiles, in rules, sensor history, sensor alerts and on the standby screen.

## 2.35.0 — 2026-11-21
**New**
- Clock trigger in rules: at a set time on chosen days (e.g. 07:00 on weekdays). A time missed by more than 2 hours while the phone was off is skipped; a new rule does not run for a time already past that day.
- Several actions per automation: "Add action" adds device on/off, scene or cycle actions in a row, each with an optional wait after the previous one. Waiting steps survive a phone restart.

## 2.34.0 — 2026-11-21
**New look**
- Welcome screen with three buttons: sign in with eWeLink, sign in with Tuya, try the demo.
- The full-screen alarm is bright red and dismissed by swiping (TV keeps the button).
- Alert choices are colour-coded (Alarm red, Notify teal); offline devices stand out with a red card. The Alerts tab has a quiet-hours switch and the "ignore short disconnects" setting.
- The device page shows a big live-power card, voltage/current/today/month tiles and a channel list you can tap to switch.
- The rule editor has IF / THEN blocks, bottom sheets for triggers and actions, and a condition list. Cycles have a duration slider and round day chips.
- History has Alarm / Offline / Automation filters; the exported CSV can now be shared.
- The location page shows a map, the sun's path and the outdoor temperature.

**Security**
- Other apps can no longer switch your devices through the widgets.
- The Wi-Fi transfer code is now 12 characters and the receiver stops after the first successful transfer. Both devices need this version.
- Switching devices from Telegram groups is off by default; when on, only the people you choose can do it. State-changing commands older than 2 minutes are ignored.

**Reliability**
- Monitoring no longer slows down over time on always-on devices (TV box, wall tablet).
- A slow or broken internet connection no longer delays alarm handling.
- Piled-up notifications no longer stop a new alarm from showing; repeated events of the same device update one notification.
- When the same Tuya keys are on two devices, the one that receives no live messages no longer shows "Live" and checks every 5 minutes. Choose which device gets live updates in Settings → Monitoring → Tuya live updates on this device.
- Tuya connects on devices with a wrong clock (e.g. TV boxes).
- The backup file now also includes chat templates, voice replies and the standby layout; restoring an older backup does not delete them.
## 2.33.1 — 2026-11-18
**Changes**
- The Wear OS watch app has been discontinued and removed. The phone no longer sends anything to a watch, and the app no longer includes the Wear OS connection library.
## 2.33.0 — 2026-11-18
**New**
- If the app closed unexpectedly, it asks once on the next start whether to send a problem report. Nothing is shared unless you send it.
## 2.32.1 — 2026-11-15
**Changes**
- Get help from AI: prompts are now the same for everyone and contain only the app description; your device names are no longer added. The AI asks for device names when it needs them.
## 2.32.0 — 2026-11-14
**New**
- Settings → Help & about → **Get help from AI**: five ready prompts (Where is a setting?, Set it up for me, Write Chat commands, Ideas for my home, Fix a problem) for ChatGPT, Gemini, Claude or any AI chat. Each prompt contains a description of the app's menus and features, so the AI explains settings correctly and can write commands you paste into Chat to get things done. Copy or share in one tap. Not on TV.
## 2.31.4 — 2026-11-14
**Changes**
- Standby widgets stay exactly where you put them: moving, resizing or removing one no longer shifts the others to fill gaps. While dragging, the drop spot is outlined (green = free, red = taken); dropping on a taken spot puts the widget back. Resizing only grows into free space. New devices go to the first free spot.
## 2.31.3 — 2026-11-14
**New (phone and tablet)**
- **Standby screen as a widget grid**, like a phone home screen: clock, weather, status, power, recent events, coming up, rules — and every device (each channel) and every sensor as its own widget.
- **Arrange it your way**: hold a widget to start editing and drag it to a new place; drag the corner handle to resize it (small = icon and name, wide = icon with state, large = TV-style card); × removes a widget, “Add” brings it back, “Reset” restores the default. Newly added devices appear at the end automatically.
- A fine grid (about 40 dp cells: 8 columns on a portrait phone, more on landscape phones and tablets).
- **New look** shared with the TV: a slow, soft light in the background shows the status (teal all good, amber attention, red alarm/problem, grey monitoring off), glass cards and a thin large clock.
## 2.31.1 — 2026-11-14
**Fixes**
- TV home screen: the clock and date now follow a language change right away (no app restart needed).
## 2.31.0 — 2026-11-14
**New (Android TV)**
- **New TV home screen**: a calm, read-from-the-sofa dashboard — large clock and date, today's weather (Settings › Location), live status, devices as glass cards you browse with the remote, the last event, and an icon-only bar whose items show their name when focused. A slow, soft light in the background shows the status (teal all good, amber attention, red alarm/problem, grey monitoring off).
- **OK asks first**: pressing OK on a device asks “Turn off?” / “Turn on?”; focus starts on Cancel, so a stray double press never switches a freezer or pump. Hold OK for device details.
- **Standby screen and screensaver on TV** use the same dashboard (without the bar): devices can be switched with OK + confirm; Back closes it and the TV returns to whatever it was showing. Choose SwitchGuard under TV Settings › Screensaver.
- The old devices grid is no longer shown on TV (arranging and groups stay on the phone).
- Settings pages on TV scroll back to the top when you move up to the back arrow, so info cards at the top are readable.
- The phone layout is unchanged.
## 2.30.6 — 2026-11-13
**New**
- **Sensor history**: temperature, humidity, light and battery values are saved like power readings (while monitoring is on; on change or at least every 10 minutes, kept for 400 days). The device page shows a 24 hours / 7 days / 30 days chart with lowest, highest and average; tap the chart to see that moment's value.
## 2.30.5 — 2026-11-13
**New**
- **Sensor, power and outdoor conditions**: “And only if…” now also offers sensor value above/below (room temperature, humidity, light, battery), sensor active/clear (door open, motion, water leak), device power above/below and outdoor temperature above/below.
- **Multiple conditions**: add as many conditions as you like to a rule and choose “All conditions” (and) or “Any one is enough” (or). E.g. “At sunset, if the living room is below 20 °C and it is below 5 °C outside, turn the boiler on”.
- An offline device's last sensor/power value never satisfies a condition; existing single-condition rules keep working.
## 2.30.4 — 2026-11-13
**New**
- **eWeLink sensors**: temperature/humidity (TH16, THR316/320, SNZB-02 family), door (DW2, SNZB-04), motion/presence (SNZB-03, SNZB-06P), water leak (SNZB-05) and battery are read and shown on the device card (“23.5 °C · 55 %”, “Door open”). Model table from AlexxIT/SonoffLAN (MIT).
- **Sensor automations**: new events “Sensor above / below” (e.g. turn the AC on when the room passes 26 °C; with hysteresis, fires once) and “Sensor detects / clears” (alarm when the door opens, light on when there is motion).
- The Wi-Fi door sensor (DW2) no longer shows up as a switchable relay.
- **Sensor alerts** (Alerts › device): one-tap Alarm/Notify/Off for door opened, motion, water leak and low battery; min/max limits for temperature and humidity. They also show under Conditional alerts. Sensor-only devices hide the turned on/off rules.
- **Standby screen**: new “Sensors” block (large temperature/humidity, door open/water leak in red, low battery hint) and a list of active rules (name + If → Then). Sensors no longer appear as on/off tiles.
- Chat “temperature” now includes room sensors. Sensor devices get a thermometer/door icon. The threshold field is prefilled with the sensor's current value.
- Demo: added a temperature/humidity sensor and a door sensor (values change); turning demo off also removes rules tied to demo devices; tapping the whole Demo row toggles it; “Demo & Pro” is now “Demo”.

## 2.29.1 — 2026-11-10
**Changes**
- **Location consent**: before any location permission is requested (zones, “Use this device's location”, “My current location” on the map) a separate window explains what the location is used for; the system prompt opens only after you tap “Agree”. “No thanks” asks for nothing.

## 2.29.0 — 2026-11-10
**Changes**
- **Full version for everyone**: Pro and in-app purchases are removed; every device is monitored.

## 2.28.1 — 2026-11-10
**New**
- **Voice commands**: the microphone in the Devices top bar opens the chat; tap the microphone and say it, or type it, and the reply is read aloud. Natural sentences are understood: “Turn off the kitchen light”, “Turn the kitchen light off”, “Start / stop the pump”, “Turn on pump second channel”, “Turn on pump two”.
- On and off in one sentence: “Turn on the garden and turn off the garage” (works in Telegram too).
- **Timed commands**: “Turn off the kitchen in 10 minutes”, “Turn off the heater in half an hour”, “Turn on the pump for 20 minutes”. The countdown shows up as a cycle in the Automation tab, can be stopped there, and removes itself when done.
- **Everything off / on**: one command for every device; to avoid accidents it first says how many switches are affected and waits for “Yes”.
- **Cycles by voice**: “Start the garden cycle”, “Stop the garden cycle”.
- When the app asks something the microphone reopens by itself: “Which channel?” → “two”; when several devices match, just say the name.
- New questions: “What is on?”, “Briefing” (weather, what is on, what is offline, current power, what is coming up), “Daily summary”.
- **All devices on the standby screen**: every device (each channel of multi-channel ones, groups included) is a tile; tap to switch it. If the phone is locked it asks you to unlock first.
- **Three buttons on the standby screen**: microphone (voice command), **read out the status** (weather, which devices are on, which are offline, power draw, what is coming up) and **today's summary**. The text is shown too; tap it to close and stop the reading.
- **More detailed daily summary**: alarms and drops, total energy and estimated cost, yesterday's energy by the same time, per device how often it turned on / how long it stayed on / what it used, the longest-running one and what is on right now. The daily summary notification carries the same detail; in the chat and on the standby screen it is read aloud.
- **More ready-made templates**: Briefing, What's on, Lights off, Lights on, All off, Today's summary. The template you use most moves to the front.
- A device is found even when its name has no “light/lamp” in it: “Turn on the bedroom light” → “Bedroom”.
- When the app runs in a language other than English or Turkish, the microphone listens in English (commands are understood in these two languages only).

**Fixes**
- Names that merely start alike no longer get mixed up (Turkish “ısıtıcı” no longer matched a device named “Işık”).
- Russian: the battery-restriction warning on phones said "Select to fix" (TV wording); it now says "Tap to fix".

## 2.26.1 — 2026-11-07
**Fixes**
- Bottom bar labels no longer wrap onto two lines in long languages (German, French, Ukrainian…); the text shrinks to fit one line.
- Translation fixes: Thai "alarm" meant an alarm clock; Chinese chat command examples had been translated (commands are English/Turkish only); Russian/Ukrainian comparison sentences, Polish/French grammar and more natural terms in several languages.

## 2.26.0 — 2026-11-07
**New**
- **20 languages**: the app now speaks English, Turkish, German, Spanish, Portuguese (Brazil), French, Italian, Dutch, Polish, Russian, Ukrainian, Arabic, Hindi, Indonesian, Vietnamese, Thai, Chinese (Simplified and Traditional), Japanese and Korean. Pick one in Settings → Language; Arabic uses a right-to-left layout. Chat and Telegram commands are still understood in English or Turkish.

**Fixes**
- Long choice lists (like the language list) now scroll instead of running off the screen.
- All languages ship in every install, so switching language in the app works even when installed from Google Play.

## 2.25.0 — 2026-11-06
**New**
- **Standby screen**: a full-screen board for a phone or tablet on charge — big clock and date, today's weather (low/high, chance of rain), critical status (alarm, connection, offline devices, home/away), live total power on a half-circle gauge with the last 6 hours and today's kWh, recent activity and what runs in the next 24 hours (sunrise/sunset automations, cycles, timed templates). It also shows over the lock screen, shifts slightly every minute to avoid burn-in and dims at night. Open it from the Devices top bar or Settings → Standby screen.
- The standby screen can also be picked as the Android **screen saver**, so it replaces the lock screen while charging.

## 2.24.1 — 2026-11-06
**New**
- Cycles in automations: under “Then” **Start cycle / Stop cycle** (e.g. start the “Garden lights” cycle at sunset, stop watering on arriving home); under “If” **Cycle starts / Cycle ends** (e.g. notify when watering ends or start the next cycle). Alerts can also ring/notify when a cycle ends.

## 2.24.0 — 2026-11-06
**New**
- Cycles & timers (Automations tab), built from presets: **Countdown** (“turn off / on in 30 min”), **On, then off** (turn on, stay on for a duration, turn off), **On/off cycle** (e.g. 15 min on, 45 min off), **One by one** (valves in turn) or **Custom steps** choosing on/off/leave per device in each step. Durations in seconds, minutes or hours; a number of rounds or until stopped.
- Start: with a button, at a set time on chosen days (e.g. every day at 07:00 turn on, off after 20 min) or during hours (stops when the window ends, may cross midnight). When done: turn all off, on, leave as is or restore the previous state.
- Advanced: random variation of durations (lived-in look while away), automatic start only when home/away, stop when changed by hand. Cards show a live countdown, step and round; History records start/finish. Works with groups, eWeLink and Tuya devices; failed commands are retried.
- The automation editor's “If” events and conditions are compact tiles that take less space.

## 2.23.2 — 2026-11-06
**Fixes**
- When an automation can't switch a device (e.g. eWeLink 4002 because the device briefly dropped off the cloud), the command is retried after 30 s, 1, 2 and 3 min, and right away when the device reconnects. If every try fails you get a “did NOT turn on / off” notification.
- In group automations the failing device is logged under its own name in History, not the group's.

## 2.23.1 — 2026-11-06
**New**
- Chat by voice: tap the microphone in Chat and say the command — “Turn off kitchen”, “Is the garden on?”, “How many watts?”. It runs like a typed message and the reply is read aloud (speaker button in the top bar turns spoken replies off). Uses Android's speech recognition; the app asks for no microphone permission.
- Voice command widget: a single tile on the home screen — tap it, say the command, it runs; widen it to see the last command and reply.
- Group widget (large): pick a group and every device in it gets its own tile to switch on or off, plus an All on / All off button.
- Widgets show the live watts of power-metering devices (“On · 125 W”); the group widget also shows the group total.

**Fixes**
- Zones: if location or Google Location Accuracy is off, Android can't watch zones and arrivals went unnoticed. Settings → Location and zones (and the zone automation editor) now say so, with a Turn on button that switches it on in one tap.

## 2.21.1 — 2026-10-30
**New**
- Zones: draw an area on the map (your home, the workshop) and let automations run when you arrive or leave — turn on the water heater on the way home, switch everything off when you leave. Uses Android geofencing; your location stays on the phone. Set up under Settings → Location and zones (location was hidden under Smart alerts before).
- Call on critical alarm (Settings): when a Critical device sounds the alarm, chosen people are also phoned from this phone's line, every 2 minutes up to 3 times, until the alarm is dismissed or someone taps “Got it” in Telegram. The call is a wake-up; what happened is in the Telegram message sent at the same time.
- Staged alerts can tell a person “Now”, as soon as the alarm sounds.
- Chat: messages show who sent them and when, a typing indicator, the live outdoor temperature and a Set location button when none is set.

**Fixes**
- An offline device no longer shows its last power reading as if it were current (chat, device energy card, watch).

## 2.18.0 — 2026-10-29
**New**
- Chat commands: write to your devices in plain words, in Telegram or in the new in-app chat (Devices → chat icon). “turn off living room and kitchen”, “turn off all lights”, “is the pump on”, “heater watts” (power now, today and the usual draw learned from the last 7 days), “temperature”, “evening scene”, “home” / “away”. Telegram also gets /watt and /temp, and /on and /off accept several devices separated by commas.
- Chat templates: ready-made messages under the chat box, sent with one tap. Add your own and edit or delete them by holding a template. A template can also run by itself every day at a set time (on chosen days) or when something happens: a device turns on/off or goes offline, power goes above/below a value, outdoor temperature, sunrise or sunset.

## 2.17.0 — 2026-10-27
**New**
- Alert categories: every device is Critical, Important or Normal. Pick one on the device page or leave it on Auto — a device with any event set to Alarm becomes Critical, one that only sends notifications Important. The Alerts tab filters devices by category and shows a badge; Alerts → Alert settings → Alert categories chooses per category whether alarms still ring during quiet hours (devices marked critical before keep ringing).
- Automations and conditional alerts can trigger on a category: "when any critical device goes offline, ring the alarm".
- Groups: one button switches several devices or channels on or off. Groups appear among the devices, can be used in automations and work on the widget, the watch and Telegram (/on, /off, /status).
- Reorder device cards by touching and holding a card and dragging it; on TV, hold OK and move it with the arrow keys.
- Copies installed from GitHub tell you when a newer version is out; Google Play copies use Play's in-app update.

**Fixes**
- SONOFF POWR316 (and devices like it) can be switched on and off again.

## 2.16.0 — 2026-10-23
**New**
- App shortcuts: touch and hold the SwitchGuard icon to switch At home / Away or run one of your first three scenes without opening the app. The result shows as a short message and is recorded in the history as "App shortcut".
- After a week of use SwitchGuard may ask once for a Google Play rating (only when monitoring is on and no alarm is ringing; never on TV or on copies installed from GitHub).

**Fixes**
- Tapping At home / Away in the Alerts tab saved the choice but the buttons did not change on screen.

## 2.15.2 — 2026-10-23
**Fixes**
- Single-relay devices such as the SONOFF MINIR3 (and some Micro, M5 and T5 models) no longer appear with four channels: the cloud reports four entries for them, only the real channels are shown now. Switching them on and off works as before.

## 2.15.1 — 2026-10-22
**Fixes**
- Devices without location hardware (some Android TVs and tablets) can install SwitchGuard again. Location is only used, optionally, for sunrise/sunset and temperature rules.

## 2.15.0 — 2026-10-22
**Smart alerts** (Alerts → Alert settings → Smart alerts)
- Power outage: if all monitored devices go offline together you get one "power outage" alert instead of one per device, and a message with the duration when power returns. A phone or tablet left plugged in at the site can also act as a power sensor: unplugged for a minute counts as an outage, even without internet (sent by Telegram over mobile data).
- At home / Away and vacation mode: at home, alarms of non-critical devices become notifications; rules can run only when away; on vacation every alarm rings and a report is sent each morning. Switch from the Alerts tab, the widget, the watch or Telegram.
- Unusual consumption: each morning yesterday is compared with the previous two weeks; much higher (a fault) or much lower (a freezer that barely ran) use is reported. Optional monthly budget.
- Weekly report every Monday at 09:00: outages, alarms and response time, disconnections and consumption, compared with the week before.

**Telegram**
- Commands: /status, /ack, /on name, /off name, /scene name, /home, /away. An alarm message has an "I've seen it" button that takes over the alarm.
- Staged notification: tell one person after N minutes, another after M minutes if still nobody responded.
- Watchdog: a pinned message shows that SwitchGuard is alive, so the other person knows when the phone stopped working.

**Automations**
- New triggers: sunrise and sunset (with an offset), warmer than / colder than (outside temperature from Open-Meteo), and power above/below for at least N minutes.
- Limits: only during certain hours and days, only when at home or away, and "and only if another device is on/off".
- Scenes: switch several devices with one tap (also from the widget, the watch and Telegram).

**Energy**
- Price per kWh per device, and single-rate or three-rate (day / peak / night) tariffs.
- Standby consumption: the power a device never goes below, and what it costs per month.
- Reports redesigned: daily summary, weekly report and energy report share one layout in the app, in PDF and in Telegram — summary cards, a chart, highlights in plain words, "what to do", details and terms used.
- Wi-Fi signal of each device and why it disconnected, in the weekly report.

**New**
- Device widget: turns one device or channel on and off with a tap.
- Wear OS watch app: alarms on the wrist, dismiss, switch devices and run scenes.

## 2.14.0 — 2026-10-21
**Energy history and reports**
- On the page of a device that measures energy, pick Day · Month · Year to see past consumption and use the arrows to go back through days, months and years. The chart shows hours, days or months; tap a bar for that slice's consumption, peak power and cost.
- Each period shows the total, average power, peak power (with time), daily/monthly average and the busiest hour/day/month.
- Enter a price per kWh to see the estimated cost.
- Get report: saves the selected period as a PDF (to print or share) or CSV (Excel). The report has a summary, a chart, consumption, share, average and peak power, peak time, measured time and cost for every hour/day/month, and how often the switch was turned on and how long it stayed on.

**Security**
- The eWeLink region can only be one of the known servers (eu, us, as, cn), so sign-in details cannot be sent to another server.
- Wi-Fi transfer to another device limits how much data it reads, so a broken or malicious sender cannot fill the app's memory.

**Under the hood**
- Targets Android 17 (API 37); build tools and libraries updated (AGP 9.4, Kotlin 2.4, Compose 2026.09).

## 2.13.0 — 2026-10-17
**Alerts get their own tab**
- The menu is now Devices · Alerts · Automation · History · Settings. Alerts are what SwitchGuard is for, so everything about them is in one place:
  - a status card: "Alarm is ready", monitoring off, or settings that may stop the alarm, with a Test alarm button;
  - device alerts: what each device rings or notifies for (critical devices are marked); tap one to change its alert rules;
  - conditional alerts: ring when a device stays on or off for a while, or its power changes;
  - alert settings: Alarm, Quiet hours and Tell someone else, moved here from Settings.
- Automation now shows only rules that switch devices on or off. A new conditional alert rings by default.

**Monitoring**
- One failed cloud check (for example a single timeout on a network change) no longer shows "no internet" while the live connection still works; the check is retried after 15 s, 30 s, 1 min and 2 min. Before, the status card showed a problem for up to 5 minutes although alarms kept coming.
- Accounts that only have devices shared with them (for example the account used on a second device) now get a live connection instead of checking every 30 seconds.

## 2.12.3 — 2026-10-17
**Fixes**
- Daily summary: a device switched from the app while monitoring was off (or a demo device after turning demo mode off and on) could be counted as on for the whole day. These changes are now recorded too.

## 2.12.2 — 2026-10-17
**Fixes**
- Settings → Daily summary → "Show today's summary now" opens the summary in a small window. It used to send a notification, which showed only an icon in the status bar on a phone and nothing at all on a TV.
- Automations: when you opened a "power drops while on" automation whose "wait after turning on" was 0 minutes, the editor showed 2 minutes and saved 2 if you pressed Save. A saved 0 is now kept.

## 2.12.1 — 2026-10-16
**Fixes**
- TV: choosing a time (quiet hours start and end, daily summary time, device timers) now works with the remote. The system's clock face couldn't be used with the remote; on a TV the app now shows its own time picker: up and down change the hour or minutes, OK on the hour moves to minutes, OK on the minutes saves, Back cancels. Phones and tablets keep the usual clock.
- TV: the steps for receiving from a phone now point to Settings → Backup & transfer → Send to another device.

## 2.12.0 — 2026-10-15
**New look**
- The Devices screen now looks like a smart-home app: devices are tiles in a grid (two per row on a phone). Each tile has an icon that matches what the device controls (light, water or pump, fridge, heating, fan, door, plug — guessed from its name), its state and power, and a round power button. A device that's on lights up in SwitchGuard green; an offline one is greyed out with a red dot.
- Multi-channel devices (4CH, SPM, DualR3) get a wide tile with one button per channel, so you can switch any channel without opening the device. Channels that measure power show their watts.
- At the top, a protection card shows whether monitoring is live, how many devices are on or offline, and the total power.
- Device page: a large power button in the middle (large channel buttons on multi-channel devices), with connection, monitoring and power above it.
- Automations read as "If … / Then …", with a coloured icon for the action.
- The automation editor uses device cards, tiles for events and actions, numbered channel buttons and − / + for minutes instead of drop-down lists, with an "If / Then" summary above Save.
- History shows each event's icon on a coloured circle: red for alarms, teal for notifications.
- The full-screen alarm now has rings spreading out from the bell.
- The app always uses SwitchGuard's own colours (in light and dark) instead of taking them from the wallpaper, so it looks the same on every phone.

**Simpler settings**
- Settings is now a short list of categories: Accounts, Alarm, Quiet hours, Tell someone else, Daily summary, Monitoring, Permissions, Backup & transfer, Language, Help & about. Tap one to open its page. Each row shows a one-line summary, e.g. "2 permissions missing" in orange.
- Tapping the Settings tab again takes you back to the list. On a TV, the remote returns to the row you opened.

**Arrange devices**
- Card size is now "Small card" (half a row) or "Large card" (full row). Multi-channel devices start large, the others small.

## 2.11.0 — 2026-10-14
**Tell someone else (Telegram)**
- If an alarm isn't dismissed within the time you choose (2, 5, 10, 15 or 30 minutes), the people or family group you picked get a Telegram message, and another one once it's dismissed. Even if your phone is in another room at night, someone at home or a neighbour finds out (Settings → Alarm → Tell someone else).
- The messages are sent by a Telegram bot you create: free, and no other server is involved. The setup window walks you through it: create a bot with BotFather, check the token, have people tap Start in the bot, "Find people", send a test message.
- Test alarms never message anyone. Without internet it retries every minute; every attempt and error shows up in History.

**TV: enter keys from your phone**
- On a TV, the App ID/Secret, Tuya Access ID/Secret and Telegram bot token fields have an "Enter from phone" button. The TV shows a QR code; scan it with your phone's camera and paste the keys into the page that opens — no more typing long keys with the remote. SwitchGuard doesn't need to be installed on the phone.
- What you type is encrypted in the phone's browser with a one-time key from the QR code and goes straight to the TV; it never leaves your home network.

## 2.10.2 — 2026-10-14
**Dual apps warning**
- A second copy of SwitchGuard made with the phone's Dual apps (app clone) feature is now detected. Two copies running side by side ring every alarm twice and sign each other out when they use the same eWeLink account; on Xiaomi phones permissions also appear switched off. The clone shows "This is a second copy of SwitchGuard", the main copy shows "There's a second SwitchGuard on this phone", and both explain how to remove it. If you use both copies on purpose, you can turn the warning off.
- Detected: dual apps on Xiaomi, OPPO, realme, OnePlus, Samsung and vivo, plus the Android 14+ clone profile and private space.

**Test alarm**
- The test alarm can now ring with sound or silently (screen only). The silent test has no sound or vibration, so you can check the alarm screen and notification at night without waking anyone.
- "Ring in 10 seconds": lock the phone meanwhile to see the alarm screen open on the lock screen. On a TV, switch to another app to see the alarm come up over it.
- If a real alarm arrives during a silent test, it still rings.

## 2.10.1 — 2026-10-13
**Xiaomi phones**
- Xiaomi (MIUI / HyperOS) keeps the alarm screen off the lock screen while "Show on Lock screen" and "Open new windows while running in the background" are off, even when full-screen alarms are allowed. The app now reads both and shows them on the "Alarm may not reach you" card, in Settings and during setup; "Fix" opens Xiaomi's "Other permissions" page directly.
- Autostart is now detected on Xiaomi; you no longer confirm it with "I did it".

**Alarm volume**
- While an alarm rings, the phone's volume keys now adjust the alarm (while a SwitchGuard screen is open); before, they changed the media volume.
- With "Ring at full volume" on, if you turn the volume down while an alarm rings, the alarm volume returns to its previous level when you dismiss it. Before, it stayed low if it had already been at maximum, so the phone's clock alarm rang quietly too.

**TV**
- On the home screen the remote now reaches the on/off switch and the "4 channels" row inside a card; before, focus skipped them and OK always opened the device. The device page now opens from the card's title.
- Focus stays on a switch after you press it (it used to jump to the side menu).
- Coming back from a device page returns focus to the same card.

**Phones and tablets**
- Coming back from a device page no longer jumps to the top of the list; the scroll position and open channel groups are kept.

## 2.10.0 — 2026-10-12
**Alarms that follow up**
- Ring again if not resolved: after you dismiss an alarm, it rings again every 10, 30 or 60 minutes while the device stays in the state that caused it — still off, still on or offline (Settings → Alarm). Reminders stop by themselves when the device is back to normal, is no longer monitored or that event no longer alarms.

**Backup and history**
- Encrypted backup: save rules, automations, settings and your Tuya and eWeLink keys to a password-protected file, and restore it on a new phone (Settings → Backup). Sign-in sessions are never stored in the file. Before restoring you see a summary of what is inside.
- Export history as a CSV file that opens directly in Excel or Google Sheets — last 24 hours, 7 days, 30 days or everything, for all devices or the selected one (History → Export).

**At a glance**
- Home-screen widget: shows whether monitoring is running; turns red while an alarm rings and amber when there is a problem.
- Quick Settings tile: turn monitoring on or off from the notification shade (on a locked phone it asks to unlock first).

**Quality and privacy**
- App secrets and sign-in tokens are now encrypted with a key kept in the phone's secure hardware (Android Keystore). Existing values are encrypted automatically.
- If the app ever crashes, the details are saved on the phone. "Send a problem report" (Settings → About) prepares an email with them and with diagnostic details; nothing is shared unless you send it.
- English texts use proper singular and plural forms ("1 device", "2 devices").
- Faster with many devices: settings are no longer re-read on every live update.
- Automated checks (unit tests, lint and build) and on-device tests for encryption, the alarm notification and the volume boost.

## 2.9.0 — 2026-10-11
**Alarms that never fail silently**
- Critical devices: a new switch on the device page makes its alarms ring even during quiet hours (for example a flood sensor at night).
- If monitoring was interrupted (the phone stopped SwitchGuard, or the phone was off), the gap is recorded in History and you get a notification, because changes during that time may have been missed. A watchdog now restarts monitoring when the phone kills it.
- If SwitchGuard can't see your devices for too long (no internet, cloud errors, signed out), you get a warning after 10 minutes — adjustable in Settings → Monitoring — and a note when monitoring works again.
- Pending "went offline" alarms and automation timers (stayed on for N minutes, delayed actions) now survive a restart of the monitor or an app update instead of being lost.
- Fixed a rare sign-out from eWeLink with a misleading "signed in on another device" message: the app and the monitor no longer refresh the session at the same time, and temporary eWeLink server errors no longer sign you out.

**A real alarm screen**
- With the phone locked or the screen off, an alarm now opens a full-screen alarm page with a large Dismiss button (Android 14 and later ask for permission once).
- The alarm rings at full volume and pauses music and videos; your alarm volume goes back to what it was when you dismiss it (Settings → Alarm → Ring at full volume).
- History shows when an alarm was dismissed and how long it took (response time).
- A new card on the home screen warns about phone settings that can stop alarms from reaching you — notifications off, alarm notifications turned down, Do Not Disturb set to total silence, alarm volume at zero, battery restrictions, missing full-screen or autostart permission — each with a one-tap fix. It only appears when something is wrong.

**Tablets and Android TV**
- Tablets and Chromebooks: side navigation rail, devices in a grid and a comfortable reading width.
- Android TV: SwitchGuard appears in the TV launcher, works with the remote everywhere and uses a dark theme. An alarm appears on top of whatever is playing and keeps coming back until it is dismissed.
- Move your setup from your phone to a TV or tablet over Wi-Fi with a 6-digit code (Settings → Send to another device). eWeLink sign-ins aren't copied: each device needs its own eWeLink account.
- eWeLink sign-in works with the TV remote.

**License**
- The source code license changes from GPL-3.0 to PolyForm Noncommercial 1.0.0: personal and noncommercial use stays free, selling the code or using it commercially is not permitted. Versions up to and including 2.8.3 remain under GPL-3.0. Official builds may still be used by anyone, including businesses.

## 2.8.3 — 2026-10-04
**Maintenance**
- Updated an outdated internal library (androidx.fragment 1.1.0 → 1.9.1, pulled in by Google Play services) that Google Play flagged. No visible changes.

## 2.8.2 — 2026-10-03
**Background start help for more phone brands**
- Besides Xiaomi, phones from Samsung, Huawei/Honor, Oppo/Realme/OnePlus, Vivo/iQOO, Tecno/Infinix and Asus now get a "Background start" row in Settings → Permissions, with brand-specific instructions and a shortcut to the right settings screen.
- The same card now appears in the setup wizard's permissions step, so monitoring keeps running after reboots and isn't put to sleep by the phone.
- If a brand's settings screen can't be opened, the app info page opens instead.

## 2.8.1 — 2026-10-03
**Hint for shared Tuya devices**
- The Tuya connect dialog now explains that devices only shared with you may not appear; the owner must add you as a home member in Smart Life (Me → Home Management → Add Member).
- If Tuya connects but finds no devices, the dialog stays open and shows the likely causes and the home-member hint.
- When the device list is empty and Tuya is connected, the same hint appears in the list.

## 2.8.0 — 2026-10-01
**Try it without an account (demo)**
- New **"Try without an account (demo)"** option in setup, and a **Demo devices** switch in Settings → Account.
- Three virtual devices with every feature: a power-metering freezer plug, a 4-channel pump panel with per-channel power, and a garden light.
- **Simulate events** on a demo device's page: switch it from outside, lose/restore the connection, drop a channel's power. Rules, alarm, automations, history and energy all work as with real devices.
- Two sample automations: "Pump stalled" (alarm) and "Garden light left on" (notification).
- Demo devices don't count toward the free version's one-device limit.
- **"Skip for now"** in setup lets you look around without connecting an account.
- **Test alarm** now works even when monitoring is off.

## 2.7.0 — 2026-10-01
**Arrange your devices**
- **Arrange devices** mode on the Devices screen (tune icon at the top, or long-press a card).
- **Priority devices:** starred devices always stay at the top under "Priority".
- **Ordering:** move devices up/down with arrows.
- **Small / large cards:** a small card shows name, status, power and the switch on one line.
- **Categories:** create, rename, reorder and delete categories such as "Manholes" or "Lighting"; assign devices; tap a header to collapse the group.

## 2.6.2 — 2026-10-01
- **Illustrated setup guides** for eWeLink and Tuya (English/Turkish, on GitHub).
- Guide links in Settings → About; "Open the illustrated guide" button in the setup wizard.
- Fix: the status card sometimes said "Updated in … seconds".
- Energy note is now brand-neutral.

## 2.6.1 — 2026-10-01
- First-run **"Where are your devices?"** step: eWeLink or Tuya / Smart Life path.
- Step-by-step Tuya Cloud project guide and connect step.
- **Power-drop alarm** now also works on single-channel power-metering plugs (Tuya plugs, eWeLink POW).
- Privacy policy updated to cover Tuya.

## 2.6.0 — 2026-10-01
**Tuya / Smart Life support**
- Smart Life and Tuya Smart devices are monitored through the user's own free Tuya Cloud project.
- Live alarms **under one second** via Tuya's message service (Pulsar).
- eWeLink and Tuya devices in one list; alarms, rules, automations and history work the same.
- Warning when the Tuya trial expires or the keys are wrong.
- Settings → Account → Tuya / Smart Life connect dialog.

## 2.5.2 — 2026-10-01
- Settings → About → **Contact & feedback** (switchguardapp@gmail.com).

## 2.5.1 — 2026-10-01
- **History is shown in the selected language**; existing entries are translated automatically.
- New notifications switch language immediately.

## 2.5.0 — 2026-10-01
- In-app **language setting**: phone language / English / Türkçe.

## 2.4.0 — 2026-10-01
- New automation: **"is on but its power drops below"** (SONOFF SPM-4Relay / DUALR3 channels), with start-up grace and duration.

## 2.3.1 — 2026-09-30
- Fix: with some App IDs the live connection failed and short on/off pulses were missed.
- Unseen-events badge on the History tab.
- "Autostart" setting for Xiaomi phones; the monitoring service restarts when the app is opened if needed.

## 2.3.0 — 2026-09-30
- **SwitchGuard Pro** (one-time Google Play purchase): the free version monitors 1 device, Pro monitors all.
- Fix: Back from other tabs returns to Devices.

## 2.2.0 — 2026-09-30
- **Per-device alarm sound.**
- **"Monitoring stopped — signed out"** warning when the eWeLink session is opened on another phone.
- Open-source license (GPL-3.0).

## 2.1.0 — 2026-09-29
- **Energy monitoring:** power, voltage, current; daily/monthly consumption and a 7-day chart.
- **Automations:** "stays on/off for", power thresholds, switch devices, alarm/notification.
- eWeLink **device timers** and a **daily summary** notification.
- Multi-channel devices fold their channels behind a summary row.
- Fix: state reverting to the old value after switching from the app.

## 2.0.1 — 2026-09-29
- Fix: unreadable text in dark theme.

## 2.0.0 — 2026-09-29
**SwitchGuard**
- New name and Material 3 design; English and Turkish.
- **Live monitoring** over eWeLink WebSocket with periodic backup checks.
- Per-device rules (alarm / notification / none), quiet hours, ignore brief disconnections.
- Switch devices from the app, event history, logo and store graphics.

## 1.0 — 2026-09-29
- First release ("eWeLink Alarm"): a simple app that monitors eWeLink devices' on/off and online state and rings an alarm.
