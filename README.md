# Gloed

Gloed is a planned native Android remote for Home Assistant lights. Open it, tap a lamp or drag a dimmer, and see changes made by others in the same room.

**Planning stage.** There is no app or APK yet. Start with [the Android scaffold](https://github.com/midasvo/gloed/issues/1) or read the [delivery plan](docs/PLAN.md).

## The first screen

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

[Household beta](https://github.com/midasvo/gloed/milestone/1) · [Quick access](https://github.com/midasvo/gloed/milestone/2) · [Contributor instructions](AGENTS.md) · [Beta checklist](docs/BETA.md)

Use synthetic device names and data in screenshots, tests and issues. Keep server addresses, tokens and personal details out of Git.
