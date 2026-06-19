package com.mttakao.resimemo.data.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.mttakao.resimemo.domain.security.AppLockConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppLockPreferences(context: Context) {

    private val prefs: SharedPreferences = createPreferences(context.applicationContext)
    private val _isEnabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, false))

    val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    fun isAppLockEnabled(): Boolean = _isEnabled.value

    fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _isEnabled.value = enabled
    }

    fun getPinSalt(): String? = prefs.getString(KEY_PIN_SALT, null)

    fun getPinHash(): String? = prefs.getString(KEY_PIN_HASH, null)

    fun savePinCredential(salt: String, hash: String) {
        prefs.edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .apply()
    }

    fun clearPinCredential() {
        prefs.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .apply()
    }

    fun getLockTimeoutSeconds(): Int =
        prefs.getInt(KEY_LOCK_TIMEOUT_SECONDS, AppLockConfig.DEFAULT_LOCK_TIMEOUT_SECONDS)

    fun setLockTimeoutSeconds(seconds: Int) {
        prefs.edit().putInt(KEY_LOCK_TIMEOUT_SECONDS, seconds).apply()
    }

    internal companion object {
        private const val PREFS_NAME = "resimemo_app_lock"
        private const val KEY_ENABLED = "app_lock_enabled"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_LOCK_TIMEOUT_SECONDS = "lock_timeout_seconds"

        fun createPreferences(context: Context): SharedPreferences =
            runCatching {
                val masterKey = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                EncryptedSharedPreferences.create(
                    context,
                    PREFS_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            }.getOrElse {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            }
    }
}
