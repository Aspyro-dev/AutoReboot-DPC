package com.example.autoreboot

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.os.Build
import android.os.Bundle

class ProvisioningActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (intent.action) {
                DevicePolicyManager.ACTION_GET_PROVISIONING_MODE -> {
                    val mode = DevicePolicyManager.PROVISIONING_MODE_FULLY_MANAGED_DEVICE
                    val allowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        intent.getIntegerArrayListExtra(
                            DevicePolicyManager.EXTRA_PROVISIONING_ALLOWED_PROVISIONING_MODES,
                        )
                    } else null
                    // A work profile cannot perform device-wide reboots.
                    if (allowed == null || mode in allowed) {
                        setResult(RESULT_OK, Intent().putExtra(DevicePolicyManager.EXTRA_PROVISIONING_MODE, mode))
                    }
                }
                DevicePolicyManager.ACTION_ADMIN_POLICY_COMPLIANCE -> setResult(RESULT_OK)
            }
        }
        finish()
    }
}
