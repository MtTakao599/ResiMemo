package com.mttakao.resimemo.ui.applock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.mttakao.resimemo.data.repository.AppLockPinResult
import com.mttakao.resimemo.data.repository.AppLockRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppLockSettingsFlow {
    MAIN,
    ENABLE_PIN,
    ENABLE_CONFIRM,
    DISABLE_PIN,
    CHANGE_CURRENT,
    CHANGE_NEW,
    CHANGE_CONFIRM
}

data class AppLockSettingsUiState(
    val isEnabled: Boolean = false,
    val flow: AppLockSettingsFlow = AppLockSettingsFlow.MAIN,
    val pinInput: String = "",
    val firstPin: String = "",
    val currentPin: String = "",
    val message: String? = null,
    val errorMessage: String? = null
) {
    val prompt: String
        get() = when (flow) {
            AppLockSettingsFlow.MAIN -> ""
            AppLockSettingsFlow.ENABLE_PIN -> "PINを入力"
            AppLockSettingsFlow.ENABLE_CONFIRM -> "PINを再入力"
            AppLockSettingsFlow.DISABLE_PIN -> "現在のPINを入力"
            AppLockSettingsFlow.CHANGE_CURRENT -> "現在のPINを入力"
            AppLockSettingsFlow.CHANGE_NEW -> "新しいPINを入力"
            AppLockSettingsFlow.CHANGE_CONFIRM -> "新しいPINを再入力"
        }
}

class AppLockSettingsViewModel(
    private val appLockRepository: AppLockRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppLockSettingsUiState())
    val uiState: StateFlow<AppLockSettingsUiState> = _uiState.asStateFlow()

    init {
        _uiState.update { it.copy(isEnabled = appLockRepository.isEnabled.value) }
    }

    fun refreshEnabledState() {
        _uiState.update { it.copy(isEnabled = appLockRepository.isEnabled.value) }
    }

    fun startEnableFlow() {
        _uiState.update {
            it.copy(
                flow = AppLockSettingsFlow.ENABLE_PIN,
                pinInput = "",
                firstPin = "",
                currentPin = "",
                errorMessage = null,
                message = null
            )
        }
    }

    fun startDisableFlow() {
        _uiState.update {
            it.copy(
                flow = AppLockSettingsFlow.DISABLE_PIN,
                pinInput = "",
                errorMessage = null,
                message = null
            )
        }
    }

    fun startChangePinFlow() {
        _uiState.update {
            it.copy(
                flow = AppLockSettingsFlow.CHANGE_CURRENT,
                pinInput = "",
                firstPin = "",
                currentPin = "",
                errorMessage = null,
                message = null
            )
        }
    }

    fun cancelFlow() {
        _uiState.update {
            it.copy(
                flow = AppLockSettingsFlow.MAIN,
                pinInput = "",
                firstPin = "",
                currentPin = "",
                errorMessage = null
            )
        }
    }

    fun appendDigit(digit: Int) {
        _uiState.update { state ->
            val next = appendPinDigit(state.pinInput, digit) ?: return@update state
            state.copy(pinInput = next, errorMessage = null)
        }
    }

    fun deleteDigit() {
        _uiState.update { it.copy(pinInput = deletePinDigit(it.pinInput), errorMessage = null) }
    }

    fun submitPin() {
        val state = _uiState.value
        when (state.flow) {
            AppLockSettingsFlow.ENABLE_PIN -> {
                val error = com.mttakao.resimemo.domain.security.PinValidator.validateForSubmit(state.pinInput)
                if (error != null) {
                    _uiState.update { it.copy(errorMessage = error) }
                    return
                }
                _uiState.update {
                    it.copy(
                        flow = AppLockSettingsFlow.ENABLE_CONFIRM,
                        firstPin = state.pinInput,
                        pinInput = ""
                    )
                }
            }
            AppLockSettingsFlow.ENABLE_CONFIRM -> {
                when (val result = appLockRepository.enableAppLock(state.firstPin, state.pinInput)) {
                    is AppLockPinResult.Success -> {
                        _uiState.update {
                            it.copy(
                                flow = AppLockSettingsFlow.MAIN,
                                isEnabled = true,
                                pinInput = "",
                                firstPin = "",
                                message = "アプリロックを有効にしました",
                                errorMessage = null
                            )
                        }
                    }
                    is AppLockPinResult.Error -> {
                        _uiState.update {
                            it.copy(
                                errorMessage = result.message,
                                pinInput = "",
                                firstPin = "",
                                flow = AppLockSettingsFlow.ENABLE_PIN
                            )
                        }
                    }
                }
            }
            AppLockSettingsFlow.DISABLE_PIN -> {
                when (val result = appLockRepository.disableAppLock(state.pinInput)) {
                    is AppLockPinResult.Success -> {
                        _uiState.update {
                            it.copy(
                                flow = AppLockSettingsFlow.MAIN,
                                isEnabled = false,
                                pinInput = "",
                                message = "アプリロックを無効にしました",
                                errorMessage = null
                            )
                        }
                    }
                    is AppLockPinResult.Error -> {
                        _uiState.update { it.copy(errorMessage = result.message, pinInput = "") }
                    }
                }
            }
            AppLockSettingsFlow.CHANGE_CURRENT -> {
                if (!appLockRepository.verifyPin(state.pinInput)) {
                    _uiState.update { it.copy(errorMessage = "現在のPINが違います", pinInput = "") }
                    return
                }
                _uiState.update {
                    it.copy(
                        flow = AppLockSettingsFlow.CHANGE_NEW,
                        currentPin = state.pinInput,
                        pinInput = ""
                    )
                }
            }
            AppLockSettingsFlow.CHANGE_NEW -> {
                val error = com.mttakao.resimemo.domain.security.PinValidator.validateForSubmit(state.pinInput)
                if (error != null) {
                    _uiState.update { it.copy(errorMessage = error) }
                    return
                }
                _uiState.update {
                    it.copy(
                        flow = AppLockSettingsFlow.CHANGE_CONFIRM,
                        firstPin = state.pinInput,
                        pinInput = ""
                    )
                }
            }
            AppLockSettingsFlow.CHANGE_CONFIRM -> {
                when (
                    val result = appLockRepository.changePin(
                        state.currentPin,
                        state.firstPin,
                        state.pinInput
                    )
                ) {
                    is AppLockPinResult.Success -> {
                        _uiState.update {
                            it.copy(
                                flow = AppLockSettingsFlow.MAIN,
                                pinInput = "",
                                firstPin = "",
                                currentPin = "",
                                message = "PINを変更しました",
                                errorMessage = null
                            )
                        }
                    }
                    is AppLockPinResult.Error -> {
                        _uiState.update {
                            it.copy(
                                errorMessage = result.message,
                                pinInput = "",
                                firstPin = "",
                                flow = AppLockSettingsFlow.CHANGE_NEW
                            )
                        }
                    }
                }
            }
            AppLockSettingsFlow.MAIN -> Unit
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }
}

class AppLockSettingsViewModelFactory(
    private val appLockRepository: AppLockRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return AppLockSettingsViewModel(appLockRepository) as T
    }
}
