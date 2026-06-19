package com.mttakao.resimemo.ui.screens.product

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mttakao.resimemo.ui.components.InfoCard
import com.mttakao.resimemo.ui.components.LabelValueRow
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.util.CurrencyUtils
import com.mttakao.resimemo.util.DateUtils

@Composable
fun ProductPriceScreen(
    viewModel: ProductPriceViewModel,
    onNavigateUp: () -> Unit
) {
    val products by viewModel.products.collectAsStateWithLifecycle()

    ResiMemoScaffold(title = "商品価格", onNavigateUp = onNavigateUp) { paddingModifier ->
        LazyColumn(
            modifier = paddingModifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (products.isEmpty()) {
                item {
                    Text(
                        text = "商品データはまだありません。レシート明細を保存すると表示されます。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(products, key = { "${it.productId}_${it.productName}" }) { product ->
                    InfoCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = product.productName,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.fillMaxWidth()
                            )
                            LabelValueRow(
                                label = "最低価格",
                                value = product.minPrice?.let(CurrencyUtils::formatYen) ?: "-"
                            )
                            LabelValueRow(
                                label = "最高価格",
                                value = product.maxPrice?.let(CurrencyUtils::formatYen) ?: "-"
                            )
                            LabelValueRow(
                                label = "平均価格",
                                value = product.avgPrice?.let { CurrencyUtils.formatYen(it.toInt()) } ?: "-"
                            )
                            LabelValueRow(
                                label = "最近の購入価格",
                                value = product.lastPrice?.let(CurrencyUtils::formatYen) ?: "-"
                            )
                            product.lastPurchasedAt?.let { date ->
                                LabelValueRow(
                                    label = "最近の購入日",
                                    value = DateUtils.formatDate(date)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
