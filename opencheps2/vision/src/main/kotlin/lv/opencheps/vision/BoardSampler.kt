package lv.opencheps.vision

import android.graphics.Bitmap
import android.graphics.Rect
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Converts a calibrated, axis-aligned board into 64 independent image patches.
 * The outer 18% of every square is discarded to reduce grid lines and adjacent
 * square contamination. The returned patches are caller-owned bitmaps.
 */
object BoardSampler {
    const val DEFAULT_INSET_FRACTION = 0.18f
    const val DEFAULT_OUTPUT_SIZE = 64

    data class SquarePatch(
        val algebraic: String,
        val file: Int,
        val rank: Int,
        val sourceRect: Rect,
        val bitmap: Bitmap
    )

    fun sample(
        frame: Bitmap,
        geometry: BoardGeometry,
        outputSize: Int = DEFAULT_OUTPUT_SIZE,
        insetFraction: Float = DEFAULT_INSET_FRACTION
    ): List<SquarePatch> {
        require(outputSize >= 16) { "Patch size must be at least 16 pixels" }
        require(insetFraction in 0f..0.35f) { "Invalid square inset" }
        val b = geometry.bounds
        require(b.left >= 0f && b.top >= 0f &&
            b.right <= frame.width.toFloat() && b.bottom <= frame.height.toFloat()) {
            "Board bounds are outside the captured frame"
        }
        val squareW = b.width() / 8f
        val squareH = b.height() / 8f
        require(squareW >= 12f && squareH >= 12f) { "Board resolution is too small" }
        require(kotlin.math.abs(squareW - squareH) / max(squareW, squareH) <= 0.04f) {
            "Detected board is not square"
        }

        val result = ArrayList<SquarePatch>(64)
        for (rankFromTop in 0..7) {
            for (fileFromLeft in 0..7) {
                val left = b.left + fileFromLeft * squareW
                val top = b.top + rankFromTop * squareH
                val insetX = squareW * insetFraction
                val insetY = squareH * insetFraction
                val l = floor(left + insetX).toInt().coerceIn(0, frame.width - 1)
                val t = floor(top + insetY).toInt().coerceIn(0, frame.height - 1)
                val r = ceil(left + squareW - insetX).toInt().coerceIn(l + 1, frame.width)
                val bottom = ceil(top + squareH - insetY).toInt().coerceIn(t + 1, frame.height)
                val source = Rect(l, t, r, bottom)
                val patch = Bitmap.createBitmap(frame, l, t, source.width(), source.height())
                val resized = if (patch.width != outputSize || patch.height != outputSize) {
                    Bitmap.createScaledBitmap(patch, outputSize, outputSize, true).also {
                        if (it !== patch) patch.recycle()
                    }
                } else patch

                val file = if (geometry.fileAAtLeft) fileFromLeft else 7 - fileFromLeft
                val rank = if (geometry.rank1AtBottom) 7 - rankFromTop else rankFromTop
                val algebraic = "${('a'.code + file).toChar()}${rank + 1}"
                result += SquarePatch(algebraic, file, rank, source, resized)
            }
        }
        return result
    }

    fun release(patches: List<SquarePatch>) {
        patches.forEach { if (!it.bitmap.isRecycled) it.bitmap.recycle() }
    }
}
