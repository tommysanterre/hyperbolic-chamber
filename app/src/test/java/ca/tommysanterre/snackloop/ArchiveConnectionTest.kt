package ca.tommysanterre.snackloop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArchiveConnectionTest {
    private val token = "a".repeat(32)

    @Test
    fun `archive uses the chosen HTTPS origin and accepts a private port`() {
        assertEquals(
            ArchiveConnection("https://workouts.example.test:8443", token),
            ArchiveConnection.parse(" https://WORKOUTS.example.test:8443/ ", token)
        )
    }

    @Test
    fun `upload token is only used with a securely parsed origin`() {
        listOf(
            "http://workouts.example.test",
            "https://workouts.example.test:70000",
            "https://workouts.example.test@elsewhere.test",
            "https://workouts.example.test/path",
            "https://workouts.example.test/?redirect=elsewhere.test",
            "https://workouts.example.test#fragment"
        ).forEach { assertNull(it, ArchiveConnection.parse(it, token)) }
        assertNull(ArchiveConnection.parse("https://workouts.example.test", "short"))
    }
}
