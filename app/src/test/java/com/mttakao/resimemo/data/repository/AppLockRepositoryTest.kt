package com.mttakao.resimemo.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mttakao.resimemo.data.preferences.AppLockPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class AppLockRepositoryTest {

    private lateinit var preferences: AppLockPreferences
    private lateinit var repository: AppLockRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("resimemo_app_lock", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        preferences = AppLockPreferences(context)
        repository = AppLockRepository(preferences)
    }

    @Test
    fun enableAppLock_storesHashedPin() {
        val result = repository.enableAppLock("1234", "1234")
        assertTrue(result is AppLockPinResult.Success)
        assertTrue(preferences.isAppLockEnabled())
        assertNotEquals("1234", preferences.getPinHash())
        assertFalse(preferences.getPinHash().isNullOrBlank())
        assertFalse(preferences.getPinSalt().isNullOrBlank())
    }

    @Test
    fun enableAppLock_rejectsMismatchedConfirmation() {
        val result = repository.enableAppLock("1234", "5678")
        assertEquals(AppLockPinResult.Error("PINが一致しません"), result)
        assertFalse(preferences.isAppLockEnabled())
    }

    @Test
    fun unlock_acceptsCorrectPin() {
        repository.enableAppLock("4321", "4321")
        repository.lock()
        assertTrue(repository.unlock("4321"))
        assertFalse(repository.shouldShowLockScreen())
    }

    @Test
    fun unlock_rejectsWrongPin() {
        repository.enableAppLock("4321", "4321")
        repository.lock()
        assertFalse(repository.unlock("9999"))
        assertTrue(repository.shouldShowLockScreen())
    }

    @Test
    fun disableAppLock_requiresCurrentPin() {
        repository.enableAppLock("1234", "1234")
        val wrong = repository.disableAppLock("0000")
        assertEquals(AppLockPinResult.Error("PINが違います"), wrong)
        assertTrue(preferences.isAppLockEnabled())

        val success = repository.disableAppLock("1234")
        assertTrue(success is AppLockPinResult.Success)
        assertFalse(preferences.isAppLockEnabled())
        assertTrue(preferences.getPinHash() == null)
    }

    @Test
    fun changePin_requiresCurrentPin() {
        repository.enableAppLock("1234", "1234")
        val wrong = repository.changePin("0000", "5678", "5678")
        assertEquals(AppLockPinResult.Error("現在のPINが違います"), wrong)

        val success = repository.changePin("1234", "5678", "5678")
        assertTrue(success is AppLockPinResult.Success)
        assertTrue(repository.verifyPin("5678"))
        assertFalse(repository.verifyPin("1234"))
    }

    @Test
    fun whenDisabled_doesNotShowLockScreen() {
        assertFalse(repository.shouldShowLockScreen())
    }

    @Test
    fun whenEnabled_startsLockedOnColdStart() {
        repository.enableAppLock("1234", "1234")
        val freshRepository = AppLockRepository(preferences)
        assertTrue(freshRepository.shouldShowLockScreen())
    }

    @Test
    fun backgroundResumeWithinTimeout_doesNotLockAgain() {
        repository.enableAppLock("1234", "1234")
        repository.onAppForegrounded()
        repository.unlock("1234")
        repository.onAppBackgrounded()
        repository.onAppForegrounded()
        assertFalse(repository.shouldShowLockScreen())
    }

    @Test
    fun backgroundResumeAfterTimeout_locksAgain() {
        preferences.setLockTimeoutSeconds(1)
        repository.enableAppLock("1234", "1234")
        repository.onAppForegrounded()
        repository.unlock("1234")
        repository.onAppBackgrounded()
        Thread.sleep(1_100)
        repository.onAppForegrounded()
        assertTrue(repository.shouldShowLockScreen())
    }
}
