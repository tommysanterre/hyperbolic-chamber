package ca.tommysanterre.snackloop

import org.junit.Assert.assertEquals
import org.junit.Test

class MovementRecordingTest {
    @Test
    fun `formatElapsedSpeech produces natural TalkBack phrases`() {
        assertEquals("0 seconds", formatElapsedSpeech(-5))
        assertEquals("0 seconds", formatElapsedSpeech(0))
        assertEquals("1 second", formatElapsedSpeech(1))
        assertEquals("45 seconds", formatElapsedSpeech(45))
        assertEquals("1 minute", formatElapsedSpeech(60))
        assertEquals("1 minute 1 second", formatElapsedSpeech(61))
        assertEquals("2 minutes 15 seconds", formatElapsedSpeech(135))
    }
}
