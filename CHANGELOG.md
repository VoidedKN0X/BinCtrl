# Changelog

What changed in each BinCtrl release. Every release on the [Releases page](https://github.com/VoidedKN0X/BinCtrl/releases) also lists the exact changes in that build.

To publish a new version: bump `versionCode` and `versionName` in `app/build.gradle.kts`, add a section here, and push to `main`. Pushes without a version bump only build; they don't make a release.

## v0.1.15 (2027-01-02)

Checked before this release was published, with builds shrunk like the released one that could only reach a made-up waste service on the test computer, and without a crash. **On a Samsung Galaxy S9:** updated from 0.1.14 with the app lock on, where a wrong PIN was refused and the right one opened the app, and the address, the calendar and a changed setting were kept; an address added, its calendar, the sorting guide and the recycling parks; nine settings changed, which were kept after a restart; and a panel that fills the screen on its side, when to lock again, in six text sizes on its side and in three upright: opened, an entry tapped, scrolled to its last line and closed with Back. **Not tried:** the real Recycle! service, and a real fingerprint.

### Fixed
- **A panel that fills almost the whole screen reacts to taps.** In two of the Ctrl apps, such a panel took no tap and didn't close with Back, with the phone on its side or with large text. BinCtrl has the same kind of panel; a narrow strip above it stays free now.
- With large text or the phone on its side, the question about settings that can't be read scrolls to its end, like the other questions.

## v0.1.14 (2026-12-30)

Checked before this release was published, with a made-up address and a made-up Recycle! server, and without a crash of BinCtrl. **On a Samsung Galaxy S9, with a test copy shrunk like the released one:** updating from 0.1.13 with a PIN, with the address and its calendar still there, a wrong PIN refused and the right one accepted; and typing on while a search took five or six seconds: 0.1.13 showed nothing for about three seconds, 0.1.14 "Searching…" until the answer was there, three times in a row and looked at several times a second. Choosing another kind of collection point while the list was still loading ended with the right list in both versions. **On an Android emulator, with a test build and the largest text:** the pages, lists and questions in German and French, upright and on their side, and, before an address was added, in English on its side, with "Clear saved data" readable to its last word. **Not tried again,** because nothing in them changed: reminders, the calendar file, backups, and turning the lock or the fingerprint on and off. **Not tried:** the real Recycle! service.

### Fixed
- Typing on while your town or street is being looked up keeps "Searching…" on the screen until the answer is there. The page went blank for a few seconds.
- With large text or the phone on its side, a question's text scrolls to its end. The end of "Clear saved data" couldn't be read.
- With large text or the phone on its side, the lists that open from the bottom scroll to their last line.
- With large text, more of the names and explanations in the settings is shown, and page titles and buttons take a second line instead of being cut off.

## v0.1.13 (2026-12-26)

Checked before this release was published, on a Samsung Galaxy S9 with a made-up address and a made-up Recycle! server, without a crash of BinCtrl. **With a test copy shrunk like the released one:** updating from 0.1.12 with a PIN, with the address and its calendar still there; a wrong PIN and then the right one; the PIN page on its side in English, German and Dutch, also with larger text and with the phone turned while typing; "Cancel" and Back while the lock is being turned off and on; Settings, light and dark, with normal and larger text; the Calendar, Sorting and Parks pages, with "opens Tuesday"; and a backup saved to a file and restored after a setting was changed and after the address was removed: both were back, also after a restart; and the calendar exported as an .ics file, with all its events, also over an older, longer file. **With a test build:** a setting while BinCtrl's folder can't be written, which says so and works again afterwards; restoring a backup then, which brings the addresses back and says in one message that the settings couldn't be saved; a backup to a place that refuses to be written (the .ics file with the copy shrunk like the released one), which says so, leaves no empty file behind and leaves an older file picked instead as it was; and turning on fingerprint unlock with a stand-in for the finger: it stayed off after a wrong PIN, went on after the right PIN and the finger, and opened BinCtrl at the next start. **On an Android emulator:** the Upcoming and Parks pages, Settings and the PIN pages in English, German, French and Dutch, dark with normal text and light with text at twice the size. **Not tried:** a real fingerprint, a phone that is really full, and Recycle!'s own server in this version.

### Fixed
- **Turning on fingerprint unlock asks for your app PIN first.** Before, somebody who got hold of the unlocked phone and could add a fingerprint to it could keep a way into BinCtrl.
- A setting that can't be saved, for example on a full phone, says so. The switch only jumped back.
- A backup or a calendar file that can't be written no longer leaves an empty file behind.
- **The PIN page fits a phone on its side**, with the digits next to the dots. The keys no longer lose their background after a wrong PIN, and a long message that goes away doesn't move them. While a PIN is being saved the page says so, and Cancel and Back wait for it.
- A recycling park's "opens Tuesday" is written with a capital again in English and German.

## v0.1.12 (2026-12-26)

Checked before this release was published, on a Samsung Galaxy S9, with a made-up address and made-up answers, in test copies shrunk like the released ones, without internet and without a crash. By tapping: typing the PIN after updating from 0.1.11, where the address and its calendar stayed; turning the app lock off and on again; and "Forgot PIN?" while answers were still 20 seconds away: address, calendar, calendar file and key were gone, and still were after the answers had come in. An address added after that stayed after a restart. "Clear saved data" was tapped too, but BinCtrl fetches the calendar again right after it, so whether an earlier answer was dropped couldn't be seen; that, and removing an address, was only tested automatically. The answers and the refresh were started with test commands. Not seen: Recycle!'s real server, a reminder, a file that can't be deleted, a real fingerprint, and the reset with a real screen lock.

### Fixed
- **A calendar you deleted no longer comes back by itself.** When BinCtrl was just fetching the calendar of an address, the answer was still saved after "Forgot PIN?", after "Clear saved data" and after you removed that address. What was fetched before is now dropped.
- **"Forgot PIN?" also deletes the calendar file made for "Add to calendar"** and which reminders were sent. When one of these can't be deleted, the lock stays on and BinCtrl says so. The key your addresses were encrypted with goes too; it opened nothing any more.

## v0.1.11 (2026-12-25)

Checked before this release was published, on a Samsung Galaxy S9 with made-up addresses and test builds shrunk like the released ones, without internet and without a crash: updating from 0.1.10 with the app lock on, and turning the lock off and on again. With the lock on, Android ended BinCtrl while the page to choose a file was open: after the PIN the backup held the addresses, and BinCtrl said "Saved". The same while the addresses couldn't be opened: BinCtrl said so and made no backup; the empty file you had just named stays behind. A backup made by 0.1.10 was restored. The empty backup itself didn't come up in 0.1.10 on this phone: it depends on how fast the phone reads the addresses. **Only in automatic tests:** restoring a backup without addresses. **Only read in the code:** settings that can't be opened during a backup, and the message about addresses that were put aside with "Start empty".

### Fixed
- **A backup is never made without your addresses any more.** When Android had closed BinCtrl while you picked the file, the backup could be empty and still say "Saved", and restoring it removed your addresses. BinCtrl now waits until they have been read. When they or your settings can't be opened, it makes no backup and says why.
- **Restoring a backup without addresses leaves yours as they are**, also one made by an earlier version, and BinCtrl says so before you confirm.
- After "Start empty", a backup says that the addresses that can't be opened aren't in it.

## v0.1.10 (2026-12-25)

Checked before this release was published, on a Samsung Galaxy S9 with made-up addresses and test builds shrunk like the released ones, without internet and without a crash: updating from 0.1.9 with the app lock on; turning the lock off and on again; damaged settings, which 0.1.9 silently replaced by the standard ones and this version says and keeps, with "Try again" and "Start over"; a damaged lock file, where the PIN still worked; "Forgot PIN?", after which the addresses, the settings and the file that was put aside were gone and the lock was off; and the notification that reminders wait, though with made-up addresses that had no collections coming, so no reminder was really lost there. The phone itself wasn't restarted for that. **Only in automatic tests:** a full storage, a lock that can't be turned off or reset because nothing can be saved, and both lock files damaged. **Not tried:** a real fingerprint, and reminders with a real collection calendar.

### Fixed
- **Settings that can't be read are no longer taken for the standard ones.** BinCtrl says so and lets you try again or start over. Until then BinCtrl hides itself in screenshots and recent apps, the reminders you had set keep coming, and nothing is written over the damaged file. After a restart of the phone Android has forgotten the reminders; BinCtrl then tells you in a notification that they wait until you open it.
- **A damaged lock file no longer turns the app lock off.** BinCtrl keeps a second copy, and your PIN is checked with that. If both can't be read, the app stays locked.
- When the phone's secure storage gives no key for a change you made, BinCtrl keeps trying for a day for as long as it runs, and says that the change is only in memory until then.
- **A first save that couldn't be put in its place is no longer written over** by the next one.
- "Forgot PIN?" only turns the app lock off once everything it deletes is gone from the phone. When something can't be deleted, the lock stays on and BinCtrl says so.
- Turning the app lock off only counts once that is saved. When it can't be, the lock stays on, your PIN keeps working and BinCtrl says so.

## v0.1.9 (2026-12-24)

Checked on a test phone (Galaxy S9) with test builds of 0.1.8 and this version and made-up addresses, without internet and without a crash. In 0.1.8, one start in which the key didn't answer put the address away for good, and the next one was saved unencrypted; after the update both were there, encrypted, also when the app was stopped at each step of the change of keys, and the PIN still worked. With a key that doesn't answer or doesn't work, BinCtrl said so and nothing on the phone changed; after Start empty and a new address, the old ones came back when their key worked again. With the PIN's key gone, a new PIN could be chosen after the fingerprint and after the phone's screen lock, and the addresses stayed. A half typed postcode was still there after turning the phone and back. That phone has no separate security chip, so the faults themselves, the fingerprint and the screen lock were imitated. Not tried on a phone: the notice of the collection reminders, and restoring a backup while the addresses can't be opened. After the last small change, to how a save is put in its place, only the update from 0.1.8 with an address and adding addresses with a restart in between were repeated on the phone.

### Fixed
- **A way back in when a phone update broke the key behind your PIN.** Some phones lose the key behind the PIN when the system is updated, and then refuse the right PIN. BinCtrl now says so, and lets you in with your fingerprint or by resetting the lock with your phone's screen lock; you then choose a PIN again. Your addresses and settings stay.
- **Your addresses no longer vanish when the phone's secure storage doesn't give the key.** Earlier versions put the list aside after one failed try and started without it. Nothing was deleted: a list that was put aside comes back by itself when the key works, together with what you added since. If the key is really lost, no app can open that list any more; BinCtrl says so and lets you start empty or restore a backup.
- **Your addresses are never saved unencrypted any more.** Earlier versions did that when there was no key. A list saved that way is encrypted as soon as there is a key.
- **Collection reminders say so when they can't work** because your addresses can't be opened, instead of staying silent.
- **Turning the phone keeps what you were typing** and the page you were on.

### Behind the scenes
- The keys no longer depend on the phone's separate security chip; a key that still works moves over by itself.
- A save that can't be put in its place no longer removes the copy that was there.

## v0.1.8 (2026-12-23)

Checked before this release was published, with unit tests and with test builds on a Samsung Galaxy S9 with a made-up address and calendar: updating from 0.1.7 with the app lock on keeps the address, Sorting in four languages, light and dark and up to the largest text size, the search, "This month" and "Remind me about", each with made-up doubles. Not tried: live data from the Recycle! service.

### Fixed
- **Two rows with the same name, such as "Bulky waste", now say what sets them apart.** Recycle! can have two kinds with different names in Dutch ("Grofvuil" and "Grofvuil op aanvraag") that get the same name in another language, so Sorting could show what looked like the same row twice. Each now has a second line, and so do the search results in Sorting, "Remind me about" in Settings and "This month" in Calendar.
- When two kinds with the same name say the same, or one of them says nothing at all, Sorting shows only one. "Remind me about" has one switch for two kinds that nothing sets apart.

## v0.1.7 (2026-12-23)

Checked before this release was published, with test builds on a Samsung Galaxy S9 and a made-up address and calendar: updating from 0.1.6 with the app lock on keeps the address, and going back to the top on Upcoming, Calendar and Sorting. Not tried: going to the top on Parks (the same code), and live data from the Recycle! service.

### Fixed
- **Tap the tab you're on to go back to the top** of its page, in the bar at the bottom and in the side rail in landscape. Until now that did nothing.

### Behind the scenes
- The clocks behind "today", "updated … ago" and the parks' opening hours wait while the app isn't on screen. No difference in battery use was measured.

## v0.1.6 (2026-12-23)

Checked with unit tests, among them recorded answers of the Recycle! service. On a phone only the start, the tab bar and the pages without an address were looked at; Sorting with live data was not.

### Fixed
- **Sorting: "Batteries" opens its kinds at once.** Recycle! wraps some fractions in a level with a single entry of the same name; such levels are now skipped.
- **A fraction Recycle! lists twice under one name** ("Bulky waste" in some towns) shows once when both say the same. When they differ both stay, each with a line that says how.

### Changed
- **The blur behind the tab bar** is the app's own code now, drawn only when what's behind it changes, instead of a library's. It looks the same.
- **Switches in Settings** have the same icon tile as the other rows.

## v0.1.5 (2026-12-18)

### Fixed
- With large text or a long language, "Next collection" and "in 6 days" each get their own line instead of being cut ("NÄCHSTE A…") or broken in the middle of a word.
- French: "mis à jour à l'instant" no longer has a capital in the middle of the sentence.
- Fraction names always start with a capital ("Gft" next to "Restafval" and "PMD"), whatever the waste company wrote.
- The current tab always shows its name when there is room for it.
- A switch's explanation is never cut short; tiles next to each other are the same height; sideways, the tab names keep clear of the screen's edge; single-line texts end in an ellipsis or shrink instead of being cut off.

### Security
- The keyboard is asked not to learn from what you type in BinCtrl. Words it already knows are still suggested.
- Releases are signed with APK Signature Scheme v3 as well as v2, with the same key: updates install as before.

## v0.1.4 (2026-12-15)

### Fixed
- A reminder or app shortcut tapped after Android had closed BinCtrl in the background is no longer ignored.
- **Phone on its side:** screens keep clear of the navigation buttons and the camera cutout at the left or right edge.
- **Large text:** the bottom bar shows the selected tab's name only when it fits whole (no "Vi…"); a switch's explanation in Settings is never cut short.

## v0.1.3 (2026-12-15)

### Fixed
- An empty screen inside a scrolling page (no forecast or no results yet) could close BinCtrl in 0.1.2; it shows its message again.

## v0.1.2 (2026-12-15)

### Changed
- The **bottom bar** sits lower, closer to the bottom edge, like the other Ctrl apps.

### Fixed
- **Back** tapped twice quickly could close the main screen too and leave an empty screen.
- **Large text:** the bottom bar's tabs always fit (the selected tab's name shortens if it must), and empty screens' buttons no longer hide behind the bar.
- **TalkBack** no longer reads each fraction's name twice (its badge and its name).

