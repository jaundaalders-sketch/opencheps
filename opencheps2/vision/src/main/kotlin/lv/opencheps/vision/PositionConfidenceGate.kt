package lv.opencheps.vision

/**
 * A position is publishable only after repeated, consistent high-confidence
 * observations. Low-confidence frames do not overwrite the last good state.
 */
class PositionConfidenceGate(
    private val minimumGeometryConfidence: Float = 0.90f,
    private val minimumSquareConfidence: Float = 0.90f,
    private val requiredStableFrames: Int = 3
) {
    init {
        require(minimumGeometryConfidence in 0f..1f)
        require(minimumSquareConfidence in 0f..1f)
        require(requiredStableFrames >= 1)
    }

    private var candidateSignature: String? = null
    private var candidateFrames: Int = 0

    data class Result(
        val accepted: Boolean,
        val stableFrames: Int,
        val reason: String
    )

    fun offer(observation: PositionObservation): Result {
        val invalid = ObservationValidator.validate(observation)
        if (invalid != null) return reset(invalid)
        if (observation.geometry.confidence < minimumGeometryConfidence) {
            return reset("Board geometry confidence below threshold")
        }
        if (observation.squares.any { it.confidence < minimumSquareConfidence }) {
            return reset("At least one square is uncertain")
        }

        val signature = observation.squares.sortedBy { it.square }
            .joinToString("|") { "${it.square}:${it.pieceFen ?: '.'}" }
        if (signature == candidateSignature) {
            candidateFrames++
        } else {
            candidateSignature = signature
            candidateFrames = 1
        }
        return Result(
            accepted = candidateFrames >= requiredStableFrames,
            stableFrames = candidateFrames,
            reason = if (candidateFrames >= requiredStableFrames) "Stable position" else "Waiting for stable frames"
        )
    }

    fun clear() {
        candidateSignature = null
        candidateFrames = 0
    }

    private fun reset(reason: String): Result {
        clear()
        return Result(false, 0, reason)
    }
}
