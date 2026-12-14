# Stable releases through Obtainium

Only publish when the maintainer explicitly decides to release. CI checks debug builds. No branch push, merge or tag publishes an APK. Manual betas have a separate application ID and key.

## Before the first release

- Complete the [household checks](TESTING.md). Record any untested scenarios in the release notes.
- Create a dedicated Android release key outside Git, back it up securely and independently record its public certificate SHA-256 fingerprint. Keep the same signing identity for updates.
- Use application ID `rocks.midas.gloed`. Debug builds have a different ID and their data will not migrate automatically.

Stable certificate SHA-256 (hex)

`fb782ce418637a88a5e195b61f56a60dd11cb3c5bb0620ff36778f92cdca02cb`

## Prepare locally

1. Set a stable X.Y.Z versionName and increase versionCode in `app/build.gradle.kts`. Compare with the last shipped APK. Merge the reviewed change first.
2. On Linux with Bash, JDK 21, SDK platform 37.1 and build tools 37.0.0, set `ANDROID_HOME`, `GLOED_KEYSTORE` (absolute file path), `GLOED_ALIAS` and `GLOED_CERT_SHA256` (lowercase hex without separators). Enter signing passwords only at the local prompt.
3. From clean main run `bash scripts/prepare-release.sh X.Y.Z`. Check the package, version code and checksum. The script builds one universal APK and verifies its signature. Discard output if any step fails.
4. Test a clean install and an in-place upgrade from the previous stable version, if one exists. Confirm settings survive. If correction is needed after publication, ship a higher version code.

## Publish manually

After approval, tag the exact tested commit as `vX.Y.Z`. Prepare a GitHub Release with release notes, SHA-256 checksum and only `app/build/outputs/apk/release/gloed-vX.Y.Z.apk`. Verify the attachment, leave prerelease unchecked and publish as latest. Never attach key files or debug artifacts.

On a test phone add [the repository](https://github.com/midasvo/gloed) in [Obtainium](https://wiki.obtainium.imranr.dev/sources/), keep prereleases disabled and check that the tag and APK are detected. Confirm an update on the next release.
