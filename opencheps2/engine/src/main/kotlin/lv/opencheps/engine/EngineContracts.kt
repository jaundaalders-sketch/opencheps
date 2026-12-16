package lv.opencheps.engine

import lv.opencheps.chess.BoardPosition
import lv.opencheps.chess.UciMove

data class EngineLine(
    val multipv: Int,
    val scoreCentipawns: Int?,
    val mateIn: Int?,
    val moves: List<UciMove>
)

interface ChessEngine {
    suspend fun start()
    suspend fun analyse(position: BoardPosition, moveTimeMillis: Int, multiPv: Int): List<EngineLine>
    suspend fun stop()
}

/** UCI parser deliberately validates every move before exposing a PV to the UI. */
object UciParser {
    fun parsePv(tokens: List<String>): List<UciMove> =
        tokens.map { UciMove.parse(it) }
}
