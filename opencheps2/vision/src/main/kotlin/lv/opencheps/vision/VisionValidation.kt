package lv.opencheps.vision

import android.graphics.Bitmap
import android.graphics.RectF

/** Rejects geometries that cannot safely describe a complete chess board. */
object BoardGeometryValidator {
    fun validate(geometry: BoardGeometry, frameWidth: Int, frameHeight: Int): String? {
        if (frameWidth <= 0 || frameHeight <= 0) return "Invalid frame dimensions"
        val b = geometry.bounds
        if (!b.left.isFinite() || !b.top.isFinite() ||
            !b.right.isFinite() || !b.bottom.isFinite()) return "Non-finite board bounds"
        if (b.left < 0f || b.top < 0f ||
            b.right > frameWidth || b.bottom > frameHeight) return "Board is outside frame"
        if (b.width() < 96f || b.height() < 96f) return "Board is too small"
        val ratio = b.width() / b.height()
        if (ratio !in 0.96f..1.04f) return "Board aspect ratio is not square"
        if (geometry.confidence < 0.75f) return "Board detection confidence is too low"
        return null
    }
}

/**
 * Stable square identity checks. Duplicate/missing squares must never be
 * silently converted into a board position.
 */
object ObservationValidator {
    private val expectedSquares = buildSet {
        for (rank in 1..8) for (file in 'a'..'h') add("$file$rank")
    }

    fun validate(observation: PositionObservation): String? {
        if (observation.squares.size != 64) return "Expected 64 square predictions"
        val names = observation.squares.map { it.square }
        if (names.toSet().size != 64) return "Duplicate square predictions"
        if (names.toSet() != expectedSquares) return "Missing or invalid square names"
        if (observation.squares.any { !it.confidence.isFinite() || it.confidence !in 0f..1f }) {
            return "Invalid square confidence"
        }
        if (observation.geometry.confidence < 0f || observation.geometry.confidence > 1f) {
            return "Invalid geometry confidence"
        }
        return null
    }
}

/** Utility to build geometry from normalized coordinates without leaking pixels. */
object NormalizedBoardGeometry {
    fun from(
        frameWidth: Int,
        frameHeight: Int,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        fileAAtLeft: Boolean,
        rank1AtBottom: Boolean,
        confidence: Float
    ): BoardGeometry {
        require(frameWidth > 0 && frameHeight > 0)
        require(left in 0f..1f && top in 0f..1f && right in 0f..1f && bottom in 0f..1f)
        require(left < right && top < bottom)
        return BoardGeometry(
            RectF(left * frameWidth, top * frameHeight, right * frameWidth, bottom * frameHeight),
            fileAAtLeft, rank1AtBottom, confidence
        )
    }
}
