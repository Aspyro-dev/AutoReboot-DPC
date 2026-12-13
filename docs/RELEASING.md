# Fixed QR enrollment release

AutoReboot v1.3 is distributed as one immutable-by-convention APK and one universal QR code. The QR encodes the public, versioned APK URL and its exact SHA-256 checksum, not a device identifier or enrollment token.

## Build and publish

The workflow uses a randomly generated RSA release signing key in a private temporary directory. It signs and verifies the APK, destroys the private key, and never uploads or caches it. No repository secrets or debug signing key are needed.

1. Open Actions > Build and publish QR enrollment release > Run workflow on main. The workflow also runs when its own definition changes.
2. It runs Python payload tests, Android unit tests and lint, assembles the release and instrumentation APKs, signs the release, decodes the generated QR to check its content and verifies the SHA-256 checksum.
3. It creates a draft v1.3 release, uploads the APK, PNG, JSON and checksum, then publishes them together as a prerelease. It refuses to overwrite an existing v1.3 release.
4. Verify the release and APK download work anonymously. Compare the downloaded APK hash to SHA256SUMS.txt.
5. On spare Android 9 and current Android/Samsung phones, verify QR enrollment, Device Owner, system apps, and actual timer/reboot behavior. Promote the prerelease only after appropriate physical-device checks.

The app does not receive automatic updates. Android requires the original signing identity for an in-place update; because the private key is discarded, even the maintainer cannot sign a compatible update. An eventual new version requires a new key, versioned APK, QR, and fresh enrollment (normally a factory reset). This is an intentional tradeoff for this fixed release. If ongoing security maintenance becomes necessary, plan a new release with a securely retained signing key.

Do not modify, replace or delete published v1.3 assets if you want the original QR code to remain usable. Avoid resetting any phone unless the official APK and QR are available and backups/recovery credentials have been verified.
