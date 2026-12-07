# Source from zsh to use the Android SDK for this workspace.
export ANDROID_HOME=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}
typeset -U path PATH
if [[ -d $ANDROID_HOME/cmdline-tools/22.0/bin ]]; then
    path=("$ANDROID_HOME/cmdline-tools/22.0/bin" $path)
fi
if [[ -x $ANDROID_HOME/platform-tools/adb ]]; then
    path=("$ANDROID_HOME/platform-tools" $path)
fi
export PATH
