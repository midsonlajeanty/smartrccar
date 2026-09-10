package mbds.smartrccar.controller.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class KeypadCursorTest {

    @Test
    fun `it starts on the first digit`() {
        assertEquals(KeypadKey.Digit('1'), KeypadCursor().key)
    }

    @Test
    fun `walking the grid lands on the key the driver sees`() {
        val cursor = KeypadCursor().moved(PadKey.Down).moved(PadKey.Right)
        assertEquals(KeypadKey.Digit('5'), cursor.key)
    }

    @Test
    fun `the bottom row is clear, zero and confirm`() {
        val bottom = KeypadCursor(row = 3)
        assertEquals(KeypadKey.Clear, bottom.key)
        assertEquals(KeypadKey.Digit('0'), bottom.moved(PadKey.Right).key)
        assertEquals(KeypadKey.Confirm, bottom.moved(PadKey.Right).moved(PadKey.Right).key)
    }

    @Test
    fun `the edges hold instead of wrapping`() {
        assertEquals(KeypadCursor(), KeypadCursor().moved(PadKey.Up).moved(PadKey.Left))
        val corner = KeypadCursor(row = 3, column = 2)
        assertEquals(corner, corner.moved(PadKey.Down).moved(PadKey.Right))
    }

    @Test
    fun `pressing a key moves nothing`() {
        val cursor = KeypadCursor(row = 1, column = 1)
        assertEquals(cursor, cursor.moved(PadKey.Confirm))
        assertEquals(cursor, cursor.moved(PadKey.Cancel))
    }

    @Test
    fun `a cursor outside the keypad cannot be built`() {
        assertFailsWith<IllegalArgumentException> { KeypadCursor(row = 4) }
        assertFailsWith<IllegalArgumentException> { KeypadCursor(column = -1) }
    }
}
