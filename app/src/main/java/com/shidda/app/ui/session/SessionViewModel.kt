package com.shidda.app.ui.session

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shidda.app.data.db.Exercise
import com.shidda.app.data.db.GymSet
import com.shidda.app.data.db.SessionExercise
import com.shidda.app.data.db.WorkoutSession
import com.shidda.app.data.repository.LastPerformance
import com.shidda.app.data.repository.PrEvent
import com.shidda.app.data.repository.SessionExerciseSummary
import com.shidda.app.data.repository.SessionSummary
import com.shidda.app.data.repository.ShiddaRepository
import com.shidda.app.data.settings.SettingsRepository
import com.shidda.app.domain.RestTimer
import com.shidda.app.service.timer.RestTimerController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SessionUiState(
    val session: WorkoutSession? = null,
    val exercises: List<SessionExerciseSummary> = emptyList(),
    val activeExercises: List<Exercise> = emptyList(),
    /** Last completed performance per exercise id — shown beside inputs. */
    val lastPerformances: Map<Long, LastPerformance> = emptyMap(),
    /** Phase 5 — rest timer: end instant on elapsedRealtime, or null. */
    val restEndElapsedMs: Long? = null,
    val restRemainingSeconds: Long = 0,
    /** Phase 6 — live PR celebration (cleared when the dialog is dismissed). */
    val prEvent: PrEvent? = null,
    val prPhrase: String? = null,
    val isLoading: Boolean = true,
    val isFinished: Boolean = false,
    val savedRoutineId: Long? = null,
    val message: String? = null,
) {
    val isRestRunning: Boolean get() = restEndElapsedMs != null
}

/**
 * Phase 3 — live session.
 *
 * The golden rule: a session owns a COPY of its exercises. Reordering,
 * adding or removing exercises here never touches the saved routine.
 * The only way back is the explicit [applyToRoutine] call, offered on
 * the summary screen.
 *
 * Basic set entry lives here so a finished session has real executed
 * sets (needed for "save as routine" target_sets). Phase 4 adds the
 * smart logging (RPE/RIR, copy-previous, last-session display).
 */
