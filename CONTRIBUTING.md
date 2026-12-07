# Contributing to Drowse

## Before opening a pull request

1. Follow the [local setup](README.md#build-locally) and run `make check` from the repository root. Drowse is in `app/`; the toolchain fixture is in `tools/android-smoke/`.
2. Describe what changed and list the checks you ran. For behavior tested on a phone, include the device and Android version.
3. Keep machine-specific SDK paths in your local `.env` or `local.properties`. Commit source, build configuration, and the Gradle Wrapper files. Keep generated APKs, build reports, and signing keys local.

## Android toolchain changes

Android plugin and library versions are pinned in [`gradle/libs.versions.toml`](gradle/libs.versions.toml). The [setup script](tools/setup-android.sh) and [wrapper properties](gradle/wrapper/gradle-wrapper.properties) hold the SDK and Gradle pins and their checksums. Update the corresponding pins together when changing toolchain versions, and verify the checksums against the publisher's release files.

Use `make benchmark` when evaluating build performance changes. Record whether the dependency cache was warm and include the clean and one-file build timings and peak memory.
