package ca.tommysanterre.snackloop

import android.app.Application
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

data class UiState(
    val completions: List<Completion> = emptyList(),
    val currentIndex: Int = 0,
    val snacksCompletedToday: Int = 0,
    val workoutDay: LocalDate = workoutDate(ZonedDateTime.now()),
    val strengthSessions: List<StrengthSession> = emptyList(),
    val strengthSetLogs: List<StrengthSetLog> = emptyList(),
    val exerciseNotes: List<ExerciseNote> = emptyList(),
    val activeStrength: ActiveStrengthSessionState? = null,
    val recommendedTemplate: StrengthTemplate = StrengthCatalog.strengthA,
    val lastPerformance: Map<String, ExerciseLastPerformance> = emptyMap(),
    val completedStrengthSessions: Int = 0,
    val cardioSessions: List<CardioSession> = emptyList(),
    val healthConnect: HealthConnectUiState = HealthConnectUiState(),
    val pendingTransformation: TransformationCelebration? = null,
    val storageUnavailable: Boolean = false
) {
    val superSaiyanUnlocked: Boolean get() = completedStrengthSessions > 0
    val hasAnyHistory: Boolean get() =
        completions.isNotEmpty() ||
            completedStrengthSessions > 0 ||
            exerciseNotes.isNotEmpty() ||
            cardioSessions.isNotEmpty()
}

sealed interface DatabaseGateState {
    data object Loading : DatabaseGateState
    data object Ready : DatabaseGateState
    data class WipeRequired(val pending: PendingDatabaseWipe) : DatabaseGateState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val storageUnavailable = MutableStateFlow(false)
    private val pendingTransformation = MutableStateFlow<TransformationCelebration?>(null)
    private val _databaseGate = MutableStateFlow<DatabaseGateState>(DatabaseGateState.Loading)
    val databaseGate: StateFlow<DatabaseGateState> = _databaseGate.asStateFlow()
    private val databaseFlow = MutableStateFlow<SnackLoopDatabase?>(null)
    private val _updateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()
    private val _updateMessage = MutableStateFlow<String?>(null)
    val updateMessage: StateFlow<String?> = _updateMessage.asStateFlow()
    private var updateCheckStarted = false
    private var activeUpdate: AvailableUpdate? = null
    private var updateJob: Job? = null
    private val healthConnectState = MutableStateFlow(
        HealthConnectUiState(availability = HealthConnectCardioSync.availability(application))
    )
    private val completionDao: CompletionDao? get() = databaseFlow.value?.completionDao()
    private val strengthDao: StrengthDao? get() = databaseFlow.value?.strengthDao()
    private val exerciseNoteDao: ExerciseNoteDao? get() = databaseFlow.value?.exerciseNoteDao()
    private val cardioDao: CardioDao? get() = databaseFlow.value?.cardioDao()

    init {
        initializeDatabase()
    }

