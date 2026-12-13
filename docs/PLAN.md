# Delivery plan

## 0.1 · Household beta

The beta is ready when two people can control their chosen lights independently, understand an offline lamp and return to a predictable lighting preset. Follow the [beta checklist](BETA.md).

### First vertical slice

1. Build a demo with a single dimmable light. Add CI as soon as the wrapper works.
2. Connect a test account. Read one light, issue an explicit command and observe the resulting state on a second device.
3. Add room selection and presets only after the control loop survives network loss.

### Backlog

| Issue | Needs |
| --- | --- |
| [#1 Bootstrap the Android app and a reproducible debug build](https://github.com/midasvo/gloed/issues/1) | None |
| [#2 Run lint, unit tests and debug assembly on pull requests](https://github.com/midasvo/gloed/issues/2) | #1 |
| [#3 Connect one Home Assistant server and support sign-out](https://github.com/midasvo/gloed/issues/3) | #1 |
| [#4 Synchronize live light state and recover from network loss](https://github.com/midasvo/gloed/issues/4) | #3 |
| [#5 Select lights and arrange rooms on this phone](https://github.com/midasvo/gloed/issues/5) | #4 |
| [#6 Build the one-handed lighting screen and dimmer](https://github.com/midasvo/gloed/issues/6) | #4, #5 |
| [#7 Add warm presets, full brightness and confirmed all-off](https://github.com/midasvo/gloed/issues/7) | #6 |
| [#8 Validate a two-phone household beta and publish build notes](https://github.com/midasvo/gloed/issues/8) | #2, #7 |
| [#9 Expose favourite lights through Android Device Controls](https://github.com/midasvo/gloed/issues/9) | #8 |
| [#10 Add a configurable home-screen widget](https://github.com/midasvo/gloed/issues/10) | #8 |

## Technical plan

Compose screen → ViewModel → lighting repository → Home Assistant client. The demo and live clients implement the same contract. Keep per-account room preferences separate from observed device state.

Use browser sign-in and validate redirect ownership before shipping. Prefer HTTPS. A local HTTP server is a compatibility decision for issue #3. Document its risks and avoid a global cleartext exception.

Subscribe before loading the initial snapshot and reconcile buffered events. On disconnection, mark state stale and retry with capped backoff and jitter. A successful service call acknowledges a request. Wait for state confirmation or time out visibly. Never persist pending commands.

## 0.2 · Quick access

After the beta, reuse the control layer for Android Device Controls and launcher widgets (#9 and #10). Test background limits and lock-screen behaviour independently.

## Later decisions

Choose the public application ID, supported Android versions, signing process and distribution channel before release. Multi-server support, remote access provisioning and direct Zigbee or MQTT pairing are outside the first two milestones.
