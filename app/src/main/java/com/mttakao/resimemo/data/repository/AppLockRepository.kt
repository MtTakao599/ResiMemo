package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.preferences.AppLockPreferences
import com.mttakao.resimemo.domain.security.AppLockConfig
import com.mttakao.resimemo.domain.security.PinHasher
import com.mttakao.resimemo.domain.security.PinValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class AppLockPinResult {
    data object Success : AppLockPinResult()
    data class Error(val message: String) : AppLockPinResult()
}

class AppLockRepository(
    private val preferences: AppLockPreferences
) {
    private val _isLocked = MutableStateFlow(preferences.isAppLockEnabled())
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    val isEnabled: StateFlow<Boolean> = preferences.isEnabled

    private var lastBackgroundAtMillis: Long? = null
    private var hasObservedForeground = false

    val lockTimeoutMillis: Long
        get() = preferences.getLockTimeoutSeconds() * 1000L

    fun shouldShowLockScreen(): Boolean =
        preferences.isAppLockEnabled() && _isLocked.value

    fun onAppBackgrounded() {
        if (!preferences.isAppLockEnabled()) return
        lastBackgroundAtMillis = System.currentTimeMillis()
    }

    fun onAppForegrounded() {
        if (!preferences.isAppLockEnabled()) {
            hasObservedForeground = true
            return
        }
        if (!hasObservedForeground) {
            hasObservedForeground = true
            return
        }
        val backgroundAt = lastBackgroundAtMillis ?: return
        if (System.currentTimeMillis() - backgroundAt >= lockTimeoutMillis) {
            lock()
        }
    }

    fun lock() {
        if (preferences.isAppLockEnabled()) {
            _isLocked.value = true
        }
    }

    fun unlock(pin: String): Boolean {
        if (!verifyPin(pin)) return false
        _isLocked.value = false
        lastBackgroundAtMillis = null
        return true
    }

    fun enableAppLock(pin: String, confirmPin: String): AppLockPinResult {
        PinValidator.validateForSubmit(pin)?.let { return AppLockPinResult.Error(it) }
        if (pin != confirmPin) return AppLockPinResult.Error("PINが一致しません")
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hash(pin, salt)
        preferences.savePinCredential(salt, hash)
        preferences.setAppLockEnabled(true)
        _isLocked.value = false
        return AppLockPinResult.Success
    }

    fun disableAppLock(currentPin: String): AppLockPinResult {
        if (!verifyPin(currentPin)) return AppLockPinResult.Error("PINが違います")
        preferences.setAppLockEnabled(false)
        preferences.clearPinCredential()
        _isLocked.value = false
        lastBackgroundAtMillis = null
        return AppLockPinResult.Success
    }

    fun changePin(currentPin: String, newPin: String, confirmPin: String): AppLockPinResult {
        if (!verifyPin(currentPin)) return AppLockPinResult.Error("現在のPINが違います")
        PinValidator.validateForSubmit(newPin)?.let { return AppLockPinResult.Error(it) }
        if (newPin != confirmPin) return AppLockPinResult.Error("PINが一致しません")
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hash(newPin, salt)
        preferences.savePinCredential(salt, hash)
        return AppLockPinResult.Success
    }

    fun verifyPin(pin: String): Boolean {
        val salt = preferences.getPinSalt() ?: return false
        val hash = preferences.getPinHash() ?: return false
        return PinValidator.validateForSubmit(pin) == null &&
            PinHasher.verify(pin, salt, hash)
    }

    fun hasPinConfigured(): Boolean =
        preferences.getPinSalt() != null && preferences.getPinHash() != null
}
