package com.mttakao.resimemo.ui.applock

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mttakao.resimemo.data.repository.AppLockRepository

@Composable
fun AppLockGate(
    appLockRepository: AppLockRepository,
    content: @Composable () -> Unit
) {
    val isLocked by appLockRepository.isLocked.collectAsStateWithLifecycle()
    val isEnabled by appLockRepository.isEnabled.collectAsStateWithLifecycle()

    DisposableEffect(appLockRepository) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> appLockRepository.onAppBackgrounded()
                Lifecycle.Event.ON_START -> appLockRepository.onAppForegrounded()
                else -> Unit
            }
        }
        ProcessLifecycleOwner.get().lifecycle.addObserver(observer)
        onDispose { ProcessLifecycleOwner.get().lifecycle.removeObserver(observer) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        content()
        if (isEnabled && isLocked) {
            AppLockUnlockScreen(onUnlock = appLockRepository::unlock)
        }
    }
}
