#!/bin/sh
# One-time activation using the standard Android development provisioning path.
set -u
unset ANDROID_SERIAL
dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd) || exit 1
apk="$dir/AutoReboot.apk"
tools="$dir/.autoreboot-tools"
guide=https://github.com/Aspyro-dev/AutoReboot-DPC#troubleshooting
fail() { printf '\n%s\nSee %s\n' "$1" "$guide" >&2; exit 1; }
yes_prompt() { printf '%s' "$1"; IFS= read -r answer && [ "$answer" = YES ]; }
printf '%s\n' 'AutoReboot - Device Owner setup' \
  'Use only on a compatible phone you own and control. Back up first.' \
  'Device Owner may prevent normal uninstall. The default reboot interval is 10 hours.' \
  'This helper never removes accounts or resets a phone.'
if [ -x "$dir/platform-tools/adb" ]; then
  adb="$dir/platform-tools/adb"
elif [ -x "$tools/platform-tools/adb" ]; then
  adb="$tools/platform-tools/adb"
elif command -v adb >/dev/null 2>&1; then
  adb=$(command -v adb)
else
  case "$(uname -s)" in
    Darwin) platform=darwin ;;
    Linux) platform=linux ;;
    *) fail 'Unsupported host. Install Google Platform-Tools manually.' ;;
  esac
  command -v curl >/dev/null 2>&1 && command -v unzip >/dev/null 2>&1 ||
    fail 'Install curl and unzip, or install ADB using your OS package manager.'
  yes_prompt 'ADB not found. Type YES to download official Google Platform-Tools: ' || exit 0
  mkdir -p "$tools" || fail 'Cannot create local tools folder.'
  tmp=$(mktemp -d "$tools/download.XXXXXX") || fail 'Cannot create temporary folder.'
  trap 'rm -rf "$tmp"' 0
  trap 'exit 1' 1 2 15
  curl -fL --proto '=https' --proto-redir '=https' \
    "https://dl.google.com/android/repository/platform-tools-latest-$platform.zip" \
    -o "$tmp/platform-tools.zip" || fail 'Platform-Tools download failed.'
  unzip -q "$tmp/platform-tools.zip" -d "$tmp" || fail 'Could not extract Platform-Tools.'
  [ ! -e "$tools/platform-tools" ] || fail 'Existing local Platform-Tools are incomplete. Install ADB manually.'
  mv "$tmp/platform-tools" "$tools/platform-tools" || fail 'Could not save Platform-Tools.'
  adb="$tools/platform-tools/adb"
  [ -x "$adb" ] || fail 'ADB is not executable. Install Platform-Tools manually.'
fi
printf '\n%s\n' 'Unlock the phone, enable USB debugging, connect a data cable and approve the prompt.' \
  'Disconnect all other USB Android devices.'
"$adb" start-server || fail 'Could not start ADB.'
printf 'Press Enter once the phone is connected: '
IFS= read -r ignored || exit 0
[ "$("$adb" -d get-state)" = device ] || fail 'No single authorized USB device. Check the cable, prompt and USB permissions.'
printf 'Connected phone: '
"$adb" -d shell getprop ro.product.model || fail 'Could not read the phone model.'
if ! "$adb" -d shell pm path com.example.autoreboot | grep -q '^package:'; then
  [ -f "$apk" ] || fail 'AutoReboot is not installed. Get the official APK from https://github.com/Aspyro-dev/AutoReboot-DPC/releases/latest or save it beside this helper as AutoReboot.apk.'
  yes_prompt 'Type YES to install the trusted AutoReboot.apk next to this helper: ' || exit 0
  "$adb" -d install "$apk" || fail 'APK installation failed. Check Android output.'
  "$adb" -d shell pm path com.example.autoreboot | grep -q '^package:' || fail 'APK installation could not be verified.'
fi
printf '\n%s\n' 'Android will grant AutoReboot the powerful Device Owner role.' \
  'If the app already shows Device Owner: Granted, cancel now.'
yes_prompt 'Type YES to activate AutoReboot on the connected phone: ' || { echo 'Cancelled.'; exit 0; }
output=$("$adb" -d shell dpm set-device-owner com.example.autoreboot/.AutoRebootDeviceAdmin 2>&1)
status=$?
printf '%s\n' "$output"
[ "$status" -eq 0 ] || fail 'Android refused activation. Read the error above. Never reset without a verified backup.'
case "$output" in
  *Success:*) ;;
  *) fail 'Could not confirm enrollment. Check Device Owner in AutoReboot before trying again.' ;;
esac
printf '\n%s\n' 'Reopen AutoReboot and confirm Device Owner: Granted.' \
  'Set a PIN, pattern or password; confirm the dashboard says Ready.' \
  'Disconnect USB, disable debugging, revoke authorizations and restore temporary security settings.'
