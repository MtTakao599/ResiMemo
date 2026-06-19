package com.mttakao.resimemo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.mttakao.resimemo.ui.applock.AppLockGate
import com.mttakao.resimemo.ui.navigation.ResiMemoNavGraph
import com.mttakao.resimemo.ui.theme.ResiMemoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as ResiMemoApplication
        setContent {
            val themeMode by app.preferences.themeMode.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = themeMode.resolveDarkTheme(systemDark)
            AppLockGate(app.appLockRepository) {
                ResiMemoTheme(darkTheme = darkTheme) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        val navController = rememberNavController()
                        ResiMemoNavGraph(navController = navController)
                    }
                }
            }
        }
    }
}
