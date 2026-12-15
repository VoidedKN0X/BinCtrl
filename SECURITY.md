# Security policy

Thank you for helping keep BinCtrl and its users safe.

## Reporting a problem

**Please don't report security problems in a public issue.** Report them privately instead:

1. Go to the [Security tab](https://github.com/VoidedKN0X/BinCtrl/security) of this repo.
2. Click **Report a vulnerability** and describe what you found, how to reproduce it, and which version of BinCtrl you used.

Only the maintainer can see the report. I'll reply as soon as I can, work on a fix, and credit you in the changelog if you'd like.

## Supported versions

Only the latest release gets security fixes. Please update before reporting, and check the [changelog](CHANGELOG.md) to see whether it's already fixed.

## What counts

BinCtrl has no server of its own. It talks only to Recycle!'s public API (api.fostplus.be) and its picture server (assets.recycleapp.be), over HTTPS, and keeps your addresses on your phone. So these count:

- Any way for BinCtrl to send your addresses, or anything else about you, anywhere other than Recycle!'s API, or more than the postcodes, streets and house numbers it needs
- Answers from Recycle! (or anything pretending to be it) that make BinCtrl crash, hang, open something you didn't tap or follow a link that isn't http(s)
- Ways around the app lock, or protected screens showing up in screenshots when they shouldn't
- Another app on the phone being able to read BinCtrl's data (your addresses, their calendars) or make BinCtrl do something you didn't ask for
- Weaknesses in the app lock PIN
- Anything that lets someone run code or read files they shouldn't

## How releases are protected

Every release is built from this repo by GitHub Actions and signed with the same release key. Its SHA-256 certificate fingerprint is:

```
C7:6F:44:6F:0C:F5:8B:30:0F:66:38:EA:C9:32:CE:CA:4D:EB:A6:41:4B:D7:CD:1D:27:CE:41:EE:03:86:90:82
```

The key never meets the build: the job that runs Gradle (and with it every plugin and library) has no secrets and produces an unsigned APK. A separate job that checks out nothing and runs no build code signs that APK, then refuses to pass it on unless it is signed by exactly this certificate and its contents are unchanged.

The [CtrlF-Droid repo](https://voidedkn0x.github.io/CtrlF-Droid/) only accepts APKs signed with this key.
