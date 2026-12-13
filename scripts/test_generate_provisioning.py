import base64
import hashlib
import unittest
from generate_provisioning import COMPONENT, PREFIX, payload

URL = "https://github.com/Aspyro-dev/AutoReboot-DPC/releases/download/v1.3/AutoReboot-v1.3.apk"


class PayloadTest(unittest.TestCase):
    def test_exact_apk_hash(self):
        data = b"example signed APK bytes"
        result = payload(data, URL)
        self.assertEqual(result[PREFIX + "DEVICE_ADMIN_COMPONENT_NAME"], COMPONENT)
        self.assertEqual(result[PREFIX + "DEVICE_ADMIN_PACKAGE_DOWNLOAD_LOCATION"], URL)
        checksum = result[PREFIX + "DEVICE_ADMIN_PACKAGE_CHECKSUM"]
        self.assertEqual(base64.urlsafe_b64decode(checksum + "="), hashlib.sha256(data).digest())
        self.assertNotEqual(checksum, payload(data + b"x", URL)[PREFIX + "DEVICE_ADMIN_PACKAGE_CHECKSUM"])
        self.assertTrue(result[PREFIX + "LEAVE_ALL_SYSTEM_APPS_ENABLED"])
        self.assertEqual(len(result), 4)

    def test_invalid_inputs(self):
        for url in (URL.replace("https:", "http:"), URL.replace("github.com", "example.org"),
                    URL.replace("/download/v1.3/", "/download/"), URL + "?foo=bar"):
            with self.subTest(url=url), self.assertRaises(ValueError):
                payload(b"apk", url)
        with self.assertRaises(ValueError):
            payload(b"", URL)


if __name__ == "__main__":
    unittest.main()
