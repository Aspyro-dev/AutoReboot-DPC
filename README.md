# AutoReboot DPC

AutoReboot asks Android to reboot a fully managed phone after a continuous secure lock. The default is **10 hours**. Unlocking cancels the countdown. The phone must be unlocked once after every boot before monitoring can start again.

<img src="docs/dashboard.png" width="270" alt="AutoReboot dashboard with a simulated Device Owner, ready to start a 10-hour lock timer" />

*Dashboard preview from a simulated Android 16 device.*

## Quick start

**An APK alone cannot enable automatic reboot.** Android requires AutoReboot to be registered as the phone's Device Owner, a powerful, device-wide management role. This is a one-time setup on a compatible phone you own and control. No root, bootloader unlock, Android Studio or paid software is needed.

### 1. Get the app and setup helper

- [Download the APK from Releases](https://github.com/Aspyro-dev/AutoReboot-DPC/releases/latest). Open it on your phone and allow installation from the trusted browser/file manager if Android asks. Open AutoReboot: it should say **Setup required**.
- On a trusted computer, [download the setup files (ZIP)](https://github.com/Aspyro-dev/AutoReboot-DPC/archive/refs/heads/main.zip) and extract them.
- Use Android 9 or newer. Back up important files and verify account recovery credentials before changing device settings. Android's ADB development provisioning normally requires no accounts, other users or work profiles. On some devices, a factory reset is required; do not reset just to try this app unless you have a verified backup and understand the consequences. Do not enroll a corporate/school-managed or shared phone.

### 2. Prepare your phone

1. Search Android Settings for **Build number** and tap it seven times, then authenticate if requested. On Samsung, it is under Settings > About phone > Software information.
2. Open **Developer options** in Settings and turn on **USB debugging**.
3. Connect the unlocked phone to the computer with a USB data cable. Unplug other Android devices. Approve the USB debugging prompt only for your own trusted computer.

On Samsung, Auto Blocker may prevent both APK installation and USB debugging. If it blocks a trusted installation, temporarily turn it off in Settings > Security and privacy > Auto Blocker, then restore it after setup. Never weaken a work-managed device's policies.

### 3. Activate AutoReboot on the computer

| Computer | What to do |
| --- | --- |
| Windows | Open the extracted folder and double-click `setup-windows.cmd`. |
| macOS / Linux | Open a terminal in the extracted folder, run `sh setup-mac-linux.sh`. |

The helper finds ADB or offers to download Google's official Platform-Tools into a local folder (no system installation). It checks that one USB phone is connected and AutoReboot is installed, displays the phone model, and asks for explicit confirmation before requesting Device Owner. The helper does not remove accounts, wipe data, change passwords or modify other security settings.

If you prefer installing the APK through the helper, save the official APK beside the scripts under the name `AutoReboot.apk`. It will ask before installing it and will not replace an already installed copy.

<details>
<summary>Manual method (if you already use ADB)</summary>

Install the APK on the phone first. With [Google Platform-Tools](https://developer.android.com/tools/releases/platform-tools) available, run:

```sh
adb devices
adb -d shell dpm set-device-owner com.example.autoreboot/.AutoRebootDeviceAdmin
```

On Windows PowerShell, use `./adb.exe` if ADB is in the current folder rather than on PATH. On macOS/Linux use `./adb` in that case. The `-d` flag selects the single connected USB device, not an emulator or Wi-Fi device. Android must print a success message. If it refuses, read the troubleshooting section instead of forcing enrollment.

</details>

### 4. Finish on your phone

- Reopen AutoReboot. The device status should say **Device Owner: Granted**. If it does not, enrollment was not successful.
- Set a PIN, pattern or password in Android settings if one is missing. Return to the app and look for **Ready** (or allow a moment for the admin service to connect).
- Automatic reboot is enabled by default with a ten-hour secure-lock interval. Choose your preferred interval or switch automatic reboot off until you are ready.
- On a spare test phone, save open work and try a short interval. Unlocking before the interval expires must cancel the countdown. Restore your preferred interval afterward.
- Disconnect USB, disable USB debugging and revoke debugging authorizations in Developer options. Re-enable any temporary sideloading/Auto Blocker protections. ADB is not required for normal operation.

### Troubleshooting

| What you see | What to do |
| --- | --- |
| No device, unauthorized or offline | Use a data cable, unlock the phone, enable USB debugging and accept the RSA prompt. Try another USB port; Windows may need the manufacturer's USB driver. On Linux, configure your distribution's ADB USB permissions rather than running the helper as root. |
| More than one device | Disconnect other USB Android devices and run the helper again. |
| Accounts already exist | Back up first. Android may refuse enrollment while Google, Samsung or other accounts are present. Remove accounts only if you own the phone, understand the local data impact and know how to restore them. Android may allow adding them back after successful provisioning. |
| Existing owner, work profile or extra users | Android allows only one Device Owner. Do not attempt to override an existing management policy. Use an eligible spare phone instead. |
| Device is already provisioned / setup not allowed | Some Android builds do not permit ADB enrollment after normal setup. A reset may be necessary for a fresh enrollment, but is destructive. Back up and verify recovery first; skip account sign-in during initial setup. If ADB enrollment is still refused, this method is unsupported on that device. |
| APK not installed / signature mismatch | Install the official APK. For updates, use the same signing certificate and package. Do not uninstall a Device Owner app to resolve a signature mismatch. |
| Device Owner granted but monitor offline | Reopen the app and allow the admin service to connect. If necessary restart the phone, unlock once, and reopen the dashboard. |
| Want to stop using AutoReboot | Turn off Automatic reboot in the app. Device Owner is not ordinary device-admin access: Android may prevent uninstalling it. A factory reset may be required to remove ownership; verify backups first. Never reset a managed device without its owner's authorization. |

For a fresh enrollment, follow Google's [fully managed device development guide](https://developer.android.com/work/guide.html#provision_a_fully_managed_device). Android's security rules vary by device; neither the helper nor the APK can bypass them.

## Requirements

- Android 9 or later and a PIN, pattern or password.
- Android must provision `com.example.autoreboot/.AutoRebootDeviceAdmin` as **Device Owner**. Installing an APK or activating an ordinary device administrator alone cannot grant this role.
- For an existing installation, use the same application ID and signing key. Keep your key private. Test provisioning and reboot behavior on a spare device before using this on a daily driver.

The dashboard shows the Device Owner, screen lock and service states. Choose **Lock duration** to set an interval from 1 minute to 24 hours. Short intervals are useful for testing. Turning off **Automatic reboot** cancels all pending work.

## How timing works

1. On screen-off the service checks the secure keyguard. During a lock delay it checks again after 0.5, 2, 5 and 10 seconds while awake. A wakeup alarm starts at 15 seconds and backs off to at most one check every five minutes while the screen stays off.
2. Only a confirmed lock starts the full interval. Waking the display without authenticating keeps the original deadline. Elapsed time includes sleep and is independent of changes to the clock or time zone.
3. At expiry the receiver verifies the alarm identity, deadline, current settings, Device Owner, first unlock and keyguard. It retires the alarm before requesting a reboot. Recent activity records the request or error. A request does not prove that the device restarted.

Android may delay wakeups during idle or when only inexact alarms are available. The selected interval is a minimum from lock confirmation. If the monitoring service or process restarts, a still-locked phone starts a fresh interval because an unlock may have been missed. Android can also decline a reboot during a call. A failed request is recorded without an automatic retry loop.

Settings and up to 25 recent events stay in private device-protected preferences, excluded from backup and transfer. Upgrading keeps the enabled setting and supported duration. Old deadlines are discarded.

## Review and regression coverage

| Risk | Safeguard | Test suite |
| --- | --- | --- |
| A slow lock or sleeping CPU misses the original 500 ms check | Short retries and a wakeup alarm wait for a secure lock | LockTimerTest, MonitorTest |
| An unlock, restart or old alarm causes an unexpected reboot | Per-alarm identity, a live monitoring session and fresh eligibility checks | LockTimerTest, MonitorTest |
| Wall-clock changes move the deadline | Elapsed-realtime wakeup alarms | MonitorTest |
| Android denies an alarm or reboot | Inexact fallback, visible errors and no active timer after failure | LockTimerTest, MonitorTest |
| A caller requests an unsupported management mode | System permission on provisioning and a check of the allowed modes | ProvisioningTest |
| A setting changes without the dashboard updating | Observable state, lifecycle-aware collection and saved preferences | DashboardTest |

## Build and test

Use JDK 25, Android SDK Platform 37.0 and Build Tools 37.0.0. The Gradle wrapper pins the build version. On Windows use `gradlew.bat`.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
```

The JVM suite exercises timer logic, Android service and alarm integration, provisioning and Compose interactions. Robolectric uses simulated Android services. No host test reboots a real phone. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

For the on-device UI smoke test, connect a dedicated test device and run `./gradlew :app:connectedDebugAndroidTest`. This opens and dismisses controls without changing the configured duration.

### Manual device checks

- On a provisioned test phone, save open work and select one minute. Set a screen-lock delay longer than 500 ms. Turn off the display and unlock during the delay. Confirm there is no reboot.
- Lock again and leave the phone untouched. Check that the reboot occurs only after the secure lock and full interval. After restart leave it locked for another interval to check the first-unlock gate.
- Unlock once, then lock and authenticate before expiry. Check **Recent activity** for cancellation. Repeat with the display briefly awakened without unlocking and check that the countdown continues.
- Repeat on battery with the normal 10-hour interval to check manufacturer idle behavior. Restore your preferred duration afterward.