    private fun initializeDatabase() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                openDatabaseSafely(getApplication())
            }
            when (result) {
                is DatabaseOpenResult.Ready -> {
                    storageUnavailable.value = false
                    databaseFlow.value = result.database
                    _databaseGate.value = DatabaseGateState.Ready
                    reconcileArchive(ExistingWorkPolicy.REPLACE)
                }
                is DatabaseOpenResult.WipeRequired -> {
                    databaseFlow.value = null
                    _databaseGate.value = DatabaseGateState.WipeRequired(result.pending)
                }
                is DatabaseOpenResult.Unavailable -> {
                    databaseFlow.value = null
                    reportStorageFailure(result.error)
                    _databaseGate.value = DatabaseGateState.Ready
                }
            }
        }
    }

    fun markPendingWipeLogExported(statusNote: String) {
        val current = _databaseGate.value as? DatabaseGateState.WipeRequired ?: return
        _databaseGate.value = DatabaseGateState.WipeRequired(
            current.pending.copy(
                hasExported = true,
                exportStatusNote = statusNote
            )
        )
    }

    fun confirmDatabaseWipe() {
        val current = _databaseGate.value as? DatabaseGateState.WipeRequired ?: return
        if (current.pending.isWiping) return
        _databaseGate.value = DatabaseGateState.WipeRequired(
            current.pending.copy(isWiping = true, errorMessage = null)
        )
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    wipeAndReopenDatabase(getApplication())
                }
            }.onSuccess { freshDb ->
                storageUnavailable.value = false
                databaseFlow.value = freshDb
                _databaseGate.value = DatabaseGateState.Ready
                _updateMessage.value = "App data wiped. Ready to train."
            }.onFailure { error ->
                Log.e(TAG, "Failed to wipe and reopen database", error)
                _databaseGate.value = DatabaseGateState.WipeRequired(
                    current.pending.copy(
                        isWiping = false,
                        errorMessage = "Couldn't reset app storage. Try restarting the app."
                    )
                )
            }
        }
    }

    private val localDate = flow {
        while (true) {
            val zone = ZoneId.systemDefault()
            val now = ZonedDateTime.now(zone)
            emit(workoutDate(now))
            val nextDay = nextWorkoutDayStart(now)
            delay(Duration.between(now, nextDay).toMillis().coerceIn(1_000, 60_000))
        }
    }

    private val history = databaseFlow.flatMapLatest { db ->
        db?.completionDao()?.observeAll()
            ?.catch {
                reportStorageFailure(it)
                emit(emptyList())
            }
            ?: flowOf(emptyList())
    }

    private val strengthSessions = databaseFlow.flatMapLatest { db ->
        db?.strengthDao()?.observeSessions()
            ?.catch {
                reportStorageFailure(it)
                emit(emptyList())
            }
            ?: flowOf(emptyList())
    }

    private val strengthSetLogs = databaseFlow.flatMapLatest { db ->
        db?.strengthDao()?.observeSetLogs()
            ?.catch {
                reportStorageFailure(it)
                emit(emptyList())
            }
            ?: flowOf(emptyList())
    }

    private val exerciseNotes = databaseFlow.flatMapLatest { db ->
        db?.exerciseNoteDao()?.observeAll()
            ?.catch {
                reportStorageFailure(it)
                emit(emptyList())
            }
            ?: flowOf(emptyList())
    }

    private val cardioSessions = databaseFlow.flatMapLatest { db ->
        db?.cardioDao()?.observeAll()
            ?.catch {
                reportStorageFailure(it)
                emit(emptyList())
            }
            ?: flowOf(emptyList())
    }

    private val snackAndDate = combine(history, localDate) { completions, today ->
        completions to today
    }

    private val strengthAndNotes = combine(strengthSessions, strengthSetLogs, exerciseNotes) { sessions, logs, notes ->
        Triple(sessions, logs, notes)
    }

    private val cardioData = combine(cardioSessions, healthConnectState) { sessions, hc ->
        sessions to hc
    }

    val state = combine(
        snackAndDate,
        strengthAndNotes,
        cardioData,
        pendingTransformation,
        storageUnavailable
    ) { (completions, today), (sessions, logs, notes), (cardio, hc), celebration, unavailable ->
        val zone = ZoneId.systemDefault()
        val rotation = rotationState(completions, today, zone)
        val active = activeStrengthSessionState(sessions, logs)
        val recommended = recommendedNextTemplate(sessions)
        val lastPerf = lastPerformanceByExercise(sessions, logs)
        val completedStrength = sessions.count { it.finishedAt != null }
        UiState(
            completions = completions,
            currentIndex = rotation.currentIndex,
            snacksCompletedToday = rotation.completedOnDate,
            workoutDay = today,
            strengthSessions = sessions,
            strengthSetLogs = logs,
            exerciseNotes = notes,
            activeStrength = active,
            recommendedTemplate = recommended,
            lastPerformance = lastPerf,
            completedStrengthSessions = completedStrength,
            cardioSessions = cardio,
            healthConnect = hc,
            pendingTransformation = celebration,
            storageUnavailable = unavailable
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    fun complete(amount: Int) {
        if (amount < 0) return
        viewModelScope.launch {
            runCatching {
                completionDao?.insert(
                    Completion(exerciseId = RoutineCatalog.exerciseAt(state.value.currentIndex).id, amount = amount)
                ) ?: error("Completion storage is unavailable")
                reconcileArchive(ExistingWorkPolicy.APPEND_OR_REPLACE)
            }.onFailure(::reportStorageFailure)
        }
    }

    fun undo() = viewModelScope.launch {
        runCatching {
            val availableDao = completionDao ?: error("Completion storage is unavailable")
            availableDao.last()?.let {
                availableDao.delete(it)
                reconcileArchive(ExistingWorkPolicy.APPEND_OR_REPLACE)
            }
        }.onFailure(::reportStorageFailure)
    }

    fun startStrengthSession(templateId: String) = viewModelScope.launch {
        if (StrengthCatalog.templateForId(templateId) == null) return@launch
        runCatching {
            val dao = strengthDao ?: error("Strength storage is unavailable")
            if (state.value.activeStrength != null) return@launch
            dao.insertSession(StrengthSession(templateId = templateId))
        }.onFailure(::reportStorageFailure)
    }

    fun beginStrengthWorkingSets() {
        val active = state.value.activeStrength ?: return
        if (active.logs.isNotEmpty()) return
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch {
            runCatching {
                val dao = strengthDao ?: error("Strength storage is unavailable")
                dao.updateSessionStart(active.session.id, nowMs)
            }.onFailure(::reportStorageFailure)
        }
    }

    fun recordStrengthSet(amount: Int, setting: String) {
        if (amount < 0) return
        val active = state.value.activeStrength ?: return
        val step = active.currentStep ?: return
        val nowMs = System.currentTimeMillis()
        val needsStartReset = active.logs.isEmpty() && (nowMs - active.session.startedAt) > MAX_PRE_FIRST_SET_MS
        viewModelScope.launch {
            runCatching {
                val dao = strengthDao ?: error("Strength storage is unavailable")
                if (needsStartReset) {
                    dao.updateSessionStart(active.session.id, nowMs - DEFAULT_FIRST_SET_MS)
                }
                dao.insertSetLog(
                    StrengthSetLog(
                        sessionId = active.session.id,
                        stepIndex = step.stepIndex,
                        exerciseId = step.exercise.id,
                        setNumber = step.setNumber,
                        amount = amount,
                        setting = setting.ifBlank { step.exercise.defaultSetting },
                        completedAt = nowMs
                    )
                )
            }.onFailure(::reportStorageFailure)
        }
    }

    fun undoStrengthSet() {
        val active = state.value.activeStrength ?: return
        viewModelScope.launch {
            runCatching {
                val dao = strengthDao ?: error("Strength storage is unavailable")
                dao.lastSetLogForSession(active.session.id)?.let { dao.deleteSetLog(it) }
            }.onFailure(::reportStorageFailure)
        }
    }

    fun abandonStrengthSession() {
        val active = state.value.activeStrength ?: return
        viewModelScope.launch {
            runCatching {
                val dao = strengthDao ?: error("Strength storage is unavailable")
                dao.abandonSession(active.session.id)
            }.onFailure(::reportStorageFailure)
        }
    }

    fun finishStrengthSession(note: String) {
        val currentState = state.value
        val active = currentState.activeStrength ?: return
        val wasUnlocked = currentState.superSaiyanUnlocked
        val nowMs = System.currentTimeMillis()
        val durationMin = estimateStrengthSessionDurationMinutes(
            session = active.session,
            logs = active.logs,
            endMs = nowMs
        )
        viewModelScope.launch {
            runCatching {
                val dao = strengthDao ?: error("Strength storage is unavailable")
                dao.finishSession(active.session.id, nowMs, note)
                pendingTransformation.value = TransformationCelebration(
                    templateId = active.template.id,
                    templateName = active.template.name,
                    completedSets = active.completedSetsCount,
                    totalSets = active.steps.size,
                    durationMinutes = durationMin,
                    newlyUnlockedSuperSaiyan = !wasUnlocked
                )
                reconcileArchive(ExistingWorkPolicy.APPEND_OR_REPLACE)
            }.onFailure(::reportStorageFailure)
        }
    }

    private fun reconcileArchive(policy: ExistingWorkPolicy) = viewModelScope.launch(Dispatchers.IO) {
        runCatching { ArchiveSync.schedule(getApplication(), policy) }
            .onFailure { Log.w(TAG, "Could not schedule workout archive sync", it) }
    }

    fun dismissTransformation() {
        pendingTransformation.value = null
    }

    fun addExerciseNote(
        exerciseId: String,
        exerciseName: String,
        note: String,
        sessionId: Long? = null,
        setting: String = ""
    ) {
        val trimmed = note.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                val dao = exerciseNoteDao ?: error("Exercise note storage is unavailable")
                dao.insert(
                    ExerciseNote(
                        exerciseId = exerciseId,
                        exerciseName = exerciseName,
                        sessionId = sessionId,
                        setting = setting.trim(),
                        note = trimmed
                    )
                )
                if (sessionId == null) reconcileArchive(ExistingWorkPolicy.APPEND_OR_REPLACE)
            }.onFailure(::reportStorageFailure)
        }
    }

    fun refreshHealthConnect(autoSync: Boolean) {
        viewModelScope.launch {
            val appContext = getApplication<Application>()
            val availability = HealthConnectCardioSync.availability(appContext)
            val hasPermissions = if (availability == HealthConnectAvailability.AVAILABLE) {
                runCatching { HealthConnectCardioSync.hasCorePermissions(appContext) }.getOrDefault(false)
            } else {
                false
            }
            healthConnectState.value = healthConnectState.value.copy(
                availability = availability,
                hasPermissions = hasPermissions
            )
            if (autoSync && availability == HealthConnectAvailability.AVAILABLE && hasPermissions) {
                syncHealthConnectInternal()
            }
        }
    }

    fun syncHealthConnect() {
        viewModelScope.launch {
            syncHealthConnectInternal()
        }
    }

    private suspend fun syncHealthConnectInternal() {
        if (healthConnectState.value.isSyncing) return
        val dao = cardioDao ?: return
        val appContext = getApplication<Application>()
        val availability = HealthConnectCardioSync.availability(appContext)
        if (availability != HealthConnectAvailability.AVAILABLE) {
            healthConnectState.value = healthConnectState.value.copy(
                availability = availability,
                hasPermissions = false
            )
            return
        }
        val hasPermissions = runCatching {
            HealthConnectCardioSync.hasCorePermissions(appContext)
        }.getOrDefault(false)
        if (!hasPermissions) {
            healthConnectState.value = healthConnectState.value.copy(
                availability = availability,
                hasPermissions = false
            )
            return
        }

        healthConnectState.value = healthConnectState.value.copy(
            availability = availability,
            hasPermissions = true,
            isSyncing = true
        )

        runCatching {
            val records = HealthConnectCardioSync.readRecentCardioSessions(appContext)
            var importedCount = 0
            for (record in records) {
                val existing = dao.findByExternalId(record.externalId)
                if (existing == null) {
                    val insertedId = dao.insert(
                        CardioSession(
                            externalId = record.externalId,
                            source = CARDIO_SOURCE_HEALTH_CONNECT,
                            activityType = record.activityType,
                            title = record.title,
                            startedAt = record.startedAt,
                            endedAt = record.endedAt,
                            durationMinutes = record.durationMinutes,
                            avgBpm = record.avgBpm,
                            maxBpm = record.maxBpm,
                            distanceMeters = record.distanceMeters,
                            caloriesKcal = record.caloriesKcal
                        )
                    )
                    if (insertedId != -1L) importedCount++
                } else {
                    dao.updateFromSync(
                        externalId = record.externalId,
                        activityType = record.activityType,
                        title = record.title,
                        startedAt = record.startedAt,
                        endedAt = record.endedAt,
                        durationMinutes = record.durationMinutes,
                        avgBpm = record.avgBpm,
                        maxBpm = record.maxBpm,
                        distanceMeters = record.distanceMeters,
                        caloriesKcal = record.caloriesKcal
                    )
                }
            }
            val message = when {
                importedCount == 1 -> "Imported 1 new session from Health Connect"
                importedCount > 1 -> "Imported $importedCount new sessions from Health Connect"
                records.isEmpty() -> "Connected · No cardio workouts found in the last 30 days"
                else -> "Up to date · Checked ${records.size} watch ${if (records.size == 1) "session" else "sessions"}"
            }
            healthConnectState.value = healthConnectState.value.copy(
                isSyncing = false,
                lastSyncMessage = message
            )
            if (records.isNotEmpty()) reconcileArchive(ExistingWorkPolicy.APPEND_OR_REPLACE)
        }.onFailure { error ->
            Log.e(TAG, "Health Connect sync failed", error)
            healthConnectState.value = healthConnectState.value.copy(
                isSyncing = false,
                lastSyncMessage = "Sync failed — check Health Connect permissions"
            )
        }
    }

    fun updateCardioDetails(
        sessionId: Long,
        speedSetting: String,
        inclinePercent: String,
        effort: String,
        note: String
    ) {
        viewModelScope.launch {
            runCatching {
                val dao = cardioDao ?: error("Cardio storage is unavailable")
                dao.updateDetails(
                    sessionId = sessionId,
                    speedSetting = speedSetting.trim(),
                    inclinePercent = inclinePercent.trim(),
                    effort = effort.trim(),
                    note = note.trim()
                )
                reconcileArchive(ExistingWorkPolicy.APPEND_OR_REPLACE)
            }.onFailure(::reportStorageFailure)
        }
    }

    fun addManualCardioSession(
        activityType: String,
        durationMinutes: Int,
        avgBpm: Int?,
        speedSetting: String,
        inclinePercent: String,
        effort: String,
        note: String
    ) {
        if (durationMinutes <= 0) return
        val endedAt = System.currentTimeMillis()
        val startedAt = endedAt - durationMinutes * 60_000L
        viewModelScope.launch {
            runCatching {
                val dao = cardioDao ?: error("Cardio storage is unavailable")
                dao.insert(
                    CardioSession(
                        externalId = null,
                        source = CARDIO_SOURCE_MANUAL,
                        activityType = activityType.ifBlank { "Treadmill" },
                        startedAt = startedAt,
                        endedAt = endedAt,
                        durationMinutes = durationMinutes,
                        avgBpm = avgBpm,
                        speedSetting = speedSetting.trim(),
                        inclinePercent = inclinePercent.trim(),
                        effort = effort.trim(),
                        note = note.trim()
                    )
                )
                reconcileArchive(ExistingWorkPolicy.APPEND_OR_REPLACE)
            }.onFailure(::reportStorageFailure)
        }
    }

    fun deleteCardioSession(sessionId: Long) {
        viewModelScope.launch {
            runCatching {
                val dao = cardioDao ?: error("Cardio storage is unavailable")
                dao.deleteById(sessionId)
                reconcileArchive(ExistingWorkPolicy.APPEND_OR_REPLACE)
            }.onFailure(::reportStorageFailure)
        }
    }

    fun checkForAppUpdate() {
        if (updateCheckStarted) return
        updateCheckStarted = true
        viewModelScope.launch {
            val app = getApplication<Application>()
            val update = checkForUpdate(app)
            if (update == null) {
                withContext(Dispatchers.IO) { cleanupCachedUpdateApks(app) }
                return@launch
            }
            activeUpdate = update
            withContext(Dispatchers.IO) {
                cleanupCachedUpdateApks(app, keepFileName = cachedApkFileName(update.version))
            }
            if (update.canInstallInApp &&
                consumePendingInstallPermission(app, update.version) &&
                canRequestPackageInstalls(app)
            ) {
                startInAppUpdate(update)
            } else {
                _updateState.value = AppUpdateUiState.Available(update)
            }
        }
    }

    fun requestAppUpdate(update: AvailableUpdate) {
        activeUpdate = update
        val app = getApplication<Application>()
        if (!update.canInstallInApp) return
        if (!canRequestPackageInstalls(app)) {
            _updateState.value = AppUpdateUiState.PermissionNeeded(update)
            return
        }
        startInAppUpdate(update)
    }

    fun onInstallPermissionSettingsOpened(update: AvailableUpdate) {
        activeUpdate = update
        markPendingInstallPermission(getApplication(), update.version)
    }

    fun onInstallPermissionResult() {
        val current = _updateState.value as? AppUpdateUiState.PermissionNeeded ?: return
        val app = getApplication<Application>()
        clearPendingInstallPermission(app)
        if (canRequestPackageInstalls(app)) {
            startInAppUpdate(current.update)
        } else {
            _updateState.value = AppUpdateUiState.PermissionNeeded(
                update = current.update,
                retryAfterSettings = true
            )
        }
    }

    fun cancelAppUpdate() {
        updateJob?.cancel()
        updateJob = null
        val app = getApplication<Application>()
        clearPendingInstallPermission(app)
        val current = _updateState.value
        if (current is AppUpdateUiState.AwaitingConfirmation) {
            abandonInstallSession(app, current.sessionId)
        }
        _updateState.value = AppUpdateUiState.Idle
    }

    fun dismissUpdatePrompt() {
        if (_updateState.value is AppUpdateUiState.Available ||
            _updateState.value is AppUpdateUiState.PermissionNeeded ||
            _updateState.value is AppUpdateUiState.Failed
        ) {
            clearPendingInstallPermission(getApplication())
            _updateState.value = AppUpdateUiState.Idle
        }
    }

    fun onPackageInstallResult(result: PackageInstallResult) {
        val app = getApplication<Application>()
        when (result) {
            is PackageInstallResult.PendingUserAction -> {
                val update = activeUpdate
                if (update != null &&
                    (_updateState.value is AppUpdateUiState.Staging ||
                        _updateState.value is AppUpdateUiState.AwaitingConfirmation)
                ) {
                    _updateState.value = AppUpdateUiState.AwaitingConfirmation(update, result.sessionId)
                }
            }
            is PackageInstallResult.Success -> {
                updateJob?.cancel()
                updateJob = null
                clearPendingInstallPermission(app)
                viewModelScope.launch(Dispatchers.IO) { cleanupCachedUpdateApks(app) }
                _updateState.value = AppUpdateUiState.Idle
                val version = installedVersionName(app)?.removePrefix("v")
                _updateMessage.value = if (version != null) "Updated to v$version" else "Update installed"
            }
            is PackageInstallResult.Cancelled -> {
                updateJob?.cancel()
                updateJob = null
                _updateState.value = AppUpdateUiState.Idle
                _updateMessage.value = "Update cancelled"
            }
            is PackageInstallResult.Failure -> {
                updateJob?.cancel()
                updateJob = null
                val update = activeUpdate
                if (update != null) {
                    _updateState.value = AppUpdateUiState.Failed(
                        update = update,
                        message = result.message,
                        offerLogExport = result.status == PackageInstaller.STATUS_FAILURE_CONFLICT
                    )
                } else {
                    _updateState.value = AppUpdateUiState.Idle
                    _updateMessage.value = result.message
                }
            }
        }
    }

    fun consumeUpdateMessage() {
        _updateMessage.value = null
    }

    private fun startInAppUpdate(update: AvailableUpdate) {
        activeUpdate = update
        updateJob?.cancel()
        val app = getApplication<Application>()
        updateJob = viewModelScope.launch {
            try {
                _updateState.value = AppUpdateUiState.Downloading(
                    update = update,
                    downloadedBytes = 0L,
                    totalBytes = update.apkSizeBytes
                )
                val apkFile = downloadUpdateApk(app, update) { downloaded, total ->
                    _updateState.value = AppUpdateUiState.Downloading(
                        update = update,
                        downloadedBytes = downloaded,
                        totalBytes = total
                    )
                }
                _updateState.value = AppUpdateUiState.Staging(update)
                val sessionId = commitPackageInstall(app, apkFile)
                if (_updateState.value is AppUpdateUiState.Staging) {
                    _updateState.value = AppUpdateUiState.AwaitingConfirmation(update, sessionId)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Log.e(TAG, "In-app update failed", error)
                _updateState.value = AppUpdateUiState.Failed(
                    update = update,
                    message = formatDownloadFailureMessage(error)
                )
            }
        }
    }

    private fun reportStorageFailure(error: Throwable) {
        Log.e(TAG, "Storage is unavailable", error)
        storageUnavailable.value = true
    }

    private companion object {
        const val TAG = "MainViewModel"
    }
}
