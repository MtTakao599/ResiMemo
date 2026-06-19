package com.mttakao.resimemo.domain.security

object PinValidator {

    private val completePinPattern = Regex("^[0-9]{${AppLockConfig.MIN_PIN_LENGTH},${AppLockConfig.MAX_PIN_LENGTH}}$")

    fun isComplete(pin: String): Boolean = completePinPattern.matches(pin)

    fun validateForSubmit(pin: String): String? {
        if (pin.isEmpty()) return "PINを入力してください"
        if (!pin.all { it.isDigit() }) return "PINは数字のみです"
        if (pin.length < AppLockConfig.MIN_PIN_LENGTH) return "PINは4桁以上です"
        if (pin.length > AppLockConfig.MAX_PIN_LENGTH) return "PINは6桁以内です"
        return null
    }

    fun canAcceptMoreDigits(current: String): Boolean =
        current.length < AppLockConfig.MAX_PIN_LENGTH && (current.isEmpty() || current.all { it.isDigit() })
}
