# Working on Gloed

Read [README.md](README.md), [the plan](docs/PLAN.md) and the issue before editing. Check the current tree. The first commit contains planning documents only.

## Workflow

- Work on one issue at a time. Use a short branch such as `codex/1-android-scaffold`, conventional commits and a draft PR linking the issue.
- Keep changes inside Gloed. Do not copy credentials, configuration or package identifiers from other projects.
- Document consequential decisions and update the README when setup or behaviour changes. Ask before choosing a permanent public application ID, publishing or adding paid services.

## Android

- Start with one app module. Keep Compose screens stateless, expose immutable UI state via StateFlow and handle actions in ViewModels.
- Separate Android UI, lighting rules and the Home Assistant client. Inject a fake client for previews and tests.
- Keep visible text in resources. Dutch is the initial UI language. Use English for code and project documentation.
- Use accessible labels, scalable text and at least 48 dp touch targets. Distinguish pending, offline and unknown states without colour alone.
- Keep entity IDs configurable. Clamp values per device and make preset targets explicit. Do not replay actions after reconnect.

## Privacy and tests

- Use synthetic fixtures by default. Never log credentials, authorization URLs, full state payloads or household identifiers. Keep TLS certificate validation enabled.
- Do not toggle real devices, send notifications or edit server settings as part of routine testing. Live tests require explicit consent for the devices and actions.
- Add focused tests for changed logic and UI behaviour. Once the wrapper exists, run `./gradlew lintDebug testDebugUnitTest assembleDebug` (Windows: `.\gradlew.bat lintDebug testDebugUnitTest assembleDebug`).
- Before the scaffold exists, check Markdown links and run `git diff --check`. Report what ran and what could not run. Never claim an emulator or hardware check without performing it.
