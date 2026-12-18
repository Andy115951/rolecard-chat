#!/usr/bin/env bash
set -euo pipefail

source_bundle=$1
destination=$2
profile=$3
profile_hash=$(printf '%s' "$profile" | /usr/bin/shasum -a 256)
identifier="app.nicecard.tavern.preview.${profile_hash:0:64}"
name="RoleCard Preview"

mkdir -p "$(dirname "$destination")"
staging=$(mktemp -d "$(dirname "$destination")/.local-preview.XXXXXX")
trap 'rm -rf -- "$staging"' EXIT
bundle="$staging/$name.app"
/usr/bin/ditto "$source_bundle" "$bundle"

plist="$bundle/Contents/Info.plist"
/usr/bin/plutil -replace CFBundleIdentifier -string "$identifier" "$plist"
/usr/bin/plutil -replace CFBundleName -string "$name" "$plist"
app_dir="$bundle/Contents/app"
printf '%s' "$profile" > "$app_dir/rolecard-local-preview-path"
config="$app_dir/RoleCard Tavern.cfg"
/usr/bin/awk '
    /^java-options=-Xdock:name=/ { next }
    { print }
    /^\[JavaOptions\]$/ {
        print "java-options=-Xdock:name=RoleCard Preview"
        print "java-options=-Drolecard.localPreviewFile=$APPDIR/rolecard-local-preview-path"
        configured = 1
    }
    END { if (!configured) exit 1 }
' "$config" > "$staging/launcher.cfg"
mv "$staging/launcher.cfg" "$config"
/usr/bin/codesign --force --sign - "$bundle"
/usr/bin/codesign --verify --strict "$bundle"

if [[ -e "$destination" || -L "$destination" ]]; then
    existing_identifier=$(/usr/bin/plutil -extract CFBundleIdentifier raw "$destination/Contents/Info.plist")
    if [[ "$existing_identifier" != app.nicecard.tavern.preview.* ]]; then
        printf 'The local preview destination already contains a different app.\n' >&2
        exit 1
    fi
    rm -rf -- "$destination"
fi
mv "$bundle" "$destination"