## v0.1.1 (2026-12-15)

### Fixed
- **Finding your town:** a town's name ("Rumbeke", "Roeselare", "Sint Niklaas", "Liège" or "Luik") now finds its postcode; Recycle! only searches by number, so BinCtrl looks the name up on the phone in a list of Belgian place names (GeoNames, CC BY 4.0) and asks Recycle! for those postcodes. "8800 Rumbeke" works too.
- **Every place of a postcode:** a postcode with several places lists each on its own row (8800: Roeselare, Beveren, Oekene, Rumbeke), and the one you pick is what the address shows. Before, 8800 only showed as "8800 Beveren".

## v0.1.0 (2026-12-15)

The first Android version of BinCtrl, the Ctrl series' waste collection calendar for Belgium (until now only on Linux phones). It reads the public Recycle! data of Fost Plus, without an account.

### New
- **Addresses** in three steps (postcode, street, house number), checked with Recycle! before they're added; up to 12, with your own names, reordered and switched at the top of every tab.
- **Upcoming:** the next collection large with the fractions' logos and colours, changes (moved for a holiday, cancelled) in their own card, every collection day of the coming 4 to 26 weeks, the waste company's events and **Waste not collected?**
- **Calendar:** a month at a time with a coloured dot per collection, changed days marked, the chosen day's collections and the month's fractions.
- **Reminders** the evening before and/or the morning of, per address and per fraction, optionally for events, through Android's alarm clock (nothing keeps running in between). A time missed while the phone was off still reminds you if it isn't too late. **Send a test reminder**.
- **Sorting guide** with pictures and links, and a search that shows where something goes and where it must not go.
- **Recycling parks:** open now or when they open next, the week's hours, holidays, notes and **Open in maps**; glass bins, Bebat points and thrift stores around them.
- **Add to calendar** (an .ics file for DateCtrl or another calendar app) and **Export as .ics file**.
- Everything kept on the phone, encrypted, and shown offline.
- **Launcher shortcuts:** Calendar, Sorting guide, Recycling parks, Add an address.
- **Backup and restore** of addresses and settings in the same format as BinCtrl for Linux, the **app lock** with PIN and fingerprint, **Hide in screenshots** and **Hide in recent apps**.
- English, Dutch, French and German.
