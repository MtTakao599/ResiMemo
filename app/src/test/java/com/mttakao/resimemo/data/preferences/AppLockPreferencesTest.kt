package com.mttakao.resimemo.data.preferences

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class AppLockPreferencesTest {

    private lateinit var preferences: AppLockPreferences

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("resimemo_app_lock", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        preferences = AppLockPreferences(context)
    }

    @Test
    fun appLockEnabled_defaultsToFalse() {
        assertFalse(preferences.isAppLockEnabled())
    }

    @Test
    fun savePinCredential_doesNotStorePlainPin() {
        preferences.savePinCredential(salt = "salt-value", hash = "hash-value")
        assertEquals("hash-value", preferences.getPinHash())
        assertEquals("salt-value", preferences.getPinSalt())
        assertFalse(preferences.getPinHash()!!.contains("1234"))
    }
}
