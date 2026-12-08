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

unsigned_apk="$project_dir/app/build/outputs/apk/release/app-release-unsigned.apk"
badging=$("$build_tools/aapt" dump badging "$unsigned_apk")
version=$(sed -n "s/^package: name='app\.nicecard\.tavern'.*versionName='\([0-9][0-9.]*-preview\)'.*/\1/p" <<< "$badging")
if [[ -z "$version" || "$badging" == *application-debuggable* ]]; then
    printf 'Expected a non-debuggable RoleCard Tavern preview APK.\n' >&2
    exit 1
fi

out_dir="$project_dir/.local/builds"
mkdir -p "$out_dir"
staging=$(mktemp -d "$out_dir/.android-preview.XXXXXX")
trap 'rm -rf -- "$staging"' EXIT
apk_name="rolecard-tavern-android-$version.apk"

signing_args=(--ks "$keystore" --ks-key-alias "$key_alias")
if [[ -n "${NICECARD_ANDROID_KEYSTORE_PASSWORD:-}" ]]; then
    signing_args+=(--ks-pass env:NICECARD_ANDROID_KEYSTORE_PASSWORD)
fi
if [[ -n "${NICECARD_ANDROID_KEY_PASSWORD:-}" ]]; then
    signing_args+=(--key-pass env:NICECARD_ANDROID_KEY_PASSWORD)
fi

"$build_tools/apksigner" sign "${signing_args[@]}" --out "$staging/$apk_name" "$unsigned_apk"
"$build_tools/apksigner" verify --verbose "$staging/$apk_name"
(cd "$staging" && shasum -a 256 "$apk_name" > "$apk_name.sha256")
mv -f "$staging/$apk_name" "$staging/$apk_name.sha256" "$out_dir"
printf '%s\n' "$out_dir/$apk_name" "$out_dir/$apk_name.sha256"
