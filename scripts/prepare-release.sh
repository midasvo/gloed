#!/usr/bin/env bash
# Local preparation only. Never tags, uploads or creates keys.
set -euo pipefail
cd "$(dirname "$0")/.."
version=${1:?Usage: prepare-release.sh X.Y.Z}
[[ $version =~ ^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$ ]] || exit 2
: "${ANDROID_HOME:?}" "${GLOED_KEYSTORE:?}" "${GLOED_ALIAS:?}" "${GLOED_CERT_SHA256:?}"
[[ $(git branch --show-current) == main && -z $(git status --porcelain) ]] || {
    echo 'Start from a clean main branch.' >&2
    exit 1
}
tools="$ANDROID_HOME/build-tools/37.0.0"
out="app/build/outputs/apk/release"
apk="$out/gloed-v$version.apk"
./gradlew clean lintDebug testDebugUnitTest assembleRelease
input="$out/app-release-unsigned.apk"
package=$("$tools/aapt" dump badging "$input" | sed -n '1p')
[[ $package == "package: name='rocks.midas.gloed' "* && $package == *"versionName='$version'"* ]] || {
    echo 'Unexpected application ID or version.' >&2
    exit 1
}
echo "$package"
"$tools/apksigner" sign --ks "$GLOED_KEYSTORE" --ks-key-alias "$GLOED_ALIAS" --out "$apk" "$input"
details=$("$tools/apksigner" verify --verbose --print-certs "$apk")
fingerprint=$(sed -n 's/^Signer #1 certificate SHA-256 digest: //p' <<< "$details")
[[ $fingerprint == "$GLOED_CERT_SHA256" ]] || {
    echo 'Wrong signing certificate. Do not publish.' >&2
    exit 1
}
sha256sum "$apk"
