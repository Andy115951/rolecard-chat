#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 3 || ! -f "$1" || ! -f "$2" || -z "$3" ]]; then
    printf 'Usage: %s UNSIGNED_APK KEYSTORE KEY_ALIAS\n' "$0" >&2
    exit 2
fi

unsigned_apk=$1
keystore=$2
key_alias=$3

project_dir=$(cd "$(dirname "$0")/.." && pwd)
sdk_dir=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
build_tools="${ANDROID_BUILD_TOOLS:-$sdk_dir/build-tools/36.0.0}"
if [[ ! -x "$build_tools/apksigner" || ! -x "$build_tools/aapt" ]]; then
    printf 'Set ANDROID_HOME or ANDROID_BUILD_TOOLS to locate Android SDK Build Tools.\n' >&2
    exit 2
fi

expected_certificate=${NICECARD_ANDROID_PREVIEW_CERT_SHA256:-}
expected_certificate=$(tr -d ':' <<< "$expected_certificate" | tr '[:upper:]' '[:lower:]')
if [[ -n "$expected_certificate" && ! "$expected_certificate" =~ ^[0-9a-f]{64}$ ]]; then
    printf 'Expected a 64-digit SHA-256 certificate fingerprint.\n' >&2
    exit 2
fi

badging=$("$build_tools/aapt" dump badging "$unsigned_apk")
version=$(sed -n "s/^package: name='app\.nicecard\.tavern'.*versionName='\([0-9][0-9.]*-preview\)'.*/\1/p" <<< "$badging")
if [[ ! "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+-preview$ || "$badging" == *application-debuggable* ]]; then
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
verification=$("$build_tools/apksigner" verify --verbose --print-certs "$staging/$apk_name")
if [[ -n "$expected_certificate" ]]; then
    count=$(sed -n 's/^Number of signers: //p' <<< "$verification")
    certificate=$(sed -n 's/^Signer #1 certificate SHA-256 digest: //p' <<< "$verification")
    if [[ "$count" != 1 || "$certificate" != "$expected_certificate" ]]; then
        printf 'The APK signer does not match the configured Android preview certificate.\n' >&2
        exit 1
    fi
fi
(cd "$staging" && shasum -a 256 "$apk_name" > "$apk_name.sha256")
mv -f "$staging/$apk_name" "$staging/$apk_name.sha256" "$out_dir"
printf '%s\n' "$out_dir/$apk_name" "$out_dir/$apk_name.sha256"
