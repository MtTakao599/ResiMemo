package com.mttakao.resimemo.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.mttakao.resimemo.ResiMemoApplication
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.ui.components.LoadingOverlay
import com.mttakao.resimemo.ui.screens.calendar.CalendarScreen
import com.mttakao.resimemo.ui.screens.calendar.CalendarViewModel
import com.mttakao.resimemo.ui.screens.calendar.CalendarViewModelFactory
import com.mttakao.resimemo.ui.screens.daily.DailyListScreen
import com.mttakao.resimemo.ui.screens.daily.DailyListViewModel
import com.mttakao.resimemo.ui.screens.daily.DailyListViewModelFactory
import com.mttakao.resimemo.ui.screens.home.HomeScreen
import com.mttakao.resimemo.ui.screens.home.HomeViewModel
import com.mttakao.resimemo.ui.screens.home.HomeViewModelFactory
import com.mttakao.resimemo.ui.screens.income.IncomeEntryScreen
import com.mttakao.resimemo.ui.screens.income.IncomeEntryViewModel
import com.mttakao.resimemo.ui.screens.income.IncomeEntryViewModelFactory
import com.mttakao.resimemo.ui.screens.manual.ManualEntryScreen
import com.mttakao.resimemo.ui.screens.manual.ManualEntryViewModel
import com.mttakao.resimemo.ui.screens.manual.ManualEntryViewModelFactory
import com.mttakao.resimemo.ui.screens.product.ProductPriceScreen
import com.mttakao.resimemo.ui.screens.product.ProductPriceViewModel
import com.mttakao.resimemo.ui.screens.product.ProductPriceViewModelFactory
import com.mttakao.resimemo.ui.screens.receipt.ReceiptCameraScreen
import com.mttakao.resimemo.ui.screens.receipt.ReceiptCaptureResult
import com.mttakao.resimemo.ui.screens.receipt.ReceiptCaptureScreen
import com.mttakao.resimemo.ui.screens.receipt.ReceiptDetailScreen
import com.mttakao.resimemo.ui.screens.receipt.ReceiptDetailViewModel
import com.mttakao.resimemo.ui.screens.receipt.ReceiptDetailViewModelFactory
import com.mttakao.resimemo.domain.ai.AiParseFeature
import com.mttakao.resimemo.domain.ai.AiParseMode
import com.mttakao.resimemo.domain.ai.AiParseRuntimeConfig
import com.mttakao.resimemo.domain.ai.ReceiptAiParseRunner
import com.mttakao.resimemo.ui.screens.receipt.ReceiptEditScreen
import com.mttakao.resimemo.ui.screens.receipt.ReceiptEditSource
import com.mttakao.resimemo.ui.screens.receipt.ReceiptEditViewModel
import com.mttakao.resimemo.ui.screens.receipt.ReceiptEditViewModelFactory
import com.mttakao.resimemo.ui.screens.receipt.AiAssistJsonImportScreen
import com.mttakao.resimemo.ui.screens.receipt.ReceiptOcrScreen
import com.mttakao.resimemo.ui.screens.receipt.ReceiptOcrViewModel
import com.mttakao.resimemo.ui.screens.receipt.ReceiptOcrViewModelFactory
import com.mttakao.resimemo.ui.screens.recurring.RecurringEntryScreen
import com.mttakao.resimemo.ui.screens.recurring.RecurringEntryViewModel
import com.mttakao.resimemo.ui.screens.recurring.RecurringEntryViewModelFactory
import com.mttakao.resimemo.ui.screens.recurring.RecurringTemplateEditScreen
import com.mttakao.resimemo.ui.screens.recurring.RecurringTemplateEditViewModel
import com.mttakao.resimemo.ui.screens.recurring.RecurringTemplateEditViewModelFactory
import com.mttakao.resimemo.ui.applock.AppLockSettingsScreen
import com.mttakao.resimemo.ui.applock.AppLockSettingsViewModel
import com.mttakao.resimemo.ui.applock.AppLockSettingsViewModelFactory
import com.mttakao.resimemo.ui.screens.search.SearchScreen
import com.mttakao.resimemo.ui.screens.search.SearchViewModel
import com.mttakao.resimemo.ui.screens.search.SearchViewModelFactory
import com.mttakao.resimemo.ui.screens.settings.SettingsScreen
import com.mttakao.resimemo.ui.screens.settings.SettingsViewModel
import com.mttakao.resimemo.ui.screens.settings.SettingsViewModelFactory
import com.mttakao.resimemo.ui.screens.summary.SummaryScreen
import com.mttakao.resimemo.ui.screens.summary.SummaryViewModel
import com.mttakao.resimemo.ui.screens.summary.SummaryViewModelFactory

