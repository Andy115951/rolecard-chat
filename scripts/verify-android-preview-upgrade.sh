#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 2 || ! -f "$1" || ! -f "$2" ]]; then
    printf 'Usage: %s PREVIOUS_APK CANDIDATE_APK\n' "$0" >&2
    exit 2
fi

sdk_dir=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
build_tools="${ANDROID_BUILD_TOOLS:-$sdk_dir/build-tools/36.0.0}"
if [[ ! -x "$build_tools/apksigner" || ! -x "$build_tools/aapt" ]]; then
    printf 'Set ANDROID_HOME or ANDROID_BUILD_TOOLS to locate Android SDK Build Tools.\n' >&2
    exit 2
fi

preview_identity() {
    local apk=$1 label=$2 badging package code verification count certificate
    local package_pattern="^package: name='app\.nicecard\.tavern' versionCode='([1-9][0-9]{0,9})' versionName='[0-9]+\.[0-9]+\.[0-9]+-preview'( |$)"
    badging=$("$build_tools/aapt" dump badging "$apk") || return
    package=${badging%%$'\n'*}
    if [[ "$package" =~ $package_pattern && "$badging" != *application-debuggable* ]]; then
        code=${BASH_REMATCH[1]}
    else
        printf '%s must be a non-debuggable RoleCard Tavern preview APK.\n' "$label" >&2
        return 1
    fi

    verification=$("$build_tools/apksigner" verify --verbose --print-certs "$apk") || return
    count=$(sed -n 's/^Number of signers: //p' <<< "$verification")
    certificate=$(sed -n 's/^Signer #1 certificate SHA-256 digest: //p' <<< "$verification")
    if [[ "$count" != 1 || ! "$certificate" =~ ^[0-9a-fA-F]{64}$ ]]; then
        printf '%s must have a single verified Android preview signer.\n' "$label" >&2
        return 1
    fi
    printf '%s %s\n' "$code" "$certificate"
}

previous=$(preview_identity "$1" 'Previous APK')
candidate=$(preview_identity "$2" 'Candidate APK')
read -r previous_code previous_certificate <<< "$previous"
read -r candidate_code candidate_certificate <<< "$candidate"

if [[ "$previous_certificate" != "$candidate_certificate" ]]; then
    printf 'The candidate uses a different signing certificate from the previous preview.\n' >&2
    exit 1
fi
if (( candidate_code <= previous_code )); then
    printf 'The candidate versionCode %s must be greater than the previous versionCode %s.\n' \
        "$candidate_code" "$previous_code" >&2
    exit 1
fi
printf 'Android preview upgrade verified: versionCode %s to %s with the same signer.\n' "$previous_code" "$candidate_code"
