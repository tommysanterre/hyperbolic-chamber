package ca.tommysanterre.snackloop

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class HealthConnectUiState(
    val availability: HealthConnectAvailability = HealthConnectAvailability.UNAVAILABLE,
    val hasPermissions: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncMessage: String? = null
)

data class SyncedCardioRecord(
    val externalId: String,
    val activityType: String,
    val title: String,
    val startedAt: Long,
    val endedAt: Long,
    val durationMinutes: Int,
    val avgBpm: Int?,
    val maxBpm: Int?,
    val distanceMeters: Int?,
    val caloriesKcal: Int?
)

object HealthConnectCardioSync {
    const val PROVIDER_PACKAGE_NAME = "com.google.android.apps.healthdata"

    private val exercisePermission = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    private val heartRatePermission = HealthPermission.getReadPermission(HeartRateRecord::class)
    private val distancePermission = HealthPermission.getReadPermission(DistanceRecord::class)
    private val caloriesPermission = HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)

    /** Permissions requested when the user taps Connect Health Connect. */
    val requestedPermissions: Set<String> = setOf(
        exercisePermission,
        heartRatePermission,
        distancePermission,
        caloriesPermission
    )

    /** Minimum permissions required to read watch cardio sessions and BPM. */
    val corePermissions: Set<String> = setOf(
        exercisePermission,
        heartRatePermission
    )

    fun availability(context: Context): HealthConnectAvailability =
        when (HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE_NAME)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }

    fun providerInstallIntent(): Intent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("market://details?id=$PROVIDER_PACKAGE_NAME&url=healthconnect%3A%2F%2Fonboarding")
    ).apply {
        setPackage("com.android.vending")
        putExtra("overlay", true)
        putExtra("callerId", "ca.tommysanterre.snackloop")
    }

    suspend fun grantedPermissions(context: Context): Set<String> {
        if (availability(context) != HealthConnectAvailability.AVAILABLE) return emptySet()
        val client = HealthConnectClient.getOrCreate(context)
        return client.permissionController.getGrantedPermissions()
    }

    suspend fun hasCorePermissions(context: Context): Boolean =
        grantedPermissions(context).containsAll(corePermissions)

    /**
     * Reads cardio exercise sessions from the last 30 days in Health Connect and enriches each
     * with heart rate, distance, and calories recorded during the session's time window.
     */
    suspend fun readRecentCardioSessions(
        context: Context,
        lookbackDays: Long = 30L
    ): List<SyncedCardioRecord> {
        if (availability(context) != HealthConnectAvailability.AVAILABLE) return emptyList()
        val client = HealthConnectClient.getOrCreate(context)
        val granted = client.permissionController.getGrantedPermissions()
        if (!granted.containsAll(corePermissions)) return emptyList()

        val hasDistance = distancePermission in granted
        val hasCalories = caloriesPermission in granted

        val now = Instant.now()
        val start = now.minus(lookbackDays, ChronoUnit.DAYS)

        val exerciseSessions = mutableListOf<ExerciseSessionRecord>()
        var pageToken: String? = null
        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = ExerciseSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, now),
                    pageToken = pageToken
                )
            )
            exerciseSessions += response.records
            pageToken = response.pageToken
        } while (pageToken != null)

        val results = mutableListOf<SyncedCardioRecord>()
        for (session in exerciseSessions) {
            val startedAtMs = session.startTime.toEpochMilli()
            val endedAtMs = session.endTime.toEpochMilli()
            if (!shouldImportCardioSession(startedAtMs, endedAtMs)) continue
            val label = cardioLabelForHealthConnect(session.exerciseType, session.title) ?: continue

            val range = TimeRangeFilter.between(session.startTime, session.endTime)
            val metrics = buildSet {
                add(HeartRateRecord.BPM_AVG)
                add(HeartRateRecord.BPM_MAX)
                if (hasDistance) add(DistanceRecord.DISTANCE_TOTAL)
                if (hasCalories) add(TotalCaloriesBurnedRecord.ENERGY_TOTAL)
            }

            val aggregated = runCatching {
                client.aggregate(AggregateRequest(metrics = metrics, timeRangeFilter = range))
            }.getOrNull()

            var avgBpm = aggregated?.get(HeartRateRecord.BPM_AVG)?.toInt()
            var maxBpm = aggregated?.get(HeartRateRecord.BPM_MAX)?.toInt()

            // Fallback to raw HeartRateRecord samples if aggregate omitted BPM
            if (avgBpm == null || maxBpm == null) {
                val rawSummary = readRawHeartRateSummary(client, range)
                if (avgBpm == null) avgBpm = rawSummary?.avgBpm
                if (maxBpm == null) maxBpm = rawSummary?.maxBpm
            }

            val distanceMeters = if (hasDistance) {
                aggregated?.get(DistanceRecord.DISTANCE_TOTAL)?.inMeters?.roundToInt()?.takeIf { it > 0 }
            } else null

            val caloriesKcal = if (hasCalories) {
                aggregated?.get(TotalCaloriesBurnedRecord.ENERGY_TOTAL)?.inKilocalories?.roundToInt()?.takeIf { it > 0 }
            } else null

            results += SyncedCardioRecord(
                externalId = session.metadata.id,
                activityType = label,
                title = session.title?.trim().orEmpty(),
                startedAt = startedAtMs,
                endedAt = endedAtMs,
                durationMinutes = roundedDurationMinutes(startedAtMs, endedAtMs),
                avgBpm = avgBpm,
                maxBpm = maxBpm,
                distanceMeters = distanceMeters,
                caloriesKcal = caloriesKcal
            )
        }
        return results.sortedByDescending { it.startedAt }
    }

    private suspend fun readRawHeartRateSummary(
        client: HealthConnectClient,
        range: TimeRangeFilter
    ): HeartRateSummary? = runCatching {
        val samples = mutableListOf<Long>()
        var pageToken: String? = null
        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateRecord::class,
                    timeRangeFilter = range,
                    pageToken = pageToken
                )
            )
            response.records.forEach { record ->
                record.samples.forEach { sample ->
                    samples += sample.beatsPerMinute
                }
            }
            pageToken = response.pageToken
        } while (pageToken != null)
        summarizeHeartRateSamples(samples)
    }.getOrNull()
}
