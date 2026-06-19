package com.mttakao.resimemo.ui.screens.receipt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mttakao.resimemo.BuildConfig
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.ui.components.screenScrollContentPadding

@Composable
fun AiAssistJsonImportScreen(
    categoryPaths: List<String>,
    onNavigateUp: () -> Unit,
    onImportConfirmed: (OcrExtractedData) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        ResiMemoScaffold(
            title = AiAssistUiLabels.SCREEN_TITLE,
            onNavigateUp = onNavigateUp
        ) { paddingModifier ->
            LazyColumn(
                modifier = paddingModifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = screenScrollContentPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AiAssistJsonImportPanel(
                        categoryPaths = categoryPaths,
                        localOcrHint = null,
                        onImportConfirmed = onImportConfirmed,
                        snackbarHostState = snackbarHostState,
                        standalone = true,
                        showDebugDetail = BuildConfig.DEBUG
                    )
                }
            }
        }
    }
}
