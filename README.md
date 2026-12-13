# AutoReboot DPC

AutoReboot asks Android to reboot a fully managed phone after a continuous secure lock. The default is **10 hours**. Unlocking cancels the countdown. The phone must be unlocked once after every boot before monitoring can start again.

<img src="docs/dashboard.png" width="270" alt="AutoReboot dashboard with a simulated Device Owner, ready to start a 10-hour lock timer" />

*Dashboard preview from a simulated Android 16 device.*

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
