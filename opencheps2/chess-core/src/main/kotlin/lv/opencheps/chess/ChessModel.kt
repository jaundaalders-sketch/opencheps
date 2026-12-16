package lv.opencheps.chess

enum class Side {
    WHITE, BLACK;
    fun opposite(): Side = if (this == WHITE) BLACK else WHITE
}

enum class PieceType(val fen: Char) {
    KING('k'), QUEEN('q'), ROOK('r'), BISHOP('b'), KNIGHT('n'), PAWN('p')
}

data class Piece(val side: Side, val type: PieceType) {
    fun fenChar(): Char = if (side == Side.WHITE) type.fen.uppercaseChar() else type.fen
}

data class Square(val file: Int, val rank: Int) {
    init {
        require(file in 0..7 && rank in 0..7) { "Square must be on the board" }
    }
    override fun toString(): String = "${('a'.code + file).toChar()}${rank + 1}"

    companion object {
        fun parse(value: String): Square {
            require(value.length == 2)
            val file = value[0] - 'a'
            val rank = value[1] - '1'
            return Square(file, rank)
        }
    }
}

data class UciMove(val from: Square, val to: Square, val promotion: PieceType? = null) {
    override fun toString(): String = from.toString() + to.toString() +
        (promotion?.fen?.toString() ?: "")

    companion object {
        private val pattern = Regex("^[a-h][1-8][a-h][1-8][qrbn]?$")
        fun parse(value: String): UciMove {
            require(pattern.matches(value)) { "Invalid UCI move: $value" }
            val promotion = value.getOrNull(4)?.let { c ->
                PieceType.entries.first { it.fen == c }
            }
            return UciMove(Square.parse(value.substring(0, 2)),
                Square.parse(value.substring(2, 4)), promotion)
        }
    }
}

/**
 * Immutable board snapshot. Rank 0 is White's first rank; file 0 is column a.
 * FEN rights are explicit state, never guessed from a screenshot.
 */
data class BoardPosition(
    val pieces: Map<Square, Piece>,
    val sideToMove: Side = Side.WHITE,
    val castling: String = "KQkq",
    val enPassant: Square? = null,
    val halfmoveClock: Int = 0,
    val fullmoveNumber: Int = 1
) {
    fun toFen(): String {
        val placement = (7 downTo 0).joinToString("/") { rank ->
            var empty = 0
            buildString {
                for (file in 0..7) {
                    val piece = pieces[Square(file, rank)]
                    if (piece == null) empty++ else {
                        if (empty > 0) append(empty)
                        empty = 0
                        append(piece.fenChar())
                    }
                }
                if (empty > 0) append(empty)
            }
        }
        return listOf(
            placement,
            if (sideToMove == Side.WHITE) "w" else "b",
            castling.ifEmpty { "-" },
            enPassant?.toString() ?: "-",
            halfmoveClock.toString(),
            fullmoveNumber.toString()
        ).joinToString(" ")
    }

    companion object {
        fun initial(): BoardPosition {
            val board = mutableMapOf<Square, Piece>()
            val back = listOf(PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP,
                PieceType.QUEEN, PieceType.KING, PieceType.BISHOP,
                PieceType.KNIGHT, PieceType.ROOK)
            for (file in 0..7) {
                board[Square(file, 0)] = Piece(Side.WHITE, back[file])
                board[Square(file, 1)] = Piece(Side.WHITE, PieceType.PAWN)
                board[Square(file, 6)] = Piece(Side.BLACK, PieceType.PAWN)
                board[Square(file, 7)] = Piece(Side.BLACK, back[file])
            }
            return BoardPosition(board)
        }
    }
}