@Composable
fun ResiMemoNavGraph(navController: NavHostController) {
    val context = LocalContext.current
    val app = context.applicationContext as ResiMemoApplication
    val ocrResultHolder = remember { OcrResultHolder() }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            val vm: HomeViewModel = viewModel(factory = HomeViewModelFactory(app.receiptRepository, app.preferences))
            HomeScreen(
                viewModel = vm,
                onManualEntry = { navController.navigate(Routes.MANUAL_ENTRY) },
                onIncomeEntry = { navController.navigate(Routes.INCOME_ENTRY) },
                onReceiptCapture = { navController.navigate(Routes.RECEIPT_CAPTURE) },
                onReceiptFromGallery = { navController.navigate(Routes.RECEIPT_CAPTURE_GALLERY) },
                onDailyList = { navController.navigate(Routes.DAILY_LIST) },
                onCalendar = { navController.navigate(Routes.CALENDAR) },
                onSummary = { navController.navigate(Routes.SUMMARY) },
                onSearch = { navController.navigate(Routes.SEARCH) },
                onProductPrice = { navController.navigate(Routes.PRODUCT_PRICE) },
                onSettings = { navController.navigate(Routes.SETTINGS) },
                onAiJsonImport = { navController.navigate(Routes.AI_JSON_IMPORT) },
                onReceiptClick = { receiptId ->
                    navController.navigate(Routes.receiptDetail(receiptId))
                }
            )
        }

        composable(Routes.AI_JSON_IMPORT) {
            var categoryPaths by remember { mutableStateOf<List<String>>(emptyList()) }
            LaunchedEffect(Unit) {
                app.categoryRepository.ensureInitialCategories()
                categoryPaths = CategoryIndex(app.categoryRepository.getAllActiveCategories())
                    .allSelectablePathLabels()
            }
            AiAssistJsonImportScreen(
                categoryPaths = categoryPaths,
                onNavigateUp = { navController.popBackStack() },
                onImportConfirmed = { data ->
                    ocrResultHolder.data = data
                    ocrResultHolder.localOcrData = data
                    navController.navigate(Routes.RECEIPT_EDIT)
                }
            )
        }

        composable(Routes.MANUAL_ENTRY) {
            val vm: ManualEntryViewModel = viewModel(
                factory = ManualEntryViewModelFactory(app.receiptRepository, app.categoryRepository)
            )
            ManualEntryScreen(
                viewModel = vm,
                onNavigateUp = { navController.popBackStack() },
                onSaved = {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                },
                onSavedToDaily = {
                    navController.navigate(Routes.DAILY_LIST) {
                        popUpTo(Routes.HOME)
                    }
                }
            )
        }

        composable(Routes.RECEIPT_CAPTURE) {
            ReceiptCameraScreen(
                onNavigateUp = { navController.popBackStack() },
                onOpenGallery = {
                    navController.navigate(Routes.RECEIPT_CAPTURE_GALLERY) {
                        launchSingleTop = true
                    }
                },
                onImageReady = { result ->
                    ocrResultHolder.captureResult = result
                    navController.navigate(Routes.RECEIPT_OCR)
                }
            )
        }

        composable(Routes.RECEIPT_CAPTURE_GALLERY) {
            ReceiptCaptureScreen(
                onNavigateUp = { navController.popBackStack() },
                onImageReady = { result ->
                    ocrResultHolder.captureResult = result
                    navController.navigate(Routes.RECEIPT_OCR)
                }
            )
        }

        composable(Routes.RECEIPT_OCR) {
            val capture = ocrResultHolder.captureResult
            if (capture == null) {
                LaunchedEffect(Unit) {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                LoadingOverlay("読み込み中...")
                return@composable
            }
            val showOcrDebugPref by app.preferences.ocrDebugDisplay.collectAsStateWithLifecycle()
            val showOcrDebug = AiParseFeature.isOcrDebugUiEnabled(showOcrDebugPref)
            val aiSettingsEnabled = AiParseFeature.isSettingsEnabled
            val aiParseMode = if (aiSettingsEnabled) app.preferences.getAiParseMode() else AiParseMode.OFF
            val aiParseEndpoint = if (aiSettingsEnabled) app.preferences.getAiParseEndpoint() else ""
            val aiParseToken = if (aiSettingsEnabled) app.preferences.getAiParseToken() else ""
            val aiParseTimeoutSeconds = app.preferences.getAiParseTimeoutSeconds()
            val vm: ReceiptOcrViewModel = viewModel(
                factory = ReceiptOcrViewModelFactory(
                    context = context,
                    captureResult = capture,
                    runAllOcrCandidates = showOcrDebug,
                    aiParseMode = aiParseMode,
                    aiParseEndpoint = aiParseEndpoint,
                    aiParseToken = aiParseToken,
                    aiParseTimeoutSeconds = aiParseTimeoutSeconds,
                    categoryRepository = app.categoryRepository
                )
            )
            var categoryPaths by remember { mutableStateOf<List<String>>(emptyList()) }
            LaunchedEffect(Unit) {
                app.categoryRepository.ensureInitialCategories()
                categoryPaths = CategoryIndex(app.categoryRepository.getAllActiveCategories())
                    .allSelectablePathLabels()
            }
            ReceiptOcrScreen(
                viewModel = vm,
                showOcrDebug = showOcrDebug,
                onNavigateUp = { navController.popBackStack() },
                onProceedToEdit = { data ->
                    ocrResultHolder.data = data
                    ocrResultHolder.localOcrData = vm.uiState.value.localOcrData ?: data
                    navController.navigate(Routes.RECEIPT_EDIT)
                },
                categoryPaths = categoryPaths,
                onAiJsonImportConfirmed = { data ->
                    ocrResultHolder.data = data
                    ocrResultHolder.localOcrData = data
                    navController.navigate(Routes.RECEIPT_EDIT)
                }
            )
        }

        composable(Routes.RECEIPT_EDIT) {
            val initialData = ocrResultHolder.data
            if (initialData == null) {
                LaunchedEffect(Unit) {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                LoadingOverlay("読み込み中...")
                return@composable
            }
            val localOcrData = ocrResultHolder.localOcrData ?: initialData
            val imagePath = ocrResultHolder.captureResult?.originalImagePath
            val appVersion = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull() ?: "unknown"
            val aiParseConfig = if (AiParseFeature.isSettingsEnabled) {
                AiParseRuntimeConfig(
                    mode = app.preferences.getAiParseMode(),
                    endpointUrl = app.preferences.getAiParseEndpoint(),
                    authToken = app.preferences.getAiParseToken(),
                    timeoutSeconds = app.preferences.getAiParseTimeoutSeconds(),
                    appVersion = appVersion
                )
            } else {
                null
            }
            val vm: ReceiptEditViewModel = viewModel(
                factory = ReceiptEditViewModelFactory(
                    app.receiptRepository,
                    app.categoryRepository,
                    ReceiptEditSource.OcrNew(initialData, imagePath, localOcrData),
                    aiParseRunner = aiParseConfig?.let { ReceiptAiParseRunner(app.categoryRepository) },
                    aiParseConfig = aiParseConfig
                )
            )
            ReceiptEditScreen(
                viewModel = vm,
                onCancel = {
                    ocrResultHolder.clear()
                    navController.navigate(Routes.DAILY_LIST) {
                        popUpTo(Routes.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onSaved = { },
                onGoHome = {
                    navController.navigateAfterNewReceiptSave(
                        NewReceiptSaveAction.GO_HOME,
                        ocrResultHolder
                    )
                }
            )
        }

        composable(
            route = Routes.RECEIPT_EDIT_EXISTING,
            arguments = listOf(
                navArgument("receiptId") { type = NavType.LongType }
            )
        ) { backStackEntry ->
            val receiptId = backStackEntry.arguments?.getLong("receiptId") ?: return@composable
            val vm: ReceiptEditViewModel = viewModel(
                factory = ReceiptEditViewModelFactory(
                    app.receiptRepository,
                    app.categoryRepository,
                    ReceiptEditSource.Existing(receiptId)
                )
            )
            ReceiptEditScreen(
                viewModel = vm,
                onCancel = { navController.popBackStack() },
                onSaved = { savedId ->
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set("receipt_updated", true)
                    navController.popBackStack()
                },
                simplifiedMode = true
            )
        }

        composable(
            route = Routes.RECEIPT_DETAIL,
            arguments = listOf(
                navArgument("receiptId") { type = NavType.LongType }
            )
        ) { backStackEntry ->
            val receiptId = backStackEntry.arguments?.getLong("receiptId") ?: return@composable
            val refreshToken by backStackEntry.savedStateHandle
                .getStateFlow("receipt_updated", false)
                .collectAsStateWithLifecycle()
            val vm: ReceiptDetailViewModel = viewModel(
                factory = ReceiptDetailViewModelFactory(
                    app.receiptRepository,
                    app.categoryRepository,
                    receiptId
                )
            )
            ReceiptDetailScreen(
                viewModel = vm,
                onNavigateUp = { navController.popBackStack() },
                onEdit = { navController.navigate(Routes.receiptEditExisting(receiptId)) },
                onDeleted = {
                    navController.navigate(Routes.DAILY_LIST) {
                        popUpTo(Routes.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                refreshToken = refreshToken
            )
            if (refreshToken) {
                LaunchedEffect(refreshToken) {
                    backStackEntry.savedStateHandle["receipt_updated"] = false
                }
            }
        }

        composable(Routes.INCOME_ENTRY) {
            val vm: IncomeEntryViewModel = viewModel(
                factory = IncomeEntryViewModelFactory(app.incomeRepository, app.categoryRepository)
            )
            IncomeEntryScreen(
                viewModel = vm,
                onNavigateUp = { navController.popBackStack() },
                onSaved = {
                    navController.navigate(Routes.SUMMARY) {
                        popUpTo(Routes.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(
            route = Routes.INCOME_EDIT,
            arguments = listOf(
                navArgument("incomeId") { type = NavType.LongType }
            )
        ) { backStackEntry ->
            val incomeId = backStackEntry.arguments?.getLong("incomeId") ?: return@composable
            val vm: IncomeEntryViewModel = viewModel(
                factory = IncomeEntryViewModelFactory(
                    app.incomeRepository,
                    app.categoryRepository,
                    incomeId
                )
            )
            IncomeEntryScreen(
                viewModel = vm,
                onNavigateUp = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
                onDeleted = { navController.popBackStack() }
            )
        }

        composable(Routes.DAILY_LIST) {
            val vm: DailyListViewModel = viewModel(
                factory = DailyListViewModelFactory(
                    app.receiptRepository,
                    app.incomeRepository,
                    app.preferences
                )
            )
            DailyListScreen(
                viewModel = vm,
                onNavigateUp = { navController.popBackStack() },
                onReceiptClick = { receiptId ->
                    navController.navigate(Routes.receiptDetail(receiptId))
                },
                onIncomeClick = { incomeId ->
                    navController.navigate(Routes.incomeEdit(incomeId))
                }
            )
        }

        composable(Routes.CALENDAR) {
            val vm: CalendarViewModel = viewModel(
                factory = CalendarViewModelFactory(app.receiptRepository, app.incomeRepository)
            )
            CalendarScreen(
                viewModel = vm,
                onNavigateUp = { navController.popBackStack() },
                onReceiptClick = { receiptId ->
                    navController.navigate(Routes.receiptDetail(receiptId))
                },
                onIncomeClick = { incomeId ->
                    navController.navigate(Routes.incomeEdit(incomeId))
                }
            )
        }

        composable(Routes.SEARCH) {
            val vm: SearchViewModel = viewModel(
                factory = SearchViewModelFactory(
                    app.searchRepository,
                    app.categoryRepository,
                    app.preferences
                )
            )
            val categories by app.categoryRepository.observeActiveCategories()
                .collectAsStateWithLifecycle(initialValue = emptyList())
            SearchScreen(
                viewModel = vm,
                categories = categories,
                onNavigateUp = { navController.popBackStack() },
                onReceiptClick = { receiptId ->
                    navController.navigate(Routes.receiptDetail(receiptId))
                },
                onIncomeClick = { incomeId ->
                    navController.navigate(Routes.incomeEdit(incomeId))
                }
            )
        }

        composable(Routes.SUMMARY) {
            val vm: SummaryViewModel = viewModel(
                factory = SummaryViewModelFactory(
                    app.receiptRepository,
                    app.categoryRepository,
                    app.incomeRepository,
                    app.preferences
                )
            )
            SummaryScreen(
                viewModel = vm,
                onNavigateUp = { navController.popBackStack() },
                onReceiptClick = { receiptId ->
                    navController.navigate(Routes.receiptDetail(receiptId))
                }
            )
        }

        composable(Routes.PRODUCT_PRICE) {
            val vm: ProductPriceViewModel = viewModel(
                factory = ProductPriceViewModelFactory(app.productRepository)
            )
            ProductPriceScreen(
                viewModel = vm,
                onNavigateUp = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            val vm: SettingsViewModel = viewModel(
                factory = SettingsViewModelFactory(
                    app.categoryRepository,
                    app.preferences,
                    app.backupRepository,
                    app.appLockRepository
                )
            )
            SettingsScreen(
                viewModel = vm,
                onNavigateUp = { navController.popBackStack() },
                onNavigateToRecurringEntries = { navController.navigate(Routes.RECURRING_ENTRIES) },
                onNavigateToAppLockSettings = { navController.navigate(Routes.APP_LOCK_SETTINGS) }
            )
        }

        composable(Routes.APP_LOCK_SETTINGS) {
            val vm: AppLockSettingsViewModel = viewModel(
                factory = AppLockSettingsViewModelFactory(app.appLockRepository)
            )
            AppLockSettingsScreen(
                viewModel = vm,
                onNavigateUp = { navController.popBackStack() }
            )
        }

        composable(Routes.RECURRING_ENTRIES) {
            val vm: RecurringEntryViewModel = viewModel(
                factory = RecurringEntryViewModelFactory(
                    app.recurringEntryRepository,
                    app.categoryRepository,
                    app.preferences
                )
            )
            RecurringEntryScreen(
                viewModel = vm,
                onNavigateUp = { navController.popBackStack() },
                onAddTemplate = { navController.navigate(Routes.RECURRING_TEMPLATE_ADD) },
                onEditTemplate = { templateId ->
                    navController.navigate(Routes.recurringTemplateEdit(templateId))
                }
            )
        }

        composable(Routes.RECURRING_TEMPLATE_ADD) {
            val vm: RecurringTemplateEditViewModel = viewModel(
                factory = RecurringTemplateEditViewModelFactory(
                    app.recurringEntryRepository,
                    app.categoryRepository,
                    templateId = null
                )
            )
            RecurringTemplateEditScreen(
                viewModel = vm,
                onNavigateUp = { navController.popBackStack() },
                onSaved = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.RECURRING_TEMPLATE_EDIT,
            arguments = listOf(navArgument("templateId") { type = NavType.LongType })
        ) { backStackEntry ->
            val templateId = backStackEntry.arguments?.getLong("templateId") ?: return@composable
            val vm: RecurringTemplateEditViewModel = viewModel(
                factory = RecurringTemplateEditViewModelFactory(
                    app.recurringEntryRepository,
                    app.categoryRepository,
                    templateId = templateId
                )
            )
            RecurringTemplateEditScreen(
                viewModel = vm,
                onNavigateUp = { navController.popBackStack() },
                onSaved = { navController.popBackStack() }
            )
        }
    }
}

class OcrResultHolder {
    var data: OcrExtractedData? = null
    var localOcrData: OcrExtractedData? = null
    var captureResult: ReceiptCaptureResult? = null

    fun clear() {
        data = null
        localOcrData = null
        captureResult = null
    }
}
