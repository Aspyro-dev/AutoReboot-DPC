# Publishing a QR enrollment release

A Device Owner app needs a persistent signing identity. The key must remain under the maintainer's control and must be backed up securely. Do not use Android's generated debug keystore for public QR enrollment, and do not commit a private signing key, password or base64-encoded keystore to the repository.

## One-time signing setup

If you have the original signing key used for existing enrolled devices, use it. If you cannot recover that key, a new key can sign fresh enrollments, but cannot update installations signed with the old one. Existing owners should not reset merely to upgrade.

If you do not already have a release key, on a trusted computer with a JDK, create one:

```sh
keytool -genkeypair -v -keystore autoreboot-release.p12 -storetype PKCS12 -alias autoreboot -keyalg RSA -keysize 3072 -validity 10000
```

Choose a strong password when prompted and securely back up the private keystore. In GitHub, open repository Settings > Secrets and variables > Actions > New repository secret. Add these four **secrets**, not variables:

| Secret | Value |
| --- | --- |
| AUTOREBOOT_KEYSTORE_B64 | Base64 encoding of the keystore file |
| AUTOREBOOT_KEYSTORE_PASSWORD | Keystore password |
| AUTOREBOOT_KEY_ALIAS | Existing signing alias, or autoreboot for the new key above |
| AUTOREBOOT_KEY_PASSWORD | Private key password (normally same as store password for PKCS12) |

On Linux/macOS, if you have the GitHub CLI installed and authenticated, send the encoded file directly to the repository secret without printing it:

```sh
base64 < autoreboot-release.p12 | tr -d '\n' | gh secret set AUTOREBOOT_KEYSTORE_B64 --repo Aspyro-dev/AutoReboot-DPC
gh secret set AUTOREBOOT_KEYSTORE_PASSWORD --repo Aspyro-dev/AutoReboot-DPC
gh secret set AUTOREBOOT_KEY_ALIAS --repo Aspyro-dev/AutoReboot-DPC
gh secret set AUTOREBOOT_KEY_PASSWORD --repo Aspyro-dev/AutoReboot-DPC
```

The last three commands prompt for values. Never send these secrets in chat. Restrict write access to this repository because workflows on main can access signing secrets. If a signing key is compromised, stop publishing.

## Build and publish

1. Confirm the application ID stays the same and increase both versionCode and versionName in app/build.gradle.kts for each new release.
2. Open Actions > Build and publish QR enrollment release > Run workflow on main. It also runs on relevant pushes to main.
3. The workflow runs unit tests and lint, assembles the unsigned release, signs it with the configured key, verifies the APK signature, generates a QR code from the exact signed APK bytes, decodes the QR to check its content, checks the APK digest, and publishes the assets together as a prerelease.
4. Before a factory reset, check the release is public and the APK link downloads anonymously. Check the downloaded APK hash matches SHA256SUMS.txt. Never replace a release APK in place; a QR code references its exact checksum. Bump the version and create a new release instead.
5. Test a new enrollment on spare Android 9 and current Android/Samsung phones, verify Device Owner and that system apps remain available, test the timer, and only then promote the prerelease if appropriate.

Without the four signing secrets, the workflow runs build checks but deliberately skips publishing. If no QR image appears in Releases, **do not factory reset a phone**.

## Local QR generation (maintainer only)

If you already have the correctly signed release APK and know its permanent public release URL, use Python 3:

```sh
python3 -m venv .venv
. .venv/bin/activate
pip install 'qrcode==8.2' 'pypng==0.20220715.0'
python3 scripts/generate_provisioning.py dist/AutoReboot-v1.3.apk https://github.com/Aspyro-dev/AutoReboot-DPC/releases/download/v1.3/AutoReboot-v1.3.apk dist
(cd dist && sha256sum -c SHA256SUMS.txt)
```

Never use a dummy QR or a checksum copied from another build. Publish the exact APK, JSON and PNG together.
