package lv.opencheps.vision

import android.graphics.RectF
import lv.opencheps.chess.BoardPosition

/** Normalized board bounds in the captured frame, independent of screen pixels. */
data class BoardGeometry(
    val bounds: RectF,
    val fileAAtLeft: Boolean,
    val rank1AtBottom: Boolean,
    val confidence: Float
) {
    init { require(confidence in 0f..1f) }
}

/** Per-square classifier output. Probabilities are retained for confidence gating. */
data class SquarePrediction(
    val square: String,
    val pieceFen: Char?,
    val confidence: Float
) {
    init { require(confidence in 0f..1f) }
}

data class PositionObservation(
    val geometry: BoardGeometry,
    val squares: List<SquarePrediction>,
    val capturedAtMillis: Long
) {
    val hasAllSquares: Boolean get() = squares.size == 64
    val isConfident: Boolean get() =
        hasAllSquares && geometry.confidence >= 0.90f &&
            squares.all { it.confidence >= 0.90f }
}

interface BoardDetector {
    fun detect(frame: android.graphics.Bitmap): BoardGeometry?
}

interface PieceRecognizer {
    fun recognize(frame: android.graphics.Bitmap, geometry: BoardGeometry): PositionObservation
}

interface PositionReconciler {
    /** Returns null unless the observation can be reconciled with a legal move. */
    fun reconcile(previous: BoardPosition, observation: PositionObservation): BoardPosition?
}
