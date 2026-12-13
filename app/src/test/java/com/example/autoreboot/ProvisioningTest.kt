package com.example.autoreboot

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProvisioningTest {
    private fun provision(mode: Int) = shadowOf(
        Robolectric.buildActivity(
            ProvisioningActivity::class.java,
            Intent(DevicePolicyManager.ACTION_GET_PROVISIONING_MODE).putIntegerArrayListExtra(
                DevicePolicyManager.EXTRA_PROVISIONING_ALLOWED_PROVISIONING_MODES,
                arrayListOf(mode),
            ),
        ).create().get(),
    )

    @Test fun refusesWorkProfileOnly() {
        val result = provision(DevicePolicyManager.PROVISIONING_MODE_MANAGED_PROFILE)
        assertEquals(Activity.RESULT_CANCELED, result.resultCode)
    }

    @Test fun acceptsFullyManagedDevice() {
        val mode = DevicePolicyManager.PROVISIONING_MODE_FULLY_MANAGED_DEVICE
        val result = provision(mode)
        assertEquals(Activity.RESULT_OK, result.resultCode)
        assertEquals(mode, result.resultIntent.getIntExtra(DevicePolicyManager.EXTRA_PROVISIONING_MODE, -1))
    }
}
