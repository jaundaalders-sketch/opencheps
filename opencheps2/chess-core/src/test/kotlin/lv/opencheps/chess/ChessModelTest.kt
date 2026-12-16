package lv.opencheps.chess

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ChessModelTest {
    @Test fun initialPositionHasCanonicalFen() {
        assertEquals(
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
            BoardPosition.initial().toFen()
        )
    }

    @Test fun parsesUciMoveAndPromotion() {
        assertEquals("e2e4", UciMove.parse("e2e4").toString())
        assertEquals("a7a8q", UciMove.parse("a7a8q").toString())
    }

    @Test fun rejectsInvalidUciMove() {
        assertFailsWith<IllegalArgumentException> { UciMove.parse("i2i4") }
    }
}
