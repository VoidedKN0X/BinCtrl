# BinCtrl

**The waste collection calendar for Belgium, with reminders.**

[![Latest release](https://img.shields.io/github/v/release/VoidedKN0X/BinCtrl?label=download)](https://github.com/VoidedKN0X/BinCtrl/releases/latest) ![Android 15+](https://img.shields.io/badge/Android-15%2B-3DDC84?logo=android&logoColor=white) [![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE) ![Telemetry-free](https://img.shields.io/badge/telemetry-none-brightgreen) ![No account](https://img.shields.io/badge/account-none-brightgreen) [![Sponsor](https://img.shields.io/badge/sponsor-GitHub-ea4aaa?logo=githubsponsors&logoColor=white)](https://github.com/sponsors/VoidedKN0X)

BinCtrl tells you when your waste is collected and reminds you the evening before. It replaces Fost Plus' Recycle! app: it reads the same public Recycle! data the recycleapp.be web app uses, for every municipality whose waste company publishes its calendar through Recycle!, without an account, ads or tracking.

Part of the [Ctrl series](#the-ctrl-series) by VKNXWorks. It's the Android version of [BinCtrl for Linux phones](https://github.com/VoidedKN0X/BinCtrl-Linux), with the same features where Android allows; backups move between the two.

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/VoidedKN0X/BinCtrl"><img src=".github/assets/badge_obtainium.png" alt="Get it on Obtainium" height="80"></a> <a href="https://voidedkn0x.github.io/CtrlF-Droid/"><img src=".github/assets/badge_ctrlf-droid.png" alt="Get it from our F-Droid repo" height="80"></a>

## Screenshots

<p>
<img src=".github/assets/screenshots/1-upcoming.png" width="200" alt="Upcoming">
<img src=".github/assets/screenshots/2-calendar.png" width="200" alt="Calendar">
<img src=".github/assets/screenshots/3-sorting.png" width="200" alt="Sorting">
<img src=".github/assets/screenshots/4-recycling-parks.png" width="200" alt="Recycling parks">
</p>

## Features

- **Addresses:** add one in three steps, as Recycle! knows it: postcode or town (every place of a postcode on its own row, like "8800 Rumbeke" next to "8800 Roeselare", and the one you pick is what the address shows; a town's name is looked up on the phone), street, house number; checked with Recycle! before it's added (and you're told when it has no collections). Up to 12 addresses, each with your own name ("Home"), reorder, remove; switch between them at the top of every tab
- **Upcoming:** the next collection large, with the fractions' own logos and colours (PMD, paper-cardboard, residual waste, GFT/organic, glass, textile, Christmas trees, … exactly as your waste company calls them, in your language); changes in their own card (moved for a public holiday: "Mon 6 Apr → Wed 8 Apr · Public holiday"); then every collection day of the coming 4, 8, 12 or 26 weeks, cancelled collections struck through, replacement days marked; the waste company's events (tap for the details and their link); and your waste company with **Waste not collected?** (their page and phone number)
- **Calendar:** a month at a time (buttons or swipe), a dot in the fraction's colour for every collection, a mark on changed days, today and the chosen day highlighted; the chosen day's collections below and the month's fractions with how often they come
- **Reminders** (off until you turn them on): the evening before (at a time you choose, 16:00 to 23:30) and/or the morning of (4:00 to 11:30), per address and per fraction ("Remind me about"), and optionally for events. "Tomorrow: PMD and Paper-cardboard · Put it out this evening", with a note when a collection comes instead of on another day. Tapping one opens the calendar on that day. **Send a test reminder** sends one for the next collection
- **No app running in between:** Android's alarm clock wakes BinCtrl at your reminder times; it looks at its kept calendar (refreshed when it's older than 12 hours), notifies and is done. A time missed while the phone was off still reminds you afterwards as long as it isn't too late (evening reminders until midnight, morning ones until noon), and never twice. **Run in the background** turns all of it off
- **Sorting guide** ("what goes where"): your waste company's fractions with what goes in, what doesn't and what's good to know, with Recycle!'s pictures and links, as a tree where the guide has several kinds. A **search** through all of it ("glas", "frituurvet", "piles") lists where something goes, and separately where it must *not* go
- **Recycling parks** for your postcode: open now (until when) or when they open next; the week's opening hours, days with other hours (holidays) coming up, the park's own notes and link, and **Open in maps** (any maps app, MapsCtrl too). **Other collection points** around them: glass bins, Bebat battery points and thrift stores, those in your postcode first
- **Your calendar app:** **Add to calendar** hands the collections from today on to your calendar app as an .ics file (DateCtrl shows them and imports them into the calendar you pick: one all-day event per fraction and day, with stable IDs, so adding again later skips the ones already there); or **Export as .ics file**
- **Offline:** each address's calendar (two months back to a year ahead), sorting guide, parks and the logos are kept on the phone and shown without a connection ("Offline · 3 h ago")
- **Launcher shortcuts** (long-press the icon): Calendar, Sorting guide, Recycling parks, Add an address
- **Backup and restore** of your addresses and settings as a file, in the same format as BinCtrl for Linux (never the PIN; privacy settings only get stricter)
- **App lock** with its own PIN and optional fingerprint unlock, and **Hide in screenshots** / **Hide in recent apps** (both off until you turn them on)
- **English, Dutch, French and German**, following your phone's language; the collection data comes in the same language from Recycle!
- **Ctrl look**, shared by every Ctrl app: dark and light, following your phone's dark theme setting, one accent colour per app (BinCtrl's is leaf green, or your wallpaper's), your phone's own fonts, 24 or 12 hours; landscape, tablet and foldable layouts
- **Short vibrations** when you switch tabs, flip a switch, pick a day in the calendar or type your PIN; a firmer one after a wrong PIN. They are Android's own touch feedback, which has its setting in Android

## Requirements

- Android 15 or newer, on a 64-bit ARM phone (nearly every phone from the last several years)
- An address in Belgium whose waste company publishes through Recycle! (nearly every municipality in Flanders and Wallonia)
- **Google-free and de-Googled:** no Google Play services, Firebase or other Google libraries, and the app never contacts Google. It works the same on de-Googled phones (GrapheneOS, CalyxOS, /e/OS, LineageOS without Google apps).

## Install

1. Open the [latest release](https://github.com/VoidedKN0X/BinCtrl/releases/latest) on your phone, scroll down to **Assets** and tap the file that ends in `.apk` (for example `BinCtrl-v0.1.0.apk`). The "Source code" zip and tar.gz files are not the app; you don't need them.
2. Open it on your phone. Android may ask you to allow installing apps from your browser or file manager.
3. Updates install over the old version. Your addresses and settings are kept.

**Automatic updates:** on your phone, tap one of the buttons above.

- **Obtainium:** install [Obtainium](https://github.com/ImranR98/Obtainium) first. The button adds BinCtrl and installs every new release for you.
- **F-Droid:** adds the [CtrlF-Droid repo](https://voidedkn0x.github.io/CtrlF-Droid/) to F-Droid, Droid-ify or Neo Store, with every Ctrl app and automatic updates.

If the Obtainium button doesn't open the app, add `https://github.com/VoidedKN0X/BinCtrl` in Obtainium by hand.

## Is it safe to install?

- **Open source.** All of BinCtrl's code is in this repo, under the GPL-3.0 licence. Anyone can read it.
- **Built by GitHub, not on a personal computer.** Every release on the Releases page is built by [the build workflow](.github/workflows/build.yml) on GitHub Actions, straight from the code in this repo. Each build also runs the unit tests and checks that the app has no Google libraries. The signing key is kept away from the build: one job builds the APK without any secrets, and a separate job that runs no code from this repo signs it and checks the signature against the fingerprint below.
- **Always signed with the same key.** Android refuses to install an update signed with a different key over BinCtrl, and the CtrlF-Droid repo only accepts APKs signed with this key. The SHA-256 fingerprint of BinCtrl's signing certificate is:

  ```
  C7:6F:44:6F:0C:F5:8B:30:0F:66:38:EA:C9:32:CE:CA:4D:EB:A6:41:4B:D7:CD:1D:27:CE:41:EE:03:86:90:82
  ```

  Advanced users can check it with [AppVerifier](https://github.com/soupslurpr/AppVerifier).

**Check a download.** Every release is built and published by GitHub Actions, never on a personal computer:

- The release notes end with the APK's **SHA-256** checksum. Compare it with `sha256sum BinCtrl-vX.Y.Z.apk` (or `Get-FileHash` on Windows).
- Each release APK has a signed **build provenance attestation**. With the [GitHub CLI](https://cli.github.com/), `gh attestation verify BinCtrl-vX.Y.Z.apk -R VoidedKN0X/BinCtrl` proves it was built by this repo's workflow from the tagged commit.
- The signing-certificate fingerprint above stays the same for every release.

**Permissions.** BinCtrl asks for only this:

| Permission | What BinCtrl uses it for |
| --- | --- |
| Full network access | Recycle!'s public API (`api.fostplus.be`) for postcodes, streets, collections, the sorting guide, parks and collection points, and `assets.recycleapp.be` for the logos and pictures. HTTPS only; nothing else is contacted. |
| Show notifications | The reminders. Asked for only when you turn one on. |
| Run at startup | Android forgets alarms when the phone restarts; BinCtrl sets your reminder times again then (and sends one that's still due). Nothing runs when reminders are off. |
| Use biometric hardware | Optional fingerprint unlock for the app lock. |
| App-internal broadcasts (`com.vknxworks.binctrl.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`) | Added by AndroidX so that only BinCtrl itself can send to its own internal receivers. It isn't something you grant and gives no access to anything. |
| Hide other apps' floating windows over the PIN screen | While the lock or PIN screen, or a reset or restore confirmation, is showing, other apps' floating windows (chat heads, overlays) are hidden over it, so nothing can cover or imitate it. No prompt; overlays work as usual everywhere else. |

No location, contacts, calendar, storage or exact-alarm permission. BinCtrl doesn't need your location: you type your address. Adding to your calendar goes through your calendar app, which asks you first.

See [Privacy](#privacy) for what happens to your data.

## Getting started

- **Add your address:** BinCtrl asks for it the first time. Type your postcode (or your municipality), pick it, type a few letters of your street, pick it, then your house number. Give it a name if you like.
- **Switch addresses:** tap the address at the top of any tab. **Manage addresses** renames, reorders and removes them, and turns reminders on or off for each.
- **Reminders:** tap your profile picture, then **Settings**, and turn on **The evening before** and/or **The morning of**. Android asks once whether BinCtrl may show notifications. **Send a test reminder** shows what they look like.
- **Sorting guide:** type what you want to throw away in the search box on the Sorting tab.
- **Your calendar app:** Calendar tab, at the bottom: **Add to calendar**.

Settings, Addresses and About are behind your profile picture at the top right of every tab.

## App lock

Turn it on under **Settings > Privacy and security > App lock** (tap your profile picture at the top right, then **Settings**). It's off until you turn it on.

- **Its own app PIN** of at least 6 digits, separate from your phone's screen lock. Very obvious PINs such as 111111 or 123456 are refused.
- **Unlock with fingerprint** (optional) only accepts strong biometrics, checked by the phone's secure hardware. Turning it on asks for your app PIN first. The PIN is still needed after the phone restarts and at least every 72 hours.
- **The PIN is never stored.** It's stretched with 600,000 rounds of PBKDF2 and mixed with a key held in the phone's secure hardware.
- **Wrong PINs:** after 5 tries you wait 30 seconds, doubling up to 15 minutes. Restarting the app or the phone, or changing the clock, doesn't skip the wait.
- **Lock again:** as soon as you leave the app (the default), after 1, 5 or 15 minutes or 1 hour away, or only when the app restarts.
- **Forgot your PIN?** It can't be recovered. The lock screen offers to remove your addresses and their calendars (what the lock protects), reset the settings and turn the lock off. If your phone has a screen lock (PIN, pattern or password), it asks for that first, so someone who picks up your unlocked phone can't reset BinCtrl's lock and get in.
- **Reminders still come while BinCtrl is locked**, so turn them off if they shouldn't show. On the phone's lock screen they follow Android's notification settings.

**Hide in screenshots** and **Hide in recent apps** (both off by default): the first keeps BinCtrl out of screenshots and screen recordings, the second shows a blank card in the recent-apps view while screenshots still work. With the app lock on, the recent-apps view always shows a blank card.

## Privacy

**Telemetry-free.** BinCtrl has no analytics, crash reporting, usage stats or tracking of any kind, and no account.

- **What leaves your phone:** only the postcodes, streets and house numbers of your addresses, sent to Recycle!'s public API (by Fost Plus) to get their calendars, the sorting guide and parks, plus the requests for the logos and pictures. Your names for your addresses, your reminders and your settings never leave the phone.
- **HTTPS only**, checked against the phone's own certificate authorities; plain HTTP is refused.
- Your addresses and their calendars are stored encrypted on the phone (AES-256-GCM, with a key protected by the phone's secure hardware). That protects them if the files are ever copied off the phone; it works without a PIN and is separate from the app lock. The logos are public pictures and kept as they are.
- BinCtrl is left out of Android's cloud backup and its phone-to-phone transfer, so nothing leaves the phone that way. Use **Backup and restore** to move your addresses yourself.
- The links on the waste company card, in the sorting guide and on the You page open in your browser, only when you tap them. **Waste not collected?** opens their page or the phone app with their number filled in; BinCtrl never calls by itself.

BinCtrl is not made or endorsed by Fost Plus or any waste company. Collection calendars, fractions, logos, the sorting guide, recycling parks and collection points come from [Recycle!](https://www.recycleapp.be/) and the waste companies that publish through it.

Finding a postcode by a town's name uses a list of Belgian postcodes and place names built into BinCtrl, made from the postal code data of [GeoNames](https://www.geonames.org/) ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)), with the other languages' names of larger towns added (`app/src/main/resources/com/vknxworks/binctrl/places-be.tsv`, made by BinCtrl for Linux's `scripts/make-places.py`). The search happens on the phone; only the postcodes found are sent to Recycle!.

## Security

Found a security problem? Please don't open a public issue: [report it privately](https://github.com/VoidedKN0X/BinCtrl/security/advisories/new). [SECURITY.md](SECURITY.md) says what counts, which versions get fixes and how releases are built and protected.

## What BinCtrl can't do on Android

- **Brussels:** addresses in the Brussels-Capital Region have no collections in Recycle!'s data (Bruxelles-Propreté publishes its own calendar), so BinCtrl can't show them.
- **Reminders to the minute:** BinCtrl uses Android's ordinary alarms, which Android may bring a few minutes late to save battery, instead of asking for the exact-alarm permission. A reminder is about the next morning, so a few minutes don't matter, and one that comes too late to matter is skipped.
- **Writing into your calendar by itself:** "Add to calendar" hands an .ics file to your calendar app, which asks which calendar to use, rather than writing into the calendar storage behind your back (that would need the calendar permission).
- **A home-screen widget:** not in this first version; the reminders and the launcher shortcuts are the way to see the next collection without opening the app.
- **Theme in the app:** like every Ctrl app on Android, BinCtrl follows your phone's dark theme setting, so the Linux version's Theme setting (and Pure black) isn't there. A backup from Linux keeps its theme for Linux.

## How BinCtrl is made

BinCtrl is a one-person project by VoidedKN0X (VKNXWorks). Much of the code is written with the help of AI (Claude, by Anthropic). I decide what the app does, review the changes and use the app myself. Every change is listed in the [changelog](CHANGELOG.md), and you can read every line of code here.

## Build from source

You need [Android Studio](https://developer.android.com/studio), or JDK 17 and the Android SDK.

1. Clone the repo:
   ```bash
   git clone https://github.com/VoidedKN0X/BinCtrl.git
   cd BinCtrl
   ```
2. Build the app and run the unit tests:
   ```bash
   ./gradlew assembleDebug testDebugUnitTest
   ```
   On Windows, use `gradlew.bat assembleDebug`.
3. The APK is in `app/build/outputs/apk/debug/`. Copy it to your phone and install it.

Or open the folder in Android Studio and press **Run** with your phone connected.

**Dependency verification.** Every library and build plugin download is checked against the sha256 checksums in `gradle/verification-metadata.xml`, and the build fails on any mismatch. When you change a dependency, a plugin or the Gradle version, run the **Dependency verification metadata** workflow (Actions tab, *Run workflow*), check the diff of the file it prints and commit it in the same push.

## Support the project

BinCtrl is free and open source. If it's useful to you, you can support development on [GitHub Sponsors](https://github.com/sponsors/VoidedKN0X). In the app, tap your profile picture: **About** at the bottom of the You page has **Support BinCtrl** and **Report a bug**, which opens the [issue tracker](https://github.com/VoidedKN0X/BinCtrl/issues). Please report bugs and ideas with the [bug report and feature request forms](https://github.com/VoidedKN0X/BinCtrl/issues/new/choose). Starring the repo helps too.

## The Ctrl series

Native apps for self-hosted services and everyday tools, all with the same design. Most of them exist for Android and for Linux phones (postmarketOS / Phosh). The Android apps install from their Releases page or the [CtrlF-Droid](https://github.com/VoidedKN0X/CtrlF-Droid) F-Droid repo, the Linux apps with apk from the [Ctrl apk repository](https://github.com/VoidedKN0X/ctrl-apk).

| App | What it's for | Android | Linux |
| --- | --- | --- | --- |
| AdCtrl | Control your AdGuard Home DNS server | [AdCtrl](https://github.com/VoidedKN0X/AdCtrl) | [AdCtrl-Linux](https://github.com/VoidedKN0X/AdCtrl-Linux) |
| ArrCtrl | Radarr, Sonarr, Prowlarr, Bazarr, qBittorrent, autobrr and Cleanuparr in one app | [ArrCtrl](https://github.com/VoidedKN0X/ArrCtrl) | [ArrCtrl-Linux](https://github.com/VoidedKN0X/ArrCtrl-Linux) |
| AskCtrl | Chat with Claude, OpenAI and your own AI servers, with your own keys | [AskCtrl](https://github.com/VoidedKN0X/AskCtrl) | [AskCtrl-Linux](https://github.com/VoidedKN0X/AskCtrl-Linux) |
| AuthCtrl | Offline two-factor authenticator with an encrypted vault | [AuthCtrl](https://github.com/VoidedKN0X/AuthCtrl) | [AuthCtrl-Linux](https://github.com/VoidedKN0X/AuthCtrl-Linux) |
| BeamCtrl | TV remote for phones with an IR blaster | [BeamCtrl](https://github.com/VoidedKN0X/BeamCtrl) | – |
| **BinCtrl** (this app) | Waste collection calendar for Belgium, with reminders | [BinCtrl](https://github.com/VoidedKN0X/BinCtrl) | [BinCtrl-Linux](https://github.com/VoidedKN0X/BinCtrl-Linux) |
| CallCtrl | Phone app: dialer, call history and in-call screen | [CallCtrl](https://github.com/VoidedKN0X/CallCtrl) | – |
| CameraCtrl | Private camera with RAW (DNG) on every lens | [CameraCtrl](https://github.com/VoidedKN0X/CameraCtrl) | [CameraCtrl-Linux](https://github.com/VoidedKN0X/CameraCtrl-Linux) |
| ChatCtrl | Matrix chat client for matrix.org and self-hosted Synapse | [ChatCtrl](https://github.com/VoidedKN0X/ChatCtrl) | [ChatCtrl-Linux](https://github.com/VoidedKN0X/ChatCtrl-Linux) |
| ClockCtrl | Alarms, timers, stopwatch and world clock | [ClockCtrl](https://github.com/VoidedKN0X/ClockCtrl) | [ClockCtrl-Linux](https://github.com/VoidedKN0X/ClockCtrl-Linux) |
| ContactCtrl | Contacts: browse, edit, import and export | [ContactCtrl](https://github.com/VoidedKN0X/ContactCtrl) | – |
| CordCtrl | Unofficial, native Discord client | [CordCtrl](https://github.com/VoidedKN0X/CordCtrl) | [CordCtrl-Linux](https://github.com/VoidedKN0X/CordCtrl-Linux) |
| CraftyCtrl | Manage Minecraft servers on Crafty Controller | [CraftyCtrl](https://github.com/VoidedKN0X/CraftyCtrl) | [CraftyCtrl-Linux](https://github.com/VoidedKN0X/CraftyCtrl-Linux) |
| DateCtrl | Calendar for the calendars on your phone and your accounts | [DateCtrl](https://github.com/VoidedKN0X/DateCtrl) | [DateCtrl-Linux](https://github.com/VoidedKN0X/DateCtrl-Linux) |
| DiagCtrl | Offline phone tests and reports | [DiagCtrl](https://github.com/VoidedKN0X/DiagCtrl) | – |
| DocCtrl | Private, offline viewer for PDFs, e-books and comics | [DocCtrl](https://github.com/VoidedKN0X/DocCtrl) | [DocCtrl-Linux](https://github.com/VoidedKN0X/DocCtrl-Linux) |
| FilesCtrl | File manager with NFS, SMB, SFTP, FTP and WebDAV | [FilesCtrl](https://github.com/VoidedKN0X/FilesCtrl) | [FilesCtrl-Linux](https://github.com/VoidedKN0X/FilesCtrl-Linux) |
| FluxCtrl | Native Fluxer chat client with voice and video calls | [FluxCtrl](https://github.com/VoidedKN0X/FluxCtrl) | [FluxCtrl-Linux](https://github.com/VoidedKN0X/FluxCtrl-Linux) |
| FrigateCtrl | Watch and review your Frigate NVR cameras | [FrigateCtrl](https://github.com/VoidedKN0X/FrigateCtrl) | [FrigateCtrl-Linux](https://github.com/VoidedKN0X/FrigateCtrl-Linux) |
| GalleryCtrl | Private, offline gallery with an encrypted vault | [GalleryCtrl](https://github.com/VoidedKN0X/GalleryCtrl) | [GalleryCtrl-Linux](https://github.com/VoidedKN0X/GalleryCtrl-Linux) |
| HomeCtrl | Native app for your Home Assistant | [HomeCtrl](https://github.com/VoidedKN0X/HomeCtrl) | [HomeCtrl-Linux](https://github.com/VoidedKN0X/HomeCtrl-Linux) |
| ImmichCtrl | Photos and backup for your Immich server | [ImmichCtrl](https://github.com/VoidedKN0X/ImmichCtrl) | [ImmichCtrl-Linux](https://github.com/VoidedKN0X/ImmichCtrl-Linux) |
| JellyCtrl | Movies, shows, music and Live TV from Jellyfin | [JellyCtrl](https://github.com/VoidedKN0X/JellyCtrl) | [JellyCtrl-Linux](https://github.com/VoidedKN0X/JellyCtrl-Linux) |
| LijnCtrl | Live De Lijn bus and tram departures | [LijnCtrl](https://github.com/VoidedKN0X/LijnCtrl) | [LijnCtrl-Linux](https://github.com/VoidedKN0X/LijnCtrl-Linux) |
| LinkCtrl | Connect your phone and computer (KDE Connect) | [LinkCtrl](https://github.com/VoidedKN0X/LinkCtrl) | [LinkCtrl-Linux](https://github.com/VoidedKN0X/LinkCtrl-Linux) |
| LumenCtrl | Private, offline photo and video editor | [LumenCtrl](https://github.com/VoidedKN0X/LumenCtrl) | [LumenCtrl-Linux](https://github.com/VoidedKN0X/LumenCtrl-Linux) |
| MailCtrl | Email for Gmail and Proton Mail | [MailCtrl](https://github.com/VoidedKN0X/MailCtrl) | [MailCtrl-Linux](https://github.com/VoidedKN0X/MailCtrl-Linux) |
| MapsCtrl | Private, offline maps and navigation | [MapsCtrl](https://github.com/VoidedKN0X/MapsCtrl) | [MapsCtrl-Linux](https://github.com/VoidedKN0X/MapsCtrl-Linux) |
| MemoCtrl | Notes on your Memos server | [MemoCtrl](https://github.com/VoidedKN0X/MemoCtrl) | [MemoCtrl-Linux](https://github.com/VoidedKN0X/MemoCtrl-Linux) |
| NaviCtrl | Music player for Navidrome servers | [NaviCtrl](https://github.com/VoidedKN0X/NaviCtrl) | [NaviCtrl-Linux](https://github.com/VoidedKN0X/NaviCtrl-Linux) |
| NtfyCtrl | Shared ntfy push service for the Ctrl apps, with topics and history | – | [NtfyCtrl-Linux](https://github.com/VoidedKN0X/NtfyCtrl-Linux) |
| PaperCtrl | Scan and browse documents on Paperless-ngx | [PaperCtrl](https://github.com/VoidedKN0X/PaperCtrl) | [PaperCtrl-Linux](https://github.com/VoidedKN0X/PaperCtrl-Linux) |
| PrintCtrl | Bambu Lab printers through Bambuddy, and Spoolman spools | [PrintCtrl](https://github.com/VoidedKN0X/PrintCtrl) | [PrintCtrl-Linux](https://github.com/VoidedKN0X/PrintCtrl-Linux) |
| ProxCtrl | Manage your Proxmox VE server | [ProxCtrl](https://github.com/VoidedKN0X/ProxCtrl) | [ProxCtrl-Linux](https://github.com/VoidedKN0X/ProxCtrl-Linux) |
| RecorderCtrl | Private, offline voice recorder | [RecorderCtrl](https://github.com/VoidedKN0X/RecorderCtrl) | [RecorderCtrl-Linux](https://github.com/VoidedKN0X/RecorderCtrl-Linux) |
| ReelCtrl | Video and music player for the files on your phone and network streams | [ReelCtrl](https://github.com/VoidedKN0X/ReelCtrl) | [ReelCtrl-Linux](https://github.com/VoidedKN0X/ReelCtrl-Linux) |
| RideCtrl | Offline maintenance, fuel and mod log for your vehicles | [RideCtrl](https://github.com/VoidedKN0X/RideCtrl) | [RideCtrl-Linux](https://github.com/VoidedKN0X/RideCtrl-Linux) |
| SeerrCtrl | Request movies and shows on Seerr / Jellyseerr | [SeerrCtrl](https://github.com/VoidedKN0X/SeerrCtrl) | [SeerrCtrl-Linux](https://github.com/VoidedKN0X/SeerrCtrl-Linux) |
| SendCtrl | Send files and text to nearby devices with LocalSend | [SendCtrl](https://github.com/VoidedKN0X/SendCtrl) | [SendCtrl-Linux](https://github.com/VoidedKN0X/SendCtrl-Linux) |
| ShutterCtrl | Remote control and photo transfer for Canon cameras | [ShutterCtrl](https://github.com/VoidedKN0X/ShutterCtrl) | – |
| SkyCtrl | Weather, air quality, pollen and warnings for your places | [SkyCtrl](https://github.com/VoidedKN0X/SkyCtrl) | [SkyCtrl-Linux](https://github.com/VoidedKN0X/SkyCtrl-Linux) |
| SoundCtrl | JBL headphones and speakers, without the account | [SoundCtrl](https://github.com/VoidedKN0X/SoundCtrl) | – |
| SumCtrl | Offline calculator, unit converter and work tools | [SumCtrl](https://github.com/VoidedKN0X/SumCtrl) | [SumCtrl-Linux](https://github.com/VoidedKN0X/SumCtrl-Linux) |
| SynapseCtrl | Administer your Matrix Synapse server | [SynapseCtrl](https://github.com/VoidedKN0X/SynapseCtrl) | [SynapseCtrl-Linux](https://github.com/VoidedKN0X/SynapseCtrl-Linux) |
| TalkCtrl | Cardo intercom settings, radio and updates | [TalkCtrl](https://github.com/VoidedKN0X/TalkCtrl) | – |
| TapoCtrl | Tapo plugs, bulbs and cameras on your home network | [TapoCtrl](https://github.com/VoidedKN0X/TapoCtrl) | [TapoCtrl-Linux](https://github.com/VoidedKN0X/TapoCtrl-Linux) |
| TextCtrl | Private SMS and MMS messaging | [TextCtrl](https://github.com/VoidedKN0X/TextCtrl) | – |
| TrueCtrl | Monitor and manage your TrueNAS server | [TrueCtrl](https://github.com/VoidedKN0X/TrueCtrl) | [TrueCtrl-Linux](https://github.com/VoidedKN0X/TrueCtrl-Linux) |
| TubeCtrl | YouTube without ads, with SponsorBlock, Return YouTube Dislike and DeArrow | [TubeCtrl](https://github.com/VoidedKN0X/TubeCtrl) | [TubeCtrl-Linux](https://github.com/VoidedKN0X/TubeCtrl-Linux) |
| VaultCtrl | Bitwarden and Vaultwarden password manager | [VaultCtrl](https://github.com/VoidedKN0X/VaultCtrl) | [VaultCtrl-Linux](https://github.com/VoidedKN0X/VaultCtrl-Linux) |
| WakeCtrl | Keep the screen awake, per app or while charging | [WakeCtrl](https://github.com/VoidedKN0X/WakeCtrl) | – |
| WrtCtrl | Manage your OpenWrt router | [WrtCtrl](https://github.com/VoidedKN0X/WrtCtrl) | [WrtCtrl-Linux](https://github.com/VoidedKN0X/WrtCtrl-Linux) |

## License

BinCtrl is licensed under the [GNU General Public License v3.0](LICENSE). © VKNXWorks

BinCtrl uses your phone's own fonts; nothing is downloaded. The fractions' logos and the sorting guide's pictures belong to Fost Plus and the waste companies and are shown as Recycle! serves them. The list of postcodes and place names comes from [GeoNames](https://www.geonames.org/) under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
