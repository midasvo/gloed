# Gloed

Gloed is a prototype of a native Android remote for Home Assistant lights. The goal is to let anyone in the room toggle or dim a lamp and see changes from a second phone.

**Offline demo.** Try a virtual pendant light in Dutch. Toggle it, drag the brightness slider or move from warm to cool white. Settings live in memory. The app has no network permission. Real Home Assistant controls are in the [delivery plan](docs/PLAN.md).

<img src="docs/demo.png" width="270" alt="Gloed demo showing the pendant at 65% brightness and 2700 K" />

## Build and run

Use JDK 21, the Android SDK with platform 37.1, and the committed Gradle 9.9.3 wrapper. Set `ANDROID_HOME` or create an untracked `local.properties` with `sdk.dir=/path/to/sdk`. The app targets API 36 and supports API 26 and later. The stable application ID is `rocks.midas.gloed`. Local debug builds use `rocks.midas.gloed.demo` and install alongside stable builds.

```sh
./gradlew clean lintDebug testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n rocks.midas.gloed.demo/rocks.midas.gloed.MainActivity
```

On Windows use `.\gradlew.bat` instead of `./gradlew`. Start an Android phone emulator before installing. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### Smoke test

1. Launch Gloed. Expect **Demo**, **Aan**, 65% and 2700 K.
2. Tap **Aan**. The lamp goes dark and the button reads **Uit**.
3. Drag **Helderheid**. The lamp turns on and tracks the selected percentage.
4. Drag **Lichtkleur** from warm to cool. Check both endpoints (2200 K and 6500 K).
5. Rotate the device. Values should survive rotation and controls should remain reachable by scrolling.

## Planned household controls

The interface starts in Dutch. Each phone chooses its own rooms and favourite lights. A shared server keeps the actual light state in sync.

| Control | Proposed behaviour |
| --- | --- |
| Film | Dim the selected living room lights to 15% at 2300 K |
| Gezellig | Set selected lights to 45% at 2700 K |
| Nacht | Light the route through the house at 8% |
| Ik wil zien | Set selected lights to 100% at their coolest supported white |
| Alles uit | Ask before switching off the selected lights |

These are editable examples. Users choose the targets. If a lamp is offline, the other lamps should still respond and the app should say which one it could not reach.

## Design choices

- Kotlin and Jetpack Compose, with a demo mode for development.
- One Home Assistant server per installation and an individual login per person.
- Home Assistant handles device protocols. Gloed uses its [WebSocket API](https://developers.home-assistant.io/docs/api/websocket/) for live updates and service calls.
- Local preferences, no separate Gloed account, no analytics.

## Project

[Household controls](https://github.com/midasvo/gloed/milestone/1) · [Quick access](https://github.com/midasvo/gloed/milestone/2) · [Contributor instructions](AGENTS.md) · [Test checklist](docs/TESTING.md)

Use synthetic device names and data in screenshots, tests and issues. Keep server addresses, tokens and personal details out of Git.

## Obtainium

After the first stable release, add `https://github.com/midasvo/gloed` in Obtainium and leave prereleases disabled. One universal APK per release means no architecture filter is needed. There is no installable release yet. See [release preparation](docs/RELEASE.md).
