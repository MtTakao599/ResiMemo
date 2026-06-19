package com.mttakao.resimemo.util



import android.content.Context

import android.graphics.Paint

import android.graphics.RectF

import android.graphics.Typeface

import android.graphics.pdf.PdfDocument

import com.mttakao.resimemo.domain.export.MajorCategorySummary

import java.io.File

import java.io.FileOutputStream

import java.io.OutputStream



object MonthlyPdfExporter {

    private const val PAGE_WIDTH = 595

    private const val PAGE_HEIGHT = 842

    private const val MARGIN_LEFT = 48f

    private const val MARGIN_RIGHT = 48f

    private const val MARGIN_TOP = 56f

    private const val MARGIN_BOTTOM = 56f

    private const val LINE_HEIGHT = 18f

    private const val SECTION_GAP = 12f

    private const val PIE_DIAMETER = 150f

    private const val LEGEND_ITEM_HEIGHT = 16f



    internal var renderPdfForTests: ((MonthlyReportData, OutputStream) -> Unit)? = null



    fun writeMonthlyReport(context: Context, data: MonthlyReportData): File {

        val file = ExportFileHelper.createExportFile(

            context,

            "resimemo_monthly_report_${data.monthKey}.pdf"

        )

        FileOutputStream(file).use { output ->

            val renderer = renderPdfForTests ?: ::renderWithPdfDocument

            renderer(data, output)

        }

        return file

    }



    private fun renderWithPdfDocument(data: MonthlyReportData, output: OutputStream) {

        val document = PdfDocument()

        val pageRenderer = PdfPageRenderer(document)

        try {

            MonthlyPdfReportContent.buildContent(data).forEach { item ->

                when (item) {

                    is MonthlyPdfContentItem.TextLine -> {

                        when (item.style) {

                            TextStyle.Gap -> pageRenderer.drawGap(SECTION_GAP / 2f)

                            TextStyle.Title -> pageRenderer.drawTitle(item.text)

                            TextStyle.Section -> pageRenderer.drawSectionTitle(item.text)

                            TextStyle.Body -> pageRenderer.drawText(item.text)

                        }

                    }

                    is MonthlyPdfContentItem.PieChartSection -> {

                        pageRenderer.drawPieChartSection(item.summaries, item.monthTotal)

                    }

                }

            }

            pageRenderer.finish()

            document.writeTo(output)

        } finally {

            document.close()

        }

    }



    private class PdfPageRenderer(private val document: PdfDocument) {

        private var pageNumber = 1

        private var pageInfo = newPageInfo()

        private var page = document.startPage(pageInfo)

        private var canvas = page.canvas

        private var y = MARGIN_TOP



        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {

            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

            textSize = 20f

        }

        private val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {

            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

            textSize = 14f

        }

        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {

            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

            textSize = 11f

        }

        private val piePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {

            style = Paint.Style.FILL

        }

        private val legendBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {

            style = Paint.Style.FILL

        }



        fun drawTitle(text: String) {

            ensureSpace(titlePaint.textSize + SECTION_GAP)

            canvas.drawText(text, MARGIN_LEFT, y, titlePaint)

            y += titlePaint.textSize + SECTION_GAP

        }



        fun drawSectionTitle(text: String) {

            ensureSpace(sectionPaint.textSize + 4f)

            canvas.drawText(text, MARGIN_LEFT, y, sectionPaint)

            y += sectionPaint.textSize + 4f

        }



        fun drawText(text: String) {

            val maxWidth = PAGE_WIDTH - MARGIN_LEFT - MARGIN_RIGHT

            wrapText(text, bodyPaint, maxWidth).forEach { line ->

                ensureSpace(LINE_HEIGHT)

                canvas.drawText(line, MARGIN_LEFT, y, bodyPaint)

                y += LINE_HEIGHT

            }

        }



        fun drawGap(height: Float) {

            ensureSpace(height)

            y += height

        }



