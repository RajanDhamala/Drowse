#!/usr/bin/env bash
set -euo pipefail

repo=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}
gradle_version=8.14.8
distribution_sha=94da89692fc3ca6d2d0ce6bb48548762ea0f1897ba444286f5c7f3759c7af651
wrapper_sha=ad16bca46cb71bb5887c546860d93992aeee35c1fdaf4a242b0a612375d937e0
sdk_tools_sha=4e4c464f145a7512b57d088ac6c278c03c9eea610886b35a5e0804e74eedf583
gradle_url=https://services.gradle.org/distributions/gradle-${gradle_version}-bin.zip
sdk_tools_url=https://dl.google.com/android/repository/commandlinetools-linux-15859902_latest.zip

stage=$(mktemp -d)
trap 'rm -rf -- "$stage"' EXIT

verify_sha() {
    if ! printf '%s  %s\n' "$1" "$2" | sha256sum --check --status; then
        printf 'SHA-256 mismatch for %s\n' "$2" >&2
        exit 1
    fi
}

fetch() {
    local url=$1 expected=$2 file=$3
    curl --fail --silent --show-error --location --proto '=https' --proto-redir '=https' \
        --connect-timeout 10 --output "$file" "$url"
    verify_sha "$expected" "$file"
}

wrapper_dir=$repo/gradle/wrapper
grep -Fxq "distributionUrl=https\\://services.gradle.org/distributions/gradle-${gradle_version}-bin.zip" "$wrapper_dir/gradle-wrapper.properties"
grep -Fxq "distributionSha256Sum=$distribution_sha" "$wrapper_dir/gradle-wrapper.properties"

sdk_tools=$sdk/cmdline-tools/22.0
if [[ ! -e $sdk_tools ]]; then
    fetch "$sdk_tools_url" "$sdk_tools_sha" "$stage/cmdline-tools.zip"
    unzip -q "$stage/cmdline-tools.zip" -d "$stage"
    grep -Eq '^Pkg\.Revision=22\.0[[:space:]]*$' "$stage/cmdline-tools/source.properties"
    mkdir -p -- "$sdk/cmdline-tools"
    mv -T --no-clobber -- "$stage/cmdline-tools" "$sdk_tools"
fi

sdkmanager=$sdk_tools/bin/sdkmanager
"$sdkmanager" --sdk_root="$sdk" --version

packages=()
[[ -f $sdk/platforms/android-36.1/android.jar ]] || packages+=('platforms;android-36.1')
[[ -x $sdk/build-tools/35.0.0/apksigner ]] || packages+=('build-tools;35.0.0')
if ((${#packages[@]})); then
    # Use a fresh repository config, then allow sdkmanager to prompt for package licenses.
    mkdir -- "$stage/android-user"
    if [[ ! -f $sdk/platforms/android-36.1/android.jar ]]; then
        ANDROID_USER_HOME="$stage/android-user" "$sdkmanager" --sdk_root="$sdk" --channel=0 --list > "$stage/packages"
        if ! grep -Eq '^[[:space:]]*platforms;android-36\.1[[:space:]]*\|[[:space:]]*1[[:space:]]*\|' "$stage/packages"; then
            printf '%s\n' 'The stable repository did not list Android API 36.1 revision 1.' >&2
            exit 1
        fi
    fi
    ANDROID_USER_HOME="$stage/android-user" "$sdkmanager" --sdk_root="$sdk" --channel=0 --install "${packages[@]}"
fi
grep -Eq '^Pkg\.Revision=1[[:space:]]*$' "$sdk/platforms/android-36.1/source.properties"
grep -Eq '^Pkg\.Revision=35\.0\.0[[:space:]]*$' "$sdk/build-tools/35.0.0/source.properties"
"$sdk/build-tools/35.0.0/aapt2" version

if [[ ! -x $repo/gradlew || ! -f $repo/gradlew.bat || ! -f $wrapper_dir/gradle-wrapper.jar ]]; then
    # Use the verified distribution to generate the launchers in an empty project.
    fetch "$gradle_url" "$distribution_sha" "$stage/gradle.zip"
    unzip -q "$stage/gradle.zip" -d "$stage"
    mkdir -- "$stage/wrapper-project"
    touch "$stage/wrapper-project/settings.gradle"
    "$stage/gradle-$gradle_version/bin/gradle" --offline --no-daemon \
        --gradle-user-home "$stage/gradle-home" --project-dir "$stage/wrapper-project" \
        wrapper --gradle-version "$gradle_version" --gradle-distribution-sha256-sum "$distribution_sha" --no-validate-url
    verify_sha "$wrapper_sha" "$stage/wrapper-project/gradle/wrapper/gradle-wrapper.jar"

    # Check all existing files before publishing any of the missing files.
    for file in gradlew gradlew.bat gradle/wrapper/gradle-wrapper.jar; do
        if [[ -e $repo/$file ]] && ! cmp -s "$repo/$file" "$stage/wrapper-project/$file"; then
            printf 'Existing wrapper file differs from the verified distribution: %s\n' "$repo/$file" >&2
            exit 1
        fi
    done
    for file in gradlew gradlew.bat gradle/wrapper/gradle-wrapper.jar; do
        cp -pn -- "$stage/wrapper-project/$file" "$repo/$file"
    done
fi
verify_sha "$wrapper_sha" "$wrapper_dir/gradle-wrapper.jar"
chmod u+x -- "$repo/gradlew"
"$repo/gradlew" --version
printf 'Android SDK installed at %s\n' "$sdk"
