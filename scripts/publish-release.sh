#!/usr/bin/env bash
# Official releases: this macOS machine has the original signing key.
# No credentials or keystores may be uploaded; forks must use their own key.
set -euo pipefail
cd "$(dirname "$0")/.."
repo=Chinalelle/PocketLedger
expected_cert=b5c497a14cc5425bf25b638924e027f8e436a21b569f8f8db40fa0d4162672f5
version="$(sed -nE 's/^[[:space:]]*versionName = "([0-9]+\.[0-9]+\.[0-9]+)".*/\1/p' app/build.gradle.kts)"
[[ -n "$version" ]] || { echo "Bump versionName and versionCode first." >&2; exit 1; }
tag="v$version"
[[ "$(gh api user --jq .login)" == Chinalelle ]] || { echo "Wrong GitHub account" >&2; exit 1; }
[[ "$(git remote get-url origin)" =~ github.com[:/]Chinalelle/PocketLedger(\.git)?$ ]] || { echo "Wrong origin" >&2; exit 1; }
git diff --quiet && git diff --cached --quiet && [[ -z "$(git ls-files --others --exclude-standard)" ]] || { echo "Commit the source first." >&2; exit 1; }
commit="$(git rev-parse HEAD)"
[[ "$(git ls-remote origin refs/heads/main | awk '{print $1}')" == "$commit" ]] || { echo "Push reviewed source to main first." >&2; exit 1; }
if gh release view "$tag" --repo "$repo" >/dev/null 2>&1; then
  echo "Release already exists; do not overwrite published bytes." >&2
  exit 1
fi
export JAVA_HOME="${JAVA_HOME:-$HOME/.jdks/jbr-21/Contents/Home}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
./gradlew :app:testDebugUnitTest :app:assembleRelease --console=plain
signer="$(find "$ANDROID_HOME/build-tools" -name apksigner -type f | sort | tail -1)"
[[ -x "$signer" ]]
apk=app/build/outputs/apk/release/app-release.apk
actual="$("$signer" verify --print-certs "$apk" | sed -nE 's/^.*[Ss]igner.*certificate SHA-256 digest: ([0-9a-f]+)$/\1/p' | sort -u)"
[[ "$actual" == "$expected_cert" ]] || { echo "Signing certificate is not the official one. Refusing release." >&2; exit 1; }
out="releases/$tag"; mkdir -p "$out"
asset="PocketLedger-$tag.apk"
cp "$apk" "$out/$asset"
(cd "$out"; shasum -a 256 "$asset" > "$asset.sha256")
python3 - "$out" "$asset" "$repo" "$tag" <<'PYMANIFEST'
import hashlib, json, pathlib, sys
out, name, repo, tag = sys.argv[1:]
path = pathlib.Path(out)/name
digest = hashlib.sha256(path.read_bytes()).hexdigest()
data = {"tag_name": tag, "draft": False, "prerelease": False, "assets": [
    {"name":name, "state":"uploaded", "size":path.stat().st_size, "digest":"sha256:"+digest,
    "browser_download_url":f"https://github.com/{repo}/releases/download/{tag}/{name}"}
]}
(path.parent/"update.json").write_text(json.dumps(data,ensure_ascii=False,separators=(",",":"))+"\n")
PYMANIFEST
notes="${1:-}"
if [[ -n "$notes" ]]; then
  gh release create "$tag" "$out/$asset" "$out/$asset.sha256" "$out/update.json" --repo "$repo" --target "$commit" --title "小钱罐 $tag" --latest --notes "$notes"
else
  gh release create "$tag" "$out/$asset" "$out/$asset.sha256" "$out/update.json" --repo "$repo" --target "$commit" --title "小钱罐 $tag" --latest --generate-notes
fi
gh release view "$tag" --repo "$repo" --json url,tagName,isDraft,isPrerelease,assets
