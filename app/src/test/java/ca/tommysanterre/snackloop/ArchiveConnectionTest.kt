package ca.tommysanterre.snackloop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ArchiveConnectionTest {
    private val token = "a".repeat(32)
    private val toronto = ZoneId.of("America/Toronto")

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

    @Test
    fun `builds strength, cardio, and daily snack records with standalone notes`() {
        val dayStart = ZonedDateTime.of(2026, 12, 6, 9, 0, 0, 0, toronto).toInstant().toEpochMilli()
        val strengthEnd = dayStart + 30 * 60_000L
        val cardioStart = ZonedDateTime.of(2026, 12, 6, 17, 0, 0, 0, toronto).toInstant().toEpochMilli()
        val cardioEnd = cardioStart + 30 * 60_000L
        val lateSnack = ZonedDateTime.of(2026, 12, 7, 1, 30, 0, 0, toronto).toInstant().toEpochMilli()

        val strengthSession = StrengthSession(
            id = 4,
            templateId = StrengthCatalog.strengthA.id,
            startedAt = dayStart,
            finishedAt = strengthEnd,
            note = "Felt solid"
        )
        val setLog = StrengthSetLog(
            id = 1,
            sessionId = 4,
            stepIndex = 0,
            exerciseId = "strength_squats",
            setNumber = 1,
            amount = 10,
            setting = "3s lower",
            completedAt = dayStart + 60_000L
        )
        val cardioSession = CardioSession(
            id = 2,
            source = CARDIO_SOURCE_MANUAL,
            activityType = "Treadmill",
            startedAt = cardioStart,
            endedAt = cardioEnd,
            durationMinutes = 30,
            avgBpm = 132,
            inclinePercent = "3%",
            speedSetting = "3.4 mph",
            effort = "Easy talk",
            note = "Zone 2"
        )
        val snack = Completion(id = 9, exerciseId = "dead_hang", amount = 30, completedAt = lateSnack)
        val standaloneNote = ExerciseNote(
            id = 3,
            exerciseId = "dead_hang",
            exerciseName = "Dead Hang",
            sessionId = null,
            note = "Grip felt fresh",
            createdAt = dayStart + 10 * 60_000L
        )

        val built = buildArchiveWorkouts(
            strengthSessions = listOf(strengthSession),
            strengthSetLogs = listOf(setLog),
            cardioSessions = listOf(cardioSession),
            completions = listOf(snack),
            exerciseNotes = listOf(standaloneNote),
            zone = toronto
        )

        assertEquals(listOf("strength", "cardio", "snack"), built.map { it.kind })
        assertEquals("strength-$dayStart-4", built[0].id)
        assertEquals("cardio-$cardioStart-2", built[1].id)
        // 01:30 on Dec 7 stays on Dec 6 workout day (4 AM boundary) alongside Dec 6 note.
        assertEquals("snack-2026-12-06", built[2].id)
        assertTrue(built[0].report!!.contains("[strength]"))
        assertTrue(built[1].report!!.contains("[cardio]"))
        assertTrue(built[1].report!!.contains("3% 3.4 mph Easy talk"))
        assertTrue(built[2].report!!.contains("[snacks]"))
        assertTrue(built[2].report!!.contains("[notes]"))
        assertTrue(built[2].report!!.contains("Grip felt fresh"))
    }

    @Test
    fun `plans edits with bumped revision, skips unchanged records, and withdraws deleted records`() {
        val cardioStart = ZonedDateTime.of(2026, 12, 6, 17, 0, 0, 0, toronto).toInstant().toEpochMilli()
        val cardioEnd = cardioStart + 30 * 60_000L
        val original = CardioSession(
            id = 2,
            source = CARDIO_SOURCE_MANUAL,
            activityType = "Treadmill",
            startedAt = cardioStart,
            endedAt = cardioEnd,
            durationMinutes = 30
        )
        val firstBuild = buildArchiveWorkouts(emptyList(), emptyList(), listOf(original), emptyList(), emptyList(), toronto)
        val synced = firstBuild.associate {
            it.id to SyncedArchiveRecord(it.contentHash, it.revision, it.kind, it.startedAt, withdrawn = false)
        }

        // Unchanged record is skipped.
        assertEquals(emptyList<ArchiveWorkout>(), planArchiveUploads(firstBuild, synced))

        // Editing cardio details changes content hash and bumps revision even though endedAt is unchanged.
        val edited = original.copy(inclinePercent = "4%", note = "Added incline")
        val editedBuild = buildArchiveWorkouts(emptyList(), emptyList(), listOf(edited), emptyList(), emptyList(), toronto)
        val plannedEdit = planArchiveUploads(editedBuild, synced)
        assertEquals(1, plannedEdit.size)
        assertEquals(firstBuild[0].revision + 1L, plannedEdit[0].revision)
        assertTrue(plannedEdit[0].report!!.contains("Added incline"))

        // Deleting cardio plans a single withdrawal (report = null), then skips once withdrawn.
        val plannedWithdraw = planArchiveUploads(emptyList(), synced)
        assertEquals(1, plannedWithdraw.size)
        assertEquals(firstBuild[0].id, plannedWithdraw[0].id)
        assertEquals("cardio", plannedWithdraw[0].kind)
        assertNull(plannedWithdraw[0].report)
        assertEquals(firstBuild[0].revision + 1L, plannedWithdraw[0].revision)

        val withdrawnState = mapOf(
            plannedWithdraw[0].id to SyncedArchiveRecord(
                hash = plannedWithdraw[0].contentHash,
                revision = plannedWithdraw[0].revision,
                kind = plannedWithdraw[0].kind,
                startedAt = plannedWithdraw[0].startedAt,
                withdrawn = true
            )
        )
        assertEquals(emptyList<ArchiveWorkout>(), planArchiveUploads(emptyList(), withdrawnState))
    }

    @Test
    fun `validate returns field-specific errors for invalid address and token`() {
        val existing = ArchiveConnection("https://workouts.home.delkai.com", token)

        val httpInvalid = ArchiveConnection.validate("http://workouts.home.delkai.com", "short")
            as ArchiveConnectionValidation.Invalid
        assertTrue(httpInvalid.addressError!!.contains("https://"))
        assertTrue(httpInvalid.tokenError!!.contains("32–128"))

        val pathInvalid = ArchiveConnection.validate("https://workouts.home.delkai.com/v1", "bad token!")
            as ArchiveConnectionValidation.Invalid
        assertTrue(pathInvalid.addressError!!.contains("origin only"))
        assertTrue(pathInvalid.tokenError!!.contains("letters, numbers"))

        val userInfoInvalid = ArchiveConnection.validate("https://user@workouts.home.delkai.com", token)
            as ArchiveConnectionValidation.Invalid
        assertTrue(userInfoInvalid.addressError!!.contains("username"))
        assertNull(userInfoInvalid.tokenError)

        val changedOriginNeedsToken = ArchiveConnection.validate(
            origin = "https://other.home.delkai.com",
            token = "",
            existing = existing
        ) as ArchiveConnectionValidation.Invalid
        assertNull(changedOriginNeedsToken.addressError)
        assertTrue(changedOriginNeedsToken.tokenError!!.contains("new address"))

        val sameOriginKeepsToken = ArchiveConnection.validate(
            origin = "  https://WORKOUTS.home.delkai.com/  ",
            token = "   ",
            existing = existing
        ) as ArchiveConnectionValidation.Valid
        assertEquals(existing, sameOriginKeepsToken.connection)
    }

    @Test
    fun `formatArchiveSyncedStatus distinguishes same day and previous day`() {
        val synced = ZonedDateTime.of(2026, 12, 7, 15, 42, 5, 0, toronto).toInstant().toEpochMilli()
        val sameDayNow = ZonedDateTime.of(2026, 12, 7, 18, 0, 0, 0, toronto).toInstant().toEpochMilli()
        val nextDayNow = ZonedDateTime.of(2026, 12, 8, 9, 0, 0, 0, toronto).toInstant().toEpochMilli()

        assertEquals(
            "Synced today at 3:42:05 PM",
            formatArchiveSyncedStatus(synced, sameDayNow, toronto)
        )
        assertEquals(
            "Synced Dec 7, 3:42:05 PM",
            formatArchiveSyncedStatus(synced, nextDayNow, toronto)
        )
    }
}
