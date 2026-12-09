#!/usr/bin/env bash
set -eo pipefail

if [[ $# -lt 2 || ! -f "$1" || -z "$2" ]]; then
    printf 'Usage: %s KEYSTORE KEY_ALIAS [GRADLE_OPTIONS...]\n' "$0" >&2
    exit 2
fi

keystore=$1
key_alias=$2
shift 2

project_dir=$(cd "$(dirname "$0")/.." && pwd)
sdk_dir=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
build_tools="${ANDROID_BUILD_TOOLS:-$sdk_dir/build-tools/36.0.0}"
if [[ ! -x "$build_tools/apksigner" || ! -x "$build_tools/aapt" ]]; then
    printf 'Set ANDROID_HOME or ANDROID_BUILD_TOOLS to locate Android SDK Build Tools.\n' >&2
    exit 2
fi

(
    unset NICECARD_ANDROID_KEYSTORE_PASSWORD NICECARD_ANDROID_KEY_PASSWORD
    cd "$project_dir"
    ./gradlew :app:testReleaseUnitTest :app:assembleRelease "$@"
)

exec bash "$project_dir/scripts/sign-android-preview.sh" \
    "$project_dir/app/build/outputs/apk/release/app-release-unsigned.apk" "$keystore" "$key_alias"
