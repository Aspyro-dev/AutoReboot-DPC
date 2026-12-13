#!/usr/bin/env python3
"""Generate a QR payload from the actual signed APK, never from a placeholder."""
import argparse
import base64
import hashlib
import json
from pathlib import Path
from urllib.parse import urlparse

COMPONENT = "com.example.autoreboot/.AutoRebootDeviceAdmin"
PREFIX = "android.app.extra.PROVISIONING_"


def payload(apk: bytes, url: str) -> dict:
    if not apk:
        raise ValueError("APK is empty")
    parsed = urlparse(url)
    if parsed.scheme != "https" or parsed.netloc != "github.com" or not parsed.path.startswith(
        "/Aspyro-dev/AutoReboot-DPC/releases/download/"
    ) or not parsed.path.endswith(".apk") or parsed.query or parsed.fragment:
        raise ValueError("Use the official versioned HTTPS release asset URL")
    if len(parsed.path.split("/")) != 7:
        raise ValueError("URL must contain a release tag and APK filename")
    digest = base64.urlsafe_b64encode(hashlib.sha256(apk).digest()).decode("ascii").rstrip("=")
    return {
        PREFIX + "DEVICE_ADMIN_COMPONENT_NAME": COMPONENT,
        PREFIX + "DEVICE_ADMIN_PACKAGE_DOWNLOAD_LOCATION": url,
        PREFIX + "DEVICE_ADMIN_PACKAGE_CHECKSUM": digest,
        PREFIX + "LEAVE_ALL_SYSTEM_APPS_ENABLED": True,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("url")
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    import qrcode
    from qrcode.image.pure import PyPNGImage
    args.output.mkdir(parents=True, exist_ok=True)
    data = args.apk.read_bytes()
    text = json.dumps(payload(data, args.url), separators=(",", ":"), ensure_ascii=True)
    (args.output / "AutoReboot-provisioning.json").write_text(text, encoding="utf-8")
    code = qrcode.QRCode(error_correction=qrcode.constants.ERROR_CORRECT_M, box_size=10, border=4)
    code.add_data(text)
    code.make(fit=True)
    code.make_image(image_factory=PyPNGImage).save(str(args.output / "AutoReboot-QR.png"))
    (args.output / "SHA256SUMS.txt").write_text(
        f"{hashlib.sha256(data).hexdigest()}  {args.apk.name}\n", encoding="ascii"
    )


if __name__ == "__main__":
    main()
