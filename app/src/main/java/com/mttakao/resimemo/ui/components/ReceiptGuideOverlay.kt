package com.mttakao.resimemo.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mttakao.resimemo.util.ReceiptGuideSpec

@Composable
fun ReceiptGuideOverlay(
    modifier: Modifier = Modifier,
    guideLineColor: Color = Color.White.copy(alpha = 0.92f),
    dimColor: Color = Color.Black.copy(alpha = 0.48f)
) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val guideWidth = size.width * ReceiptGuideSpec.WIDTH_RATIO
            val guideHeight = size.height * ReceiptGuideSpec.HEIGHT_RATIO
            val left = (size.width - guideWidth) / 2f
            val top = (size.height - guideHeight) / 2f
            val corner = ReceiptGuideSpec.CORNER_RADIUS_DP.dp.toPx()

            val outer = Path().apply {
                addRect(Rect(Offset.Zero, Size(size.width, size.height)))
            }
            val hole = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = left,
                        top = top,
                        right = left + guideWidth,
                        bottom = top + guideHeight,
                        cornerRadius = CornerRadius(corner, corner)
                    )
                )
                fillType = PathFillType.EvenOdd
            }
            val dimPath = Path().apply {
                addPath(outer)
                addPath(hole)
                fillType = PathFillType.EvenOdd
            }
            drawPath(dimPath, dimColor)

            drawRoundRect(
                color = guideLineColor,
                topLeft = Offset(left, top),
                size = Size(guideWidth, guideHeight),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = 3.dp.toPx())
            )
        }

        Text(
            text = "レシートを枠いっぱいに入れて撮影してください",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.92f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 48.dp)
                .padding(bottom = 72.dp)
        )
        Text(
            text = "背景の文字が入らないようにしてください",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 48.dp)
                .padding(top = 56.dp)
        )
        Text(
            text = "なるべく真上から撮影してください",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 32.dp)
                .padding(bottom = 88.dp)
        )
    }
}
