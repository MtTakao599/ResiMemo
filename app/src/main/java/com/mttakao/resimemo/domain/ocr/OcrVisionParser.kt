package com.mttakao.resimemo.domain.ocr

import com.google.mlkit.vision.text.Text

object OcrVisionParser {

    fun parse(text: Text): List<OcrVisionLine> {
        val lines = mutableListOf<OcrVisionLine>()
        text.textBlocks.forEachIndexed { blockIndex, block ->
            block.lines.forEachIndexed { lineIndex, line ->
                val rect = line.boundingBox ?: return@forEachIndexed
                val lineText = line.text.trim()
                if (lineText.isBlank()) return@forEachIndexed

                val elements = line.elements.mapNotNull { element ->
                    val elementRect = element.boundingBox ?: return@mapNotNull null
                    val elementText = element.text.trim()
                    if (elementText.isBlank()) return@mapNotNull null
                    OcrVisionElement(
                        text = elementText,
                        boundingBox = OcrBoundingBox.fromRect(
                            elementRect.left,
                            elementRect.top,
                            elementRect.right,
                            elementRect.bottom
                        )
                    )
                }

                lines.add(
                    OcrVisionLine(
                        text = lineText,
                        boundingBox = OcrBoundingBox.fromRect(
                            rect.left,
                            rect.top,
                            rect.right,
                            rect.bottom
                        ),
                        blockIndex = blockIndex,
                        lineIndex = lineIndex,
                        elements = elements
                    )
                )
            }
        }
        return lines
    }
}
