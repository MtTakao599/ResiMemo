package com.mttakao.resimemo.domain.security

object AppLockConfig {
    const val MIN_PIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 6
    const val BACKGROUND_LOCK_TIMEOUT_MS = 30_000L
    const val DEFAULT_LOCK_TIMEOUT_SECONDS = 30
}
