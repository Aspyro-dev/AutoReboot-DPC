# AutoReboot DPC

AutoReboot asks Android to reboot a fully managed phone after a continuous secure lock. The default is **10 hours**. Unlocking cancels the countdown. The phone must be unlocked once after every boot before monitoring can start again.

<img src="docs/dashboard.png" width="270" alt="AutoReboot dashboard with a simulated Device Owner, ready to start a 10-hour lock timer" />

*Dashboard preview from a simulated Android 16 device.*

## Quick start — scan a QR code

AutoReboot must be enrolled as **Device Owner** during Android's initial setup. For an already configured phone, this supported QR method requires a **factory reset**, which erases the phone. For a new, unconfigured phone, no extra reset is necessary.

> **Before resetting anything:** open the [fixed v1.3 QR enrollment release](https://github.com/Aspyro-dev/AutoReboot-DPC/releases/tag/v1.3) on another phone, tablet or computer. Make sure a release actually contains **AutoReboot-QR.png** and its matching signed APK. Read its release notes, including any preview warnings. If there is no QR asset yet, stop. Do not reset your phone. Test on a spare device before using a daily driver.

[**Open the universal v1.3 QR code**](https://github.com/Aspyro-dev/AutoReboot-DPC/releases/download/v1.3/AutoReboot-QR.png) · [Matching APK](https://github.com/Aspyro-dev/AutoReboot-DPC/releases/download/v1.3/AutoReboot-v1.3.apk)

Everyone uses the same QR image. It is not device-specific and does not expire, as long as the original release APK stays publicly downloadable. No per-user enrollment server is involved.

### 1. Prepare

- Use an Android 9+ phone you own and control. QR enrollment must be supported by its initial setup wizard. No root, bootloader unlock, ADB, USB cable, Google Workspace domain or management server is required.
- Back up photos, files, messages, authenticator recovery codes and other important data. Verify that your backup is usable and that you know your Google/Samsung account credentials, including two-factor recovery methods. Device Owner enrollment does not bypass Factory Reset Protection (FRP), Knox enrollment, or other existing management.
- Charge the phone, have Wi-Fi available and keep the release's QR image open on a second screen. Do not use an ordinary QR scanner on an already configured phone. Do not download the APK to the phone being reset.
- Understand that Android will identify the phone as managed and may restrict uninstalling AutoReboot. Use only a personal, authorized phone, never a work/school-managed device.

### 2. Factory reset and scan

1. On a previously configured phone, use Android's normal Settings factory-reset flow after making and verifying the backup. On Samsung, search Settings for **Factory data reset** (usually under General management). A factory reset deletes local data. Do not reset if you cannot recover your accounts and data.
2. On the first **Welcome / Let's go** screen, tap the same blank area of the screen six times in quick succession, before proceeding with the ordinary setup.
3. When prompted, connect to Wi-Fi. On older Android versions the setup wizard may download its QR reader first.
4. Scan **AutoReboot-QR.png** from the official release on the second screen.
5. Review and accept Android's management disclosures. Android downloads the exact APK, verifies its SHA-256 checksum and installs it as Device Owner. The QR does not contain passwords or a management-server enrollment token. System apps are requested to remain enabled, though OEM behavior may vary.
6. Complete Android setup and restore your personal data and accounts where Android allows it. Open AutoReboot. Verify **Device Owner: Granted**. If it says Required, enrollment did not succeed.

### 3. Finish

- Configure a PIN, pattern or password and unlock the phone once. Open AutoReboot; it should report **Ready** once its admin service connects.
- Automatic reboot is enabled by default with a ten-hour secure-lock interval. Choose your preferred interval or pause it in the app.
- On a spare phone, save open work and test a short interval. Unlocking before expiry must cancel the countdown. Restore your preferred interval afterward.
- Version 1.3 is a fixed release, not an auto-updating app. Its one-time signing key is not retained. If a future version is made, it will need a separate release and QR code; users will need to back up, factory-reset and enroll again. Do not reset a working installation just to upgrade.

### Troubleshooting

| Problem | What to do |
| --- | --- |
| Six taps do not open the scanner | Return to the initial welcome screen, before ordinary setup; tap the same spot rapidly. Some OEM setup wizards do not support this method. Do not repeatedly reset an incompatible device. |
| Cannot download QR reader or APK | Use working Wi-Fi without a captive portal; confirm the official release and APK are accessible from another device. Older firmware may have network/TLS limitations. |
| Checksum error | Use the QR from the exact published release. Never mix QR images and APKs from different builds or bypass Android's verification. Android may require restarting enrollment. |
| Management or account verification screen | Read the disclosure and use your own verified credentials. AutoReboot cannot override existing management or FRP. |
| Device Owner required after setup | Normal APK installation is insufficient. Verify you used Android's initial-setup QR scanner. Do not reset again until the cause is understood. |
| Device Owner granted but monitor offline | Reopen the app; allow the admin service to connect. If necessary restart the phone, unlock once, and reopen the dashboard. |
| Want to stop using AutoReboot | Turn off Automatic reboot in the app. Android may prevent normal uninstall of a Device Owner; removing ownership may require a factory reset. Verify backups before doing so. |

See the [Android QR provisioning documentation](https://developers.google.com/android/work/play/emm-api/prov-devices#qr_code_method). Some Android builds also support ADB development provisioning, but that is not the supported end-user installation path.

## Requirements

- Android 9 or later and a PIN, pattern or password.
- Android must provision `com.example.autoreboot/.AutoRebootDeviceAdmin` as **Device Owner**. Installing an APK or activating an ordinary device administrator alone cannot grant this role.
- Existing installations signed with a different key cannot update to this fixed build. Test provisioning and reboot behavior on a spare device before using this on a daily driver.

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

## Release maintenance

The [QR release workflow](.github/workflows/qr-release.yml) builds and tests the fixed v1.3 app, signs it with a randomly generated, one-time release key, verifies the signature, generates the matching QR and checks its contents. The private key is discarded. No signing secrets or ongoing release automation are needed. The workflow never replaces a published APK or QR. See [release maintenance](docs/RELEASING.md). The release is marked prerelease until real-device enrollment is verified.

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
