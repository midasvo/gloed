# Gloed

A Dutch Android remote for the lights in your Home Assistant setup. Tap a lamp to switch it, or open its dimmer to change the brightness and warmth. Each phone gets its own layout.

[Download the latest APK](https://github.com/midasvo/gloed/releases/latest) · [Project page](https://midasvo.nl/gloed/) · [Why I built it](https://midasvo.nl/blog/gloed) · [Release notes](CHANGELOG.md)

<img src="docs/home.png" width="30%" alt="Home with four presets and the reading light on" /> <img src="docs/film.png" width="30%" alt="Film selected for two lights in one room" /> <img src="docs/quick-settings.png" width="30%" alt="Mood picker opened from Android Quick Settings" />

*Android emulator with simulated lights.*

## Install

Gloed runs on Android 8 or newer. Download the universal APK from the latest release. For updates through [Obtainium](https://github.com/ImranR98/Obtainium), add `https://github.com/midasvo/gloed` and leave prereleases off. No architecture filter is needed.

Coming from the beta? Install stable as a separate app (`rocks.midas.gloed`). In Obtainium remove the old tracking entry and add the repository again with prereleases off. Sign in again, set up favourites and replace any widgets before removing the beta. Stable requires HTTPS with an Android-trusted certificate, including on your home network.

## First evening

Try the demo lamp offline or tap **Home Assistant koppelen** to connect. Open **Lampen indelen** to give your lights familiar names. Put the ones you use every day at the top. Add the **Gloed** tile to Quick Settings to reach the four presets from anywhere.

## Connecting an account

Tap **Home Assistant koppelen**, enter the HTTPS origin of a trusted server (for example `https://ha.example.org:8123`) and sign in through your browser. Live updates run while Gloed is visible. Tap **Vernieuwen** for a manual refresh. Tap a tile to switch a light. Use its controls icon to open a sheet with brightness shortcuts and supported sliders. The home screen groups lights by status with All, On and Off filters. Narrow screens and larger font sizes use a compact list. Commands are sent on release and constrained to the device range. Sign out from **Home Assistant** in Gloed.

- The manual beta only allows HTTP after explicit consent for a canonical private IPv4 address (RFC 1918). Android cleartext is enabled in that build only. The client rejects redirects and never falls back from HTTPS. Credentials can be intercepted on HTTP. Local sessions are memory-only. Sign out before changing networks or closing the app. Switch servers by signing out first. Use a valid Android-trusted HTTPS endpoint. Do not expose a server on the public internet just to run this demo.
- The [Home Assistant authentication flow](https://developers.home-assistant.io/docs/auth_api/) uses state, PKCE S256 and a distinct callback scheme for each build. Home Assistant needs to reach the pinned public [client metadata](docs/client.html) on GitHub during initial authorization. No credentials are sent to GitHub.
- Pending authorization stays in memory for up to ten minutes. If Android kills the process, restart sign-in. Closing the sign-in dialog cancels the pending flow.
- For HTTPS only the server origin and refresh token are persisted, encrypted with a key in Android Keystore and excluded from backup. Access tokens stay in memory. Signing out clears local access first. If remote revocation fails, revoke the session in your Home Assistant profile.
- For development use the synthetic JVM tests. A real login requires a test account and a browser on the device.

## Light names

Gloed reads explicit light labels from Mushroom, or the only custom dashboard, otherwise Overview. It uses the first static card name per entity, skips templates and disambiguates duplicates. Other lights keep their Home Assistant names with underscores cleaned up. Dashboard access is optional and read-only. Labels are refreshed when the foreground connection opens, held in memory and never used as command targets.

## Presets

Tap Gezellig (45%, 2700 K), Film (15%, 2300 K), Helder (100%, coolest white) or Alles uit. Review the lights and confirm. Presets operate independently of the on/off filter. Hidden and unreachable lights are skipped. Basic lights receive explicit on or off commands. Colour temperature is limited to each supported range.

Film and Gezellig initially use matching static dashboard light targets when available, otherwise currently lit lamps. Helder initially selects all visible reachable lamps. Selections are saved per profile except for Alles uit, which always starts with visible lights currently on. No dashboard scripts run. A failed service request is reported by lamp name without retry. A successful response does not guarantee that the bulb physically changed.

## Android device controls

Pin lights under **Lampen indelen**, then add Gloed from Android device controls (Android 11+ on supported devices). The system hosts switches and dimmers. Unlocking is required by default. From Android 13 you may opt into locked operation in the account menu if your system permits it. Removing a favourite invalidates its control. Android may retain an unavailable tile until you remove it.

## Preset shortcuts

Add the **Gloed - Sfeer** widget or long-press the Gloed icon on a compatible launcher. Open Gloed once after updating to register shortcuts. Each shortcut opens the same selection and confirmation as the in-app button. Tap a group heading to select or clear all available lights in that group. Launching a shortcut never sends a command on its own.

## Quick Settings

Expand Quick Settings, edit the tiles and drag Gloed into the active area. Tap the sun to choose a preset, review its lights and confirm. The tile opens the chooser even when Gloed is already running. It never switches lights directly.

## Home screen widget

Long press the launcher, select Widgets and add Gloed. Pick one favourite per widget. Tap the name to open the app. On and Off issue explicit commands, never a toggle. The timestamp is the last observed state from the app or widget, with no background polling. Hidden or removed favourites must be selected again. HTTPS works across process restarts. LAN HTTP is only available while the in-memory session survives.

## Personal layout

Open the top right menu and choose **Lampen indelen** after connecting. Tap a light to override its name, set a group, pin it to favourites, move it to the front of its section or hide it. Hidden lights remain in the editor. Favourites appear once at the top. Home counts only visible lights. Preferences persist locally per server origin and user ID across sign-outs and are removed with app data. They never rename Home Assistant entities.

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

## Design choices

- Kotlin and Jetpack Compose, with a demo mode for development.
- One Home Assistant server per installation and an individual login per person.
- Home Assistant handles device protocols. The preview fetches the REST state list, filters lights in memory and sends explicit turn_on or turn_off requests. Live updates use the [WebSocket API](https://developers.home-assistant.io/docs/api/websocket/) while the app is visible.
- Local preferences, no separate Gloed account, no analytics.

## Project

[Household controls](https://github.com/midasvo/gloed/milestone/1) Â· [Quick access](https://github.com/midasvo/gloed/milestone/2) Â· [Contributor instructions](AGENTS.md) Â· [Test checklist](docs/TESTING.md)

Use synthetic device names and data in screenshots, tests and issues. Keep server addresses, tokens and personal details out of Git.
