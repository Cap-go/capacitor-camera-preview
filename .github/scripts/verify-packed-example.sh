#!/usr/bin/env bash
set -euo pipefail

platform="${1:-}"
case "$platform" in
  android | ios | web) ;;
  *)
    echo "Usage: $0 <android|ios|web>"
    exit 1
    ;;
esac

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
tmp_root="${RUNNER_TEMP:-$(mktemp -d)}"
pack_dir="$tmp_root/plugin-package"
test_app="$tmp_root/plugin-example-app"

cd "$repo_root"

bun run build

rm -rf "$pack_dir" "$test_app"
mkdir -p "$pack_dir" "$test_app"
bun pm pack --destination "$pack_dir" --quiet

shopt -s nullglob
packed_packages=("$pack_dir"/*.tgz)
shopt -u nullglob
if [ "${#packed_packages[@]}" -ne 1 ]; then
  echo "Expected exactly one package tarball, found ${#packed_packages[@]}"
  exit 1
fi

plugin_name="$(bun -e 'console.log(require("./package.json").name)')"
cp -R example-app/. "$test_app/"
cd "$test_app"
bun remove "$plugin_name"
bun add "${packed_packages[0]}"
bun run build

case "$platform" in
  android)
    rm -rf android
    bunx cap add android
    bunx cap sync android
    # Capacitor 9 / AGP 9: the throwaway app must not share the plugin's Android namespace (android.uniquePackageNames),
    # and the Capacitor 9 app template (release minifyEnabled true, no shrinkResources) makes AGP 9.4 lint crash
    # in its SARIF reporter on NotShrinkingResources. Fix both in the generated app before building it.
    app_gradle=android/app/build.gradle
    plugin_ns="$(grep -oE 'namespace[[:space:]]*=?[[:space:]]*"[^"]+"' "$repo_root/android/build.gradle" | head -1 | sed -E 's/.*"([^"]+)"/\1/' || true)"
    app_ns="$(grep -oE 'namespace[[:space:]]*=?[[:space:]]*"[^"]+"' "$app_gradle" | head -1 | sed -E 's/.*"([^"]+)"/\1/' || true)"
    if [ -n "$plugin_ns" ] && [ "$plugin_ns" = "$app_ns" ]; then
      bun -e '
        const fs = require("node:fs");
        const [appGradle, manifest, appNs] = process.argv.slice(1);
        const escaped = appNs.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
        fs.writeFileSync(appGradle, fs.readFileSync(appGradle, "utf8").replace(new RegExp(`namespace\\s*=?\\s*"${escaped}"`), `namespace = "${appNs}.example"`));
        fs.writeFileSync(manifest, fs.readFileSync(manifest, "utf8").replace(/android:name="\.MainActivity"/, `android:name="${appNs}.MainActivity"`));
      ' "$app_gradle" android/app/src/main/AndroidManifest.xml "$app_ns"
    fi
    if grep -qE 'minifyEnabled[[:space:]]*=?[[:space:]]*true' "$app_gradle" && ! grep -q 'shrinkResources' "$app_gradle"; then
      bun -e '
        const fs = require("node:fs");
        const appGradle = process.argv[1];
        fs.writeFileSync(appGradle, fs.readFileSync(appGradle, "utf8").replace(/^([ \t]*)(minifyEnabled\s*=?\s*true)$/m, "$1$2\n$1shrinkResources true"));
      ' "$app_gradle"
    fi
    cd android
    ./gradlew build test
    ;;
  ios)
    rm -rf ios
    bunx cap add ios
    bunx cap sync ios
    xcodebuild \
      -project ios/App/App.xcodeproj \
      -scheme App \
      -destination generic/platform=iOS \
      -clonedSourcePackagesDirPath "$tmp_root/plugin-example-swiftpm" \
      -derivedDataPath "$tmp_root/plugin-example-derived-data" \
      CODE_SIGNING_ALLOWED=NO
    ;;
  web)
    ;;
esac