class SessionViewModel(
    application: Application,
    private val repository: ShiddaRepository,
    private val sessionId: Long,
) : AndroidViewModel(application) {

    private val settings = SettingsRepository(application.applicationContext)
    private val restController = RestTimerController(application.applicationContext)
    private var restTickerJob: Job? = null

    private val _state = MutableStateFlow(SessionUiState())
    val state: StateFlow<SessionUiState> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            val session = repository.getSession(sessionId)
            val summary = repository.sessionSummary(sessionId)
            val exercises = summary?.exercises.orEmpty()
            val last = mutableMapOf<Long, LastPerformance>()
            for (item in exercises) {
                repository.lastPerformance(item.sessionExercise.exerciseId)?.let {
                    last[item.sessionExercise.exerciseId] = it
                }
            }
            _state.update {
                it.copy(
                    session = session,
                    exercises = exercises,
                    lastPerformances = last,
                    activeExercises = repository.activeExercises(),
                    isLoading = false,
                    isFinished = session?.isCompleted == true,
                )
            }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun addExercise(exerciseId: Long) {
        viewModelScope.launch {
            val sessionExerciseId = repository.addExerciseToSession(sessionId, exerciseId)
            // Start a free-session exercise with 3 empty sets to fill in.
            repeat(3) { repository.addSet(sessionExerciseId) }
            refresh()
        }
    }

    fun removeExercise(sessionExercise: SessionExercise) {
        viewModelScope.launch {
            repository.removeExerciseFromSession(sessionExercise.id)
            refresh()
        }
    }

    fun moveExercise(item: SessionExercise, up: Boolean) {
        viewModelScope.launch {
            val items = repository.sessionExercises(sessionId)
            val index = items.indexOfFirst { it.id == item.id }
            val swapWith = if (up) index - 1 else index + 1
            if (index < 0 || swapWith < 0 || swapWith >= items.size) return@launch
            val reordered = items.toMutableList().apply {
                val tmp = this[index]
                this[index] = this[swapWith]
                this[swapWith] = tmp
            }
            repository.reorderSessionExercises(sessionId, reordered.map { it.id })
            refresh()
        }
    }

    fun addSet(sessionExerciseId: Long) {
        viewModelScope.launch {
            repository.addSet(sessionExerciseId)
            refresh()
        }
    }

    fun deleteSet(setId: Long) {
        // Phase 6 (rule 1): find the exercise first, then recompute
        // its PRs after the delete so a broken record disappears.
        val exerciseId = _state.value.exercises
            .find { summary -> summary.sets.any { s -> s.id == setId } }
            ?.sessionExercise?.exerciseId
        viewModelScope.launch {
            repository.deleteSet(setId)
            exerciseId?.let { repository.recomputePrs(it) }
            refresh()
        }
    }

    /** Phase 4 — duplicate the previous set in this exercise (weight/reps/RPE/RIR). */
    fun copyPreviousSet(sessionExercise: SessionExercise) {
        viewModelScope.launch {
            val copied = repository.copyPreviousSet(sessionExercise.id)
            if (copied == null) {
                _state.update { it.copy(message = "لا توجد مجموعة سابقة لنسخها") }
            } else {
                refresh()
            }
        }
    }

    /** Phase 4 — copy the whole last session's sets for this exercise. */
    fun copyPreviousSession(sessionExercise: SessionExercise) {
        viewModelScope.launch {
            val count = repository.copyLastSessionSets(sessionExercise.id, sessionExercise.exerciseId)
            if (count == 0) {
                _state.update { it.copy(message = "لا توجد جلسة سابقة لهذا التمرين") }
            } else {
                _state.update { it.copy(message = "تم نسخ $count مجموعات من الجلسة السابقة") }
                refresh()
            }
        }
    }

    fun updateSet(set: GymSet) {
        viewModelScope.launch {
            repository.updateSet(set)
            // Phase 6 (rule 1): a corrected weight can break a PR.
            val exerciseId = _state.value.exercises
                .find { summary -> summary.sets.any { s -> s.id == set.id } }
                ?.sessionExercise?.exerciseId
            exerciseId?.let { repository.recomputePrs(it) }
            refresh()
        }
    }

    fun consumePrEvent() = _state.update { it.copy(prEvent = null, prPhrase = null) }

    /** Mark a set done / not done. Volume counts completed sets only. */
    fun toggleSetCompleted(set: GymSet) {
        val wasCompleted = set.isCompleted
        viewModelScope.launch {
            val updated = set.copy(
                isCompleted = !wasCompleted,
                completedAt = if (!wasCompleted) System.currentTimeMillis() else null,
            )
            repository.updateSet(updated)
            refresh()
            // Phase 6 — live PR detection when a set is completed.
            if (!wasCompleted) {
                val summary = _state.value.exercises
                    .find { it.sessionExercise.id == set.sessionExerciseId }
                val exerciseId = summary?.sessionExercise?.exerciseId
                val sessionId = _state.value.session?.id
                if (exerciseId != null && sessionId != null) {
                    val events = repository.checkNewPrs(updated, exerciseId, sessionId)
                    val first = events.firstOrNull()
                    if (first != null) {
                        val phrase = repository.randomPrPhrase()
                        _state.update { it.copy(prEvent = first, prPhrase = phrase) }
                    }
                }
            } else {
                // Un-completing a set can also break a PR — recompute.
                val exerciseId = _state.value.exercises
                    .find { it.sessionExercise.id == set.sessionExerciseId }
                    ?.sessionExercise?.exerciseId
                exerciseId?.let { repository.recomputePrs(it) }
            }
            // Phase 5 — auto-start the rest timer when a set is completed
            // (only if the setting is on and no timer is already running).
            if (!wasCompleted && settings.autoStartTimerNow()) {
                val exercise = _state.value.exercises
                    .find { it.sessionExercise.id == set.sessionExerciseId }
                val duration = exercise?.sessionExercise?.restSecondsOverride
                    ?: settings.defaultRestSecondsNow()
                startRest(duration)
            }
        }
    }

    // --- Rest timer (Phase 5) --------------------------------------------

    /** Start a rest countdown of [durationSeconds]. The service is the
     * background half; this ticker is the UI half — both compute the
     * remaining time from the same end instant on elapsedRealtime. */
    fun startRest(durationSeconds: Int) {
        val duration = RestTimer.clampDuration(durationSeconds)
        val endElapsed = RestTimer.endElapsedFromNow(SystemClock.elapsedRealtime(), duration)
        val serviceStarted = restController.start(duration)
        _state.update {
            it.copy(
                restEndElapsedMs = endElapsed,
                restRemainingSeconds = duration.toLong(),
                message = if (!serviceStarted) {
                    "المؤقت يعمل داخل التطبيق فقط — فعّل إذن الإشعارات ليظهر في الخلفية"
                } else {
                    null
                },
            )
        }
        startRestTicker()
    }

    fun addRestSeconds(seconds: Int) {
        val current = _state.value.restEndElapsedMs ?: return
        val next = current + seconds * 1000L
        restController.addSeconds(seconds)
        _state.update { it.copy(restEndElapsedMs = next) }
    }

    fun skipRest() {
        restTickerJob?.cancel()
        restController.skip()
        _state.update { it.copy(restEndElapsedMs = null, restRemainingSeconds = 0) }
    }

    /** Service broadcast: the timer was extended from the notification. */
    fun onRestUpdated(endElapsedMs: Long) {
        _state.update { it.copy(restEndElapsedMs = endElapsedMs) }
        startRestTicker()
    }

    /** Service broadcast: the timer finished (alarm is ringing). */
    fun onRestFinished() {
        restTickerJob?.cancel()
        _state.update {
            it.copy(restEndElapsedMs = null, restRemainingSeconds = 0, message = "انتهت الراحة — ابدأ المجموعة التالية!")
        }
    }

    fun onRestStopped() {
        restTickerJob?.cancel()
        _state.update { it.copy(restEndElapsedMs = null, restRemainingSeconds = 0) }
    }

    private fun startRestTicker() {
        restTickerJob?.cancel()
        restTickerJob = viewModelScope.launch {
            while (true) {
                val end = _state.value.restEndElapsedMs ?: return@launch
                val remaining = RestTimer.remainingSeconds(end, SystemClock.elapsedRealtime())
                if (remaining <= 0) {
                    onRestFinished()
                    return@launch
                }
                _state.update { it.copy(restRemainingSeconds = remaining) }
                delay(250)
            }
        }
    }

    override fun onCleared() {
        restTickerJob?.cancel()
        super.onCleared()
    }

    fun finishSession() {
        restTickerJob?.cancel()
        restController.stop()
        _state.update { it.copy(restEndElapsedMs = null, restRemainingSeconds = 0) }
        viewModelScope.launch {
            repository.finishSession(sessionId)
            refresh()
            _state.update { it.copy(message = "أنهيت الجلسة بنجاح!") }
        }
    }

    /**
     * Save a FREE session as a new routine. Exercises are copied in
     * session order; target_sets = executed sets (see RoutineBuilding).
     * The quick-name dialog in the UI collects [routineName] first.
     */
    fun saveAsRoutine(routineName: String) {
        if (routineName.isBlank()) {
            _state.update { it.copy(message = "اكتب اسم الجدول أولًا") }
            return
        }
        viewModelScope.launch {
            val id = repository.saveSessionAsRoutine(sessionId, routineName.trim())
            _state.update { it.copy(savedRoutineId = id, message = "تم حفظ الجلسة كجدول «${routineName.trim()}»") }
        }
    }

    /** Explicit only: write this session's order/sets back to its routine. */
    fun applyToRoutine() {
        viewModelScope.launch {
            repository.applySessionToRoutine(sessionId)
            _state.update { it.copy(message = "تم تحديث الجدول الأصلي من هذه الجلسة") }
        }
    }

    class Factory(
        private val application: Application,
        private val repository: ShiddaRepository,
        private val sessionId: Long,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SessionViewModel(application, repository, sessionId) as T
    }
}
