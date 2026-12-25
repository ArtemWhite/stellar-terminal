package com.artemwhite.client.adapters.driving.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DecodeTextTest {

    @Test
    fun frameLengthMatchesTarget() {
        assertEquals(5, decodeFrame("abcde", elapsedMs = 0L).size)
        assertEquals(0, decodeFrame("", elapsedMs = 0L).size)
    }

    @Test
    fun whitespaceAndPunctuationSettleImmediately() {
        val frame = decodeFrame("a b,1!", elapsedMs = 0L)
        // Индексы: 'a'(0), ' '(1), 'b'(2), ','(3), '1'(4), '!'(5)
        assertEquals(DecodePhase.SETTLED, frame[1].phase) // пробел
        assertEquals(DecodePhase.SETTLED, frame[3].phase) // запятая
        assertEquals(DecodePhase.SETTLED, frame[5].phase) // восклицательный знак
    }

    @Test
    fun fullySettledTextEqualsTarget() {
        val target = "Объект 1P/Галлея"
        val doneAt = decodeDoneAtMs(target, staggerMs = 40, flashMs = 120, seed = 7)
        val frame = decodeFrame(target, elapsedMs = doneAt + 1000, staggerMs = 40, flashMs = 120, seed = 7)
        assertTrue(frame.all { it.phase == DecodePhase.SETTLED })
        assertEquals(target, frame.map { it.ch }.joinToString(""))
    }

    @Test
    fun doneAtIsZeroForPunctuationOnly() {
        assertEquals(0L, decodeDoneAtMs("   ,.! ", staggerMs = 40, flashMs = 120, seed = 0))
    }

    @Test
    fun digitsScrambleAsDrumOnly() {
        // Цифры «крутятся барабаном» 0–9: в фазе SCRAMBLE показываются только цифры.
        val scrambleChars = mutableListOf<Char>()
        for (elapsed in 0L..300L step 10L) {
            for (dc in decodeFrame("00000", elapsedMs = elapsed, staggerMs = 40, flashMs = 120, tickMs = 50, seed = 1)) {
                if (dc.phase == DecodePhase.SCRAMBLE) scrambleChars.add(dc.ch)
            }
        }
        assertTrue(scrambleChars.isNotEmpty())
        assertTrue(scrambleChars.all { it in '0'..'9' })
    }

    @Test
    fun frameIsDeterministicForSameSeed() {
        val a = decodeFrame("КИБЕР", elapsedMs = 123L, seed = 3)
        val b = decodeFrame("КИБЕР", elapsedMs = 123L, seed = 3)
        assertEquals(a, b)
    }
}
