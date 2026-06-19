package com.mttakao.resimemo.domain.security

/**
 * 将来の生体認証解除用フック。v0.8.4 では未実装。
 */
interface BiometricUnlockProvider {
    val isAvailable: Boolean
        get() = false

    fun authenticate(onSuccess: () -> Unit, onError: (String) -> Unit) = Unit
}

object NoOpBiometricUnlockProvider : BiometricUnlockProvider