        fun drawPieChartSection(summaries: List<MajorCategorySummary>, monthTotal: Int) {

            drawSectionTitle("カテゴリ別構成比")

            val slices = summaries.filter { it.includeInPieChart && it.amount > 0 }
            val adjustmentLines = summaries.filter { !it.includeInPieChart || it.amount < 0 }

            if (slices.isEmpty() && adjustmentLines.isEmpty() || monthTotal <= 0) {

                drawText("データがありません")

                return

            }



            val legendHeight = (slices.size + adjustmentLines.size +
                if (adjustmentLines.isNotEmpty()) 1 else 0) * LEGEND_ITEM_HEIGHT

            val sideBySide = legendHeight <= PIE_DIAMETER + 8f

            val blockHeight = if (sideBySide) {

                PIE_DIAMETER + 16f

            } else {

                PIE_DIAMETER + legendHeight + 24f

            }

            ensureSpace(blockHeight)



            val chartLeft = MARGIN_LEFT + 8f

            val chartTop = y

            val rect = RectF(

                chartLeft,

                chartTop,

                chartLeft + PIE_DIAMETER,

                chartTop + PIE_DIAMETER

            )



            var startAngle = -90f

            slices.forEach { slice ->

                val sweep = slice.amount * 360f / monthTotal

                piePaint.color = MajorCategoryColors.colorFor(slice.categoryName)

                canvas.drawArc(rect, startAngle, sweep, true, piePaint)

                startAngle += sweep

            }



            val legendX = if (sideBySide) {

                chartLeft + PIE_DIAMETER + 24f

            } else {

                MARGIN_LEFT + 12f

            }

            var legendY = if (sideBySide) {

                chartTop + 14f

            } else {

                chartTop + PIE_DIAMETER + 16f

            }



            slices.forEach { slice ->

                legendBoxPaint.color = MajorCategoryColors.colorFor(slice.categoryName)

                canvas.drawRect(legendX, legendY - 10f, legendX + 10f, legendY, legendBoxPaint)

                val label = "${slice.categoryName}  ${CurrencyUtils.formatYen(slice.amount)}  " +

                    "(${MonthlyPdfReportContent.formatPercent(slice.percentage)})"

                canvas.drawText(label, legendX + 16f, legendY, bodyPaint)

                legendY += LEGEND_ITEM_HEIGHT

            }

            if (adjustmentLines.isNotEmpty()) {
                legendY += 4f
                canvas.drawText("調整・値引（構成比除外）", legendX, legendY, bodyPaint)
                legendY += LEGEND_ITEM_HEIGHT
                adjustmentLines.forEach { line ->
                    legendBoxPaint.color = MajorCategoryColors.colorFor(line.categoryName)
                    canvas.drawRect(legendX, legendY - 10f, legendX + 10f, legendY, legendBoxPaint)
                    val label = "${line.categoryName}  ${CurrencyUtils.formatYen(line.amount)}"
                    canvas.drawText(label, legendX + 16f, legendY, bodyPaint)
                    legendY += LEGEND_ITEM_HEIGHT
                }
            }



            y += blockHeight

        }



        private fun ensureSpace(required: Float) {

            if (y + required > PAGE_HEIGHT - MARGIN_BOTTOM) {

                finishPage()

                startNewPage()

            }

        }



        private fun startNewPage() {

            pageNumber += 1

            pageInfo = newPageInfo()

            page = document.startPage(pageInfo)

            canvas = page.canvas

            y = MARGIN_TOP

        }



        private fun finishPage() {

            document.finishPage(page)

        }



        fun finish() {

            finishPage()

        }



        private fun newPageInfo(): PdfDocument.PageInfo =

            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()



        private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {

            if (text.isEmpty()) return listOf("")

            val lines = mutableListOf<String>()

            var current = StringBuilder()

            text.forEach { ch ->

                val candidate = current.toString() + ch

                if (paint.measureText(candidate) <= maxWidth) {

                    current.append(ch)

                } else {

                    if (current.isNotEmpty()) {

                        lines.add(current.toString())

                        current = StringBuilder()

                    }

                    current.append(ch)

                }

            }

            if (current.isNotEmpty()) {

                lines.add(current.toString())

            }

            return lines

        }

    }

}

