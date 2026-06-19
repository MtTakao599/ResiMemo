package com.mttakao.resimemo.ui.screens.summary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mttakao.resimemo.data.db.entity.StoreSummaryRow
import com.mttakao.resimemo.domain.export.CategoryAggregationNode
import com.mttakao.resimemo.domain.export.CategoryDrillDownCalculator
import com.mttakao.resimemo.domain.export.CategoryDrillDownLevel
import com.mttakao.resimemo.domain.export.CategoryDrillDownRow
import com.mttakao.resimemo.domain.export.CategoryDrillDownSelection
import com.mttakao.resimemo.domain.export.CategoryDrillDownView
import com.mttakao.resimemo.domain.export.DailySpendingChartPoint
import com.mttakao.resimemo.domain.export.MajorCategorySummary
import com.mttakao.resimemo.domain.export.ProductDrillDownRow
import com.mttakao.resimemo.util.CurrencyUtils
import com.mttakao.resimemo.util.MajorCategoryColors
import kotlin.math.max

@Composable
fun DailySpendingChartCard(
    points: List<DailySpendingChartPoint>,
    modifier: Modifier = Modifier
) {
    SummaryCard(modifier = modifier) {
        SummarySectionTitle(text = "日別支出")
        if (points.isEmpty()) {
            SummaryChartEmptyMessage(text = "支出データがありません")
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("summary_daily_chart"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                points.forEach { point ->
                    DailySpendingRow(point = point, maxAmount = points.maxOf { it.amount }.coerceAtLeast(1))
                }
            }
        }
    }
}

@Composable
private fun DailySpendingRow(
    point: DailySpendingChartPoint,
    maxAmount: Int
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = point.dayLabel,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (point.isMax) FontWeight.Bold else FontWeight.Medium,
                color = if (point.isMax) {
                    MonthlySummaryColors.primaryAmount()
                } else {
                    MonthlySummaryColors.bodyLabel()
                }
            )
            SummaryAmountText(
                amount = point.amount,
                emphasis = if (point.isMax) SummaryAmountEmphasis.Primary else SummaryAmountEmphasis.Secondary,
                style = MaterialTheme.typography.bodyLarge
            )
        }
        SummaryAmountBar(
            amount = point.amount,
            maxAmount = maxAmount,
            highlighted = point.isMax,
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        )
    }
}

