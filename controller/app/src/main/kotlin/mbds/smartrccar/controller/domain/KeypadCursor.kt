package mbds.smartrccar.controller.domain

/** A press on the pad, in the terms a screen cares about. */
enum class PadKey { Up, Down, Left, Right, Confirm, Cancel }

/** What a key of the pairing keypad does when it is pressed. */
sealed interface KeypadKey {
    data class Digit(val value: Char) : KeypadKey

    data object Clear : KeypadKey

    data object Confirm : KeypadKey
}

/**
 * Where the gamepad is pointing on the pairing keypad.
 *
 * It walks the grid the design already draws rather than a list of its own,
 * so a driver with a pad and a driver with a thumb look at the same screen.
 */
data class KeypadCursor(val row: Int = 0, val column: Int = 0) {

    init {
        require(row in 0 until ROWS) { "row out of the keypad: $row" }
        require(column in 0 until COLUMNS) { "column out of the keypad: $column" }
    }

    val key: KeypadKey get() = GRID[row][column]

    fun isAt(row: Int, column: Int): Boolean = this.row == row && this.column == column

    /** The edges hold rather than wrap: a pad that loops is a pad you overshoot. */
    fun moved(direction: PadKey): KeypadCursor = when (direction) {
        PadKey.Up -> copy(row = (row - 1).coerceAtLeast(0))
        PadKey.Down -> copy(row = (row + 1).coerceAtMost(ROWS - 1))
        PadKey.Left -> copy(column = (column - 1).coerceAtLeast(0))
        PadKey.Right -> copy(column = (column + 1).coerceAtMost(COLUMNS - 1))
        PadKey.Confirm, PadKey.Cancel -> this
    }

    companion object {
        const val ROWS = 4
        const val COLUMNS = 3

        private val GRID: List<List<KeypadKey>> =
            listOf("123", "456", "789").map { row -> row.map { KeypadKey.Digit(it) } } +
                listOf(listOf(KeypadKey.Clear, KeypadKey.Digit('0'), KeypadKey.Confirm))
    }
}
