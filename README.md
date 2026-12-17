# Vicu for Android, iPhone and iPad

**A calm, fast task manager for [Vikunja](https://vikunja.io/), on your phone and tablet.** Your tasks live on the device, so Vicu opens and works without a connection, and picks up where your desktop left off.

**[Website](https://vicutodo.app/)** · **[Download](#get-vicu)** · [Guide](https://vicutodo.app/guide/phone/) · [What's new](https://vicutodo.app/whats-new/) · [Desktop app and Vicu web](https://github.com/rendyhd/Vicu)

![License](https://img.shields.io/badge/license-MIT-blue)
![Platforms](https://img.shields.io/badge/platforms-Android%20%7C%20iPhone%20%7C%20iPad-brightgreen)
[![Ko-fi](https://img.shields.io/badge/support-Ko--fi-ff5e5b?logo=ko-fi&logoColor=white)](https://ko-fi.com/rendyhd)

<p>
  <img alt="Today on Android" width="24%" src="https://vicutodo.app/assets/img/screens/android-today-light.webp">
  <img alt="Quick add above the keyboard on Android" width="24%" src="https://vicutodo.app/assets/img/screens/android-quick-add-light.webp">
  <img alt="Today on iPhone" width="24%" src="https://vicutodo.app/assets/img/screens/ios-today-light.webp">
  <img alt="A shared project on iPhone" width="24%" src="https://vicutodo.app/assets/img/screens/ios-shared-light.webp">
</p>

## Get Vicu

| Platform | Get it |
|----------|--------|
| **iPhone and iPad** (iOS 17 or later) | [App Store](https://apps.apple.com/us/app/vicu-tasks/id6824149978) |
| **Android** 8 or later | Google Play beta (below), [APK](https://github.com/rendyhd/Vicu-Mobile/releases/latest) or [Obtainium](https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/rendyhd/Vicu-Mobile) |
| **Windows, macOS, Linux** | [Vicu for desktop](https://github.com/rendyhd/Vicu#get-vicu) |
| **A browser** | [Vicu web](https://github.com/rendyhd/Vicu#vicu-in-a-browser), a container you host yourself |

To join the Google Play beta:

1. Join the [vicu-beta Google Group](https://groups.google.com/g/vicu-beta) with the Google account on your phone.
2. [Become a tester](https://play.google.com/apps/testing/com.rendyhd.vicu).
3. Install Vicu from [Google Play](https://play.google.com/store/apps/details?id=com.rendyhd.vicu).

The Play version and the APK are the same signed build, so you can switch without losing data.

You need a Vikunja server, version **2.4.0 or newer**: your own or [Vikunja Cloud](https://vikunja.cloud/). Enter its address, sign in with a password, single sign-on or an API token, and pick your Inbox. For passkeys, see [Getting started](https://vicutodo.app/guide/getting-started/).

## What you get

A task lands in your **Inbox**, gets a day, shows up in **Today** or **Upcoming**, and ends in the **Logbook**. Projects and labels are there when you need them.

- **[Add a task from anywhere](https://vicutodo.app/guide/phone/#add-a-task-from-anywhere).** Quick add, your voice, the share sheet, a Quick Settings tile on Android, or Siri and the Control Center on iPhone.
- **[Type it the way you think](https://vicutodo.app/guide/quick-add/).** `Call Ana tomorrow 3pm @call !high` sets the date, label and priority as you type.
- **[Widgets](https://vicutodo.app/guide/phone/#widgets).** Any list with tap-to-complete, today's routines, and quick add on Android.
- **[Swipe](https://vicutodo.app/guide/phone/#swipes-and-gestures)** right to complete, left to schedule, or choose your own actions.
- **[Reminders](https://vicutodo.app/guide/phone/#notifications)** at a time or [at a place](https://vicutodo.app/guide/phone/#location-reminders-and-places): "Call mom when I get home." Where a place is never leaves the phone.
- **[Organize](https://vicutodo.app/guide/projects/).** Projects, sections, labels, templates, [routines](https://vicutodo.app/guide/routines/) and [custom lists](https://vicutodo.app/guide/custom-lists/), the same as on your desktop.
- **[Plan your day](https://vicutodo.app/guide/plan/).** Put tasks on a timeline beside your phone's calendars.
- **[Work together](https://vicutodo.app/guide/collaboration/).** Share projects, assign tasks, and talk in comments.
- **[Use an assistant](https://vicutodo.app/guide/assistant/), if you want one.** Talk, and get tasks back to check. It runs on the AI model you choose.
- **[Vicu Pro](https://vicutodo.app/guide/pro/).** Optional tools for people who lead work with others. Free, and off until you turn it on.

Vicu has no server or account of its own, no analytics and no ads. Your data goes to your Vikunja server, and to another service, such as an AI provider or address search, only when you use one ([privacy policy](docs/privacy-policy.md)).

Android and iPhone run one app from one codebase. A few things differ because of the platform: see [Android and iOS differences](https://vicutodo.app/guide/phone/#android-and-ios-differences).

> [!NOTE]
> Vikunja has no place for an app's own settings, so Vicu keeps them in tasks it marks done and hides. You may see them in other Vikunja apps. Leave them in place ([why](docs/hidden-tasks.md)).

## Build from source

Kotlin with Compose Multiplatform and Material 3. You need JDK 17 or newer, and for the iOS app a Mac with Xcode 26 and XcodeGen.

| Folder | What is in it |
|--------|---------------|
| `shared` | Screens, sync and data, for both platforms |
| `app` | The Android app and its widgets |
| `iosApp` | The iOS app, its widgets and the share extension |

```bash
./gradlew test
./gradlew installDebug
```

The iOS build is described in [`docs/ios.md`](docs/ios.md), the architecture and conventions in [`CLAUDE.md`](CLAUDE.md), and the rules shared with the desktop app in [`docs/cross-app-semantics-v1.md`](docs/cross-app-semantics-v1.md).

## Help out

- [Report a bug or share an idea](https://github.com/rendyhd/Vicu-Mobile/issues)
- [Translate Vicu](docs/translating.md)
- [Support it on Ko-fi](https://ko-fi.com/rendyhd): Vicu is free, with no paid tier

MIT licensed. Vicu is an independent app, not made by the Vikunja team.
