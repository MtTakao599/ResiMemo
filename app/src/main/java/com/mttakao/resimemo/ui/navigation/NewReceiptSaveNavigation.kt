package com.mttakao.resimemo.ui.navigation

import androidx.navigation.NavHostController

enum class NewReceiptSaveAction {
    CONTINUE_CAPTURE,
    CONTINUE_GALLERY,
    GO_HOME
}

data class NewReceiptSaveNavRequest(
    val route: String,
    val popUpToRoute: String,
    val popUpToInclusive: Boolean,
    val launchSingleTop: Boolean = true
)

fun newReceiptSaveNavRequest(action: NewReceiptSaveAction): NewReceiptSaveNavRequest =
    when (action) {
        NewReceiptSaveAction.CONTINUE_CAPTURE -> NewReceiptSaveNavRequest(
            route = Routes.RECEIPT_CAPTURE,
            popUpToRoute = Routes.HOME,
            popUpToInclusive = false
        )
        NewReceiptSaveAction.CONTINUE_GALLERY -> NewReceiptSaveNavRequest(
            route = Routes.RECEIPT_CAPTURE_GALLERY,
            popUpToRoute = Routes.HOME,
            popUpToInclusive = false
        )
        NewReceiptSaveAction.GO_HOME -> NewReceiptSaveNavRequest(
            route = Routes.HOME,
            popUpToRoute = Routes.HOME,
            popUpToInclusive = true
        )
    }

fun NavHostController.navigateAfterNewReceiptSave(
    action: NewReceiptSaveAction,
    ocrResultHolder: OcrResultHolder
) {
    ocrResultHolder.clear()
    val request = newReceiptSaveNavRequest(action)
    navigate(request.route) {
        popUpTo(request.popUpToRoute) { inclusive = request.popUpToInclusive }
        launchSingleTop = request.launchSingleTop
    }
}
