package ca.tommysanterre.snackloop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MovementDiagramTest {
    @Test
    fun `only completed strength sessions unlock super saiyan, never snacks`() {
        assertFalse(UiState().superSaiyanUnlocked)
        assertFalse(UiState(snacksCompletedToday = RoutineCatalog.exercises.size).superSaiyanUnlocked)
        assertTrue(UiState(completedStrengthSessions = 1).superSaiyanUnlocked)
    }

    @Test
    fun `every snack exercise has its own base-form artwork`() {
        val art = RoutineCatalog.exercises.map { exercise ->
            exercise.artwork.drawable(superSaiyan = false)
        }
        assertEquals(art.size, art.distinct().size)
    }

    @Test
    fun `snack exercises never transform into super saiyan mode`() {
        RoutineCatalog.exercises.forEach { exercise ->
            assertEquals(
                exercise.id,
                exercise.artwork.drawable(superSaiyan = false),
                exercise.artwork.drawable(superSaiyan = true)
            )
        }
    }
}