@Composable
fun CategoryDrillDownChartCard(
    view: CategoryDrillDownView,
    selection: CategoryDrillDownSelection,
    categoryTree: List<CategoryAggregationNode>,
    onDrillInto: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backLabel = CategoryDrillDownCalculator.backButtonLabel(selection)
    val sliceTotal = view.slices.sumOf { it.amount }.coerceAtLeast(1)
    val isRoot = selection.selectedLargeCategory == null

    SummaryCard(modifier = modifier) {
        if (isRoot) {
            SummarySectionTitle(
                text = "カテゴリ別支出",
                modifier = Modifier.testTag("summary_category_breadcrumb")
            )
        } else {
            Text(
                text = view.breadcrumb,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MonthlySummaryColors.sectionTitle(),
                modifier = Modifier.testTag("summary_category_breadcrumb")
            )
        }
        if (backLabel != null) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag("summary_category_back")
            ) {
                Text(
                    text = backLabel,
                    color = MonthlySummaryColors.primaryAmount(),
                    fontWeight = FontWeight.Medium
                )
            }
        }
        if (view.slices.isEmpty() && view.adjustments.isEmpty() && view.products.isEmpty()) {
            SummaryChartEmptyMessage(text = "支出データがありません")
        } else {
            if (view.level != CategoryDrillDownLevel.PRODUCT && view.slices.isNotEmpty()) {
                CategoryPieChartWithLegend(
                    slices = view.slices.map {
                        MajorCategorySummary(
                            categoryName = it.name,
                            amount = it.amount,
                            percentage = it.amount * 100f / sliceTotal
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("summary_category_chart")
                )
            }
            if (isRoot && categoryTree.isNotEmpty()) {
                CategoryHierarchyTree(
                    nodes = categoryTree,
                    modifier = Modifier.padding(top = 4.dp)
                )
            } else if (view.level == CategoryDrillDownLevel.PRODUCT) {
                ProductDrillDownList(products = view.products)
            } else {
                view.slices.forEach { row ->
                    DrillDownCategoryRow(
                        row = row,
                        depth = when (view.level) {
                            CategoryDrillDownLevel.LARGE -> 0
                            CategoryDrillDownLevel.MIDDLE -> 1
                            CategoryDrillDownLevel.SMALL -> 2
                            CategoryDrillDownLevel.PRODUCT -> 3
                        },
                        showChevron = row.drillable && view.level != CategoryDrillDownLevel.PRODUCT,
                        onClick = { onDrillInto(row.name) },
                        modifier = Modifier.testTag("summary_category_drill_${row.name}")
                    )
                }
            }
            if (view.adjustments.isNotEmpty()) {
                SummaryCardDivider()
                SummaryBodyLabel(
                    text = "調整",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                view.adjustments.forEach { adjustment ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("summary_category_adjustment"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SummaryBodyLabel(text = adjustment.name)
                        SummaryAmountText(
                            amount = adjustment.amount,
                            emphasis = SummaryAmountEmphasis.Adjustment
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryHierarchyTree(
    nodes: List<CategoryAggregationNode>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        nodes.forEach { node ->
            CategoryHierarchyNodeRow(node = node)
        }
    }
}

@Composable
private fun CategoryHierarchyNodeRow(node: CategoryAggregationNode) {
    val indent = (node.depth * 16).dp
    val labelStyle = when (node.depth) {
        0 -> MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
        1 -> MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
        else -> MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = indent)
                .heightIn(min = 36.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SummaryBodyLabel(text = node.name, style = labelStyle)
            SummaryAmountText(
                amount = node.amount,
                emphasis = if (node.depth == 0) SummaryAmountEmphasis.Primary else SummaryAmountEmphasis.Secondary,
                style = labelStyle
            )
        }
        node.children.forEach { child ->
            CategoryHierarchyNodeRow(node = child)
        }
    }
}

@Composable
private fun DrillDownCategoryRow(
    row: CategoryDrillDownRow,
    depth: Int,
    showChevron: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val indent = (depth * 16).dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(start = indent)
            .then(if (showChevron) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (depth == 0) {
                Canvas(modifier = Modifier.size(10.dp)) {
                    drawCircle(color = Color(MajorCategoryColors.colorFor(row.name)))
                }
            }
            SummaryBodyLabel(
                text = row.name,
                style = when (depth) {
                    0 -> MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                    else -> MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                }
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SummaryAmountText(
                amount = row.amount,
                emphasis = SummaryAmountEmphasis.Primary,
                style = MaterialTheme.typography.bodyLarge
            )
            if (showChevron) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MonthlySummaryColors.interactiveIcon()
                )
            }
        }
    }
}

@Composable
private fun ProductDrillDownList(products: List<ProductDrillDownRow>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        products.forEach { product ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp)
                    .testTag("summary_category_product_${product.productName}"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SummaryBodyLabel(
                    text = product.productName,
                    modifier = Modifier.weight(1f)
                )
                SummaryAmountText(
                    amount = product.amount,
                    emphasis = SummaryAmountEmphasis.Primary,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun CategoryPieChartWithLegend(
    slices: List<MajorCategorySummary>,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.amount }.coerceAtLeast(1)
    Row(
        modifier = modifier.padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(112.dp)) {
            val diameter = minOf(size.width, size.height)
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            var startAngle = -90f
            slices.forEach { slice ->
                val sweep = slice.amount * 360f / total
                drawArc(
                    color = Color(MajorCategoryColors.colorFor(slice.categoryName)),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = true,
                    topLeft = topLeft,
                    size = arcSize
                )
                startAngle += sweep
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            slices.forEach { slice ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Canvas(modifier = Modifier.size(8.dp)) {
                            drawCircle(color = Color(MajorCategoryColors.colorFor(slice.categoryName)))
                        }
                        SummaryBodyLabel(text = slice.categoryName)
                    }
                    SummaryAmountText(
                        amount = slice.amount,
                        emphasis = SummaryAmountEmphasis.Primary
                    )
                }
            }
        }
    }
}

@Composable
fun StoreRankingWithBarsCard(
    stores: List<StoreSummaryRow>,
    modifier: Modifier = Modifier
) {
    val maxAmount = stores.maxOfOrNull { it.totalAmount }?.coerceAtLeast(1) ?: 1
    SummaryCard(modifier = modifier) {
        SummarySectionTitle(text = "店舗別支出")
        if (stores.isEmpty()) {
            SummaryChartEmptyMessage(text = "支出データがありません")
        } else {
            stores.forEachIndexed { index, store ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("summary_store_row_$index"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = store.storeName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MonthlySummaryColors.bodyLabel()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SummaryAmountText(
                            amount = store.totalAmount,
                            emphasis = SummaryAmountEmphasis.Primary,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.testTag("summary_store_amount_$index")
                        )
                        Text(
                            text = "${store.receiptCount}件",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MonthlySummaryColors.caption()
                        )
                    }
                    SummaryAmountBar(
                        amount = store.totalAmount,
                        maxAmount = maxAmount,
                        highlighted = index == 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryAmountBar(
    amount: Int,
    maxAmount: Int,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val barColor = if (highlighted) {
        MonthlySummaryColors.barFillHighlight()
    } else {
        MonthlySummaryColors.barFill()
    }
    val trackColor = MonthlySummaryColors.barTrack()
    Canvas(modifier = modifier) {
        val fraction = amount.toFloat() / max(1, maxAmount)
        drawRoundRect(
            color = trackColor,
            size = size,
            cornerRadius = CornerRadius(5f, 5f)
        )
        drawRoundRect(
            color = barColor,
            size = Size(size.width * fraction, size.height),
            cornerRadius = CornerRadius(5f, 5f)
        )
    }
}

@Composable
internal fun SummaryChartEmptyMessage(
    text: String = "この月の記録はまだありません",
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = MonthlySummaryColors.caption(),
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier.testTag("summary_chart_empty")
    )
}
