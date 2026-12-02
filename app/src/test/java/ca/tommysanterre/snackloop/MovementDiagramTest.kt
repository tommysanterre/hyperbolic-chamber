package ca.tommysanterre.snackloop

import androidx.compose.ui.unit.IntSize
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

    @Test
    fun `panelSourceBounds excludes center divider for both panels`() {
        assertEquals(
            PanelSourceBounds(left = 0, width = 765, height = 1024),
            panelSourceBounds(imageWidth = 1536, imageHeight = 1024, panel = 0, split = 768)
        )
        assertEquals(
            PanelSourceBounds(left = 771, width = 765, height = 1024),
            panelSourceBounds(imageWidth = 1536, imageHeight = 1024, panel = 1, split = 768)
        )
    }

    @Test
    fun `fittedPanelSize preserves aspect ratio within square thumbnail bounds`() {
        assertEquals(
            IntSize(width = 90, height = 121),
            fittedPanelSize(sourceWidth = 765, sourceHeight = 1024, maxWidth = 121, maxHeight = 121)
        )
    }

    @Test
    fun `progressiveDownscaleSteps never downscales more than 2x per step`() {
        val steps = progressiveDownscaleSteps(
            sourceWidth = 765,
            sourceHeight = 1024,
            targetWidth = 90,
            targetHeight = 121
        )
        assertTrue("Expected multi-step downscale", steps.size >= 3)
        assertEquals(IntSize(90, 121), steps.last())

        var prevWidth = 765
        var prevHeight = 1024
        for (step in steps) {
            assertTrue("Width step exceeded 2x: $prevWidth -> ${step.width}", prevWidth <= step.width * 2)
            assertTrue("Height step exceeded 2x: $prevHeight -> ${step.height}", prevHeight <= step.height * 2)
            prevWidth = step.width
            prevHeight = step.height
        }
    }

    @Test
    fun `progressiveDownscaleSteps returns empty when source already fits target`() {
        assertEquals(
            emptyList<IntSize>(),
            progressiveDownscaleSteps(sourceWidth = 90, sourceHeight = 121, targetWidth = 90, targetHeight = 121)
        )
    }
}
