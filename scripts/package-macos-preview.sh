#!/usr/bin/env bash
set -euo pipefail

if [[ "$(uname -s)" != Darwin || "$(uname -m)" != arm64 ]]; then
    printf 'Build this preview on Apple silicon macOS with an ARM64 JDK 21.\n' >&2
    exit 2
fi

project_dir=$(cd "$(dirname "$0")/.." && pwd)
(
    cd "$project_dir"
    ./gradlew :desktop:test :desktop:packageDmg "$@"
)

build_dir="$project_dir/desktop/build/compose/binaries/main"
app_name="RoleCard Tavern"
plist="$build_dir/app/$app_name.app/Contents/Info.plist"
version=$(/usr/libexec/PlistBuddy -c 'Print :CFBundleShortVersionString' "$plist")
if [[ ! "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    printf 'Expected a three-part macOS bundle version.\n' >&2
    exit 1
fi

out_dir="$project_dir/.local/builds"
mkdir -p "$out_dir"
staging=$(mktemp -d "$out_dir/.macos-preview.XXXXXX")
staging_name=$(basename "$staging")
verified_dir="$out_dir/${staging_name#.}"
volume="$staging/volume"
attached=false
cleanup() {
    if [[ "$attached" == true ]] && ! hdiutil detach "$volume"; then
        printf 'The preview image is still mounted at %s.\n' "$volume" >&2
        return 1
    fi
    rm -rf -- "$staging"
}
trap cleanup EXIT

image="rolecard-tavern-macos-$version-arm64-preview.dmg"
cp "$build_dir/dmg/$app_name-$version.dmg" "$staging/$image"
hdiutil verify "$staging/$image"
mkdir "$volume"
hdiutil attach "$staging/$image" -readonly -nobrowse -noautoopen -mountpoint "$volume"
attached=true

app="$volume/$app_name.app"
plist="$app/Contents/Info.plist"
test "$(/usr/libexec/PlistBuddy -c 'Print :CFBundleIdentifier' "$plist")" = app.nicecard.tavern
test "$(/usr/libexec/PlistBuddy -c 'Print :CFBundleShortVersionString' "$plist")" = "$version"
codesign --verify --deep --strict "$app"
bundle_icon=$(/usr/libexec/PlistBuddy -c 'Print :CFBundleIconFile' "$plist")
if ! cmp -s "$project_dir/desktop/icons/rolecard-tavern.icns" "$app/Contents/Resources/$bundle_icon"; then
    printf 'The packaged application is missing the RoleCard Tavern icon.\n' >&2
    exit 1
fi
test "$(lipo -archs "$app/Contents/MacOS/$app_name")" = arm64
test "$(lipo -archs "$app/Contents/runtime/Contents/Home/lib/server/libjvm.dylib")" = arm64

hdiutil detach "$volume"
attached=false
rmdir "$volume"
(cd "$staging" && shasum -a 256 "$image" > "$image.sha256")
mv "$staging" "$verified_dir"
printf '%s\n' "$verified_dir/$image" "$verified_dir/$image.sha256"
