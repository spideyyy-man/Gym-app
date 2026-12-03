package com.example.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.designsystem.ActionButtonState
import com.example.core.time.ClockProvider
import com.example.core.time.GreetingResolver
import com.example.core.time.TrainingDate
import com.example.data.repository.TrainingRepository
import com.example.domain.model.HeaderState
import com.example.domain.model.PerformanceSnapshot
import com.example.domain.model.RecentActivityFilter
import com.example.domain.model.RecentActivityItem
import com.example.domain.model.StartWorkoutResult
import com.example.domain.model.TodayHeroState
import com.example.domain.model.WeeklyTimelineState
import com.example.domain.usecase.TrainingDashboardCalculators
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Error(val message: String) : HomeUiState
    data class Ready(
        val header: HeaderState,
        val heroState: TodayHeroState,
        val weeklyTimeline: WeeklyTimelineState,
        val performance: PerformanceSnapshot,
        val recentActivity: List<RecentActivityItem>,
        val activeFilter: RecentActivityFilter,
        val totalHistoryCount: Int,
        val startButtonState: ActionButtonState,
        val activeSessionConflict: ActiveSessionConflictDialog?,
        val isSampleDataActive: Boolean,
        val currentEpochMillis: Long,
    ) : HomeUiState
}

data class ActiveSessionConflictDialog(
    val activeSessionId: Long,
    val activeSessionTitle: String,
)

sealed interface HomeNavigationEvent {
    data class OpenActiveWorkout(val sessionId: Long) : HomeNavigationEvent
    data class OpenSessionDetail(val sessionId: Long) : HomeNavigationEvent
    data object OpenCreatePlan : HomeNavigationEvent
    data class OpenAnalytics(val metricFocus: String) : HomeNavigationEvent
    data object OpenHistory : HomeNavigationEvent
    data object OpenProfile : HomeNavigationEvent
}

private data class HomeInteractionState(
    val currentDate: TrainingDate,
    val currentHourOfDay: Int,
    val weekAnchorDate: TrainingDate,
    val selectedDate: TrainingDate,
    val recentFilter: RecentActivityFilter = RecentActivityFilter.ALL,
    val startButtonState: ActionButtonState = ActionButtonState.IDLE,
    val conflictDialog: ActiveSessionConflictDialog? = null,
    val refreshTick: Long = 0L,
)

class HomeViewModel(
    private val repository: TrainingRepository,
    private val clock: ClockProvider,
) : ViewModel() {

    private val interactionState = MutableStateFlow(
        HomeInteractionState(
            currentDate = clock.today(),
            currentHourOfDay = clock.currentHourOfDay(),
            weekAnchorDate = clock.today(),
            selectedDate = clock.today(),
        ),
    )

    private val _navigationEvents = MutableSharedFlow<HomeNavigationEvent>(extraBufferCapacity = 4)
    val navigationEvents: SharedFlow<HomeNavigationEvent> = _navigationEvents.asSharedFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        repository.dashboardDataFlow,
        interactionState,
    ) { raw, ui ->
        val today = ui.currentDate
        val header = HeaderState(
            dateLabel = today.editorialHeaderDate(),
            greetingPeriod = GreetingResolver.resolve(ui.currentHourOfDay),
            userDisplayName = raw.userProfile.displayName,
            hasUnreadNotifications = raw.userProfile.hasUnreadNotifications,
        )

        val hero = TrainingDashboardCalculators.resolveTodayHeroState(
            today = today,
            activePlan = raw.activePlan,
            allSessions = raw.allSessions,
            weeklyOverrides = raw.weeklyOverrides,
        )

        val timeline = TrainingDashboardCalculators.buildWeeklyTimeline(
            today = today,
            weekAnchorDate = ui.weekAnchorDate,
            selectedDate = ui.selectedDate,
            activePlan = raw.activePlan,
            allSessions = raw.allSessions,
            weeklyOverrides = raw.weeklyOverrides,
        )

        val performance = TrainingDashboardCalculators.calculatePerformanceSnapshot(
            today = today,
            activePlan = raw.activePlan,
            allSessions = raw.allSessions,
            preferredUnit = raw.userProfile.preferredUnit,
            weeklyOverrides = raw.weeklyOverrides,
        )

        val recent = TrainingDashboardCalculators.buildRecentActivity(
            allSessions = raw.allSessions,
            filter = ui.recentFilter,
            limit = 5,
        )

        HomeUiState.Ready(
            header = header,
            heroState = hero,
            weeklyTimeline = timeline,
            performance = performance,
            recentActivity = recent,
            activeFilter = ui.recentFilter,
            totalHistoryCount = raw.allSessions.size,
            startButtonState = ui.startButtonState,
            activeSessionConflict = ui.conflictDialog,
            isSampleDataActive = raw.userProfile.isSampleDataActive,
            currentEpochMillis = clock.currentTimeMillis(),
        ) as HomeUiState
    }.catch { error ->
        emit(HomeUiState.Error(error.message ?: "Unexpected dashboard error"))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState.Loading,
    )

    init {
        viewModelScope.launch {
            runCatching { repository.initializeIfNeeded() }
        }
    }

    /**
     * Re-evaluates local date, hour, and timezone (called on lifecycle resume or time/tz broadcast).
     * Automatically advances selectedDate & weekAnchorDate if the user was on "today" when midnight rolled over.
     */
    fun refreshClock() {
        val newToday = clock.today()
        val newHour = clock.currentHourOfDay()
        interactionState.update { state ->
            val wasFocusedOnPreviousToday = state.selectedDate == state.currentDate
            state.copy(
                currentDate = newToday,
                currentHourOfDay = newHour,
                weekAnchorDate = if (wasFocusedOnPreviousToday) newToday else state.weekAnchorDate,
                selectedDate = if (wasFocusedOnPreviousToday) newToday else state.selectedDate,
                refreshTick = state.refreshTick + 1,
            )
        }
    }

    fun selectDate(date: TrainingDate) {
        interactionState.update { state ->
            state.copy(
                selectedDate = date,
                weekAnchorDate = date,
            )
        }
    }

    fun navigatePreviousWeek() {
        interactionState.update { state ->
            val prevAnchor = state.weekAnchorDate.minusDays(7)
            val prevWeekStart = prevAnchor.startOfIsoWeek()
            state.copy(
                weekAnchorDate = prevAnchor,
                selectedDate = prevWeekStart,
            )
        }
    }

    fun navigateNextWeek() {
        interactionState.update { state ->
            val nextAnchor = state.weekAnchorDate.plusDays(7)
            val nextWeekStart = nextAnchor.startOfIsoWeek()
            state.copy(
                weekAnchorDate = nextAnchor,
                selectedDate = nextWeekStart,
            )
        }
    }

    fun jumpToToday() {
        val today = clock.today()
        interactionState.update { state ->
            state.copy(
                currentDate = today,
                currentHourOfDay = clock.currentHourOfDay(),
                weekAnchorDate = today,
                selectedDate = today,
            )
        }
    }

    fun selectRecentActivityFilter(filter: RecentActivityFilter) {
        interactionState.update { it.copy(recentFilter = filter) }
    }

    fun onNotificationsTapped() {
        viewModelScope.launch {
            repository.markNotificationsRead()
            _snackbarMessage.tryEmit("All training alerts reviewed")
        }
    }

    fun onStartWorkout(workoutDayId: Long, scheduledDate: TrainingDate = clock.today()) {
        // Guard against rapid double taps at ViewModel layer (in addition to Repository Mutex + Room Transaction)
        if (interactionState.value.startButtonState != ActionButtonState.IDLE) return

        interactionState.update { it.copy(startButtonState = ActionButtonState.LOADING) }

        viewModelScope.launch {
            val result = repository.startWorkoutForDay(
                workoutDayId = workoutDayId,
                scheduledDate = scheduledDate,
            )
            when (result) {
                is StartWorkoutResult.OpenSession -> {
                    interactionState.update {
                        it.copy(
                            startButtonState = ActionButtonState.IDLE,
                            conflictDialog = null,
                        )
                    }
                    _navigationEvents.tryEmit(HomeNavigationEvent.OpenActiveWorkout(result.sessionId))
                }

                is StartWorkoutResult.ActiveSessionConflict -> {
                    interactionState.update {
                        it.copy(
                            startButtonState = ActionButtonState.IDLE,
                            conflictDialog = ActiveSessionConflictDialog(
                                activeSessionId = result.activeSessionId,
                                activeSessionTitle = result.activeSessionTitle,
                            ),
                        )
                    }
                }

                is StartWorkoutResult.Error -> {
                    interactionState.update { it.copy(startButtonState = ActionButtonState.IDLE) }
                    _snackbarMessage.tryEmit(result.message)
                }
            }
        }
    }

    fun onResumeActiveSession(sessionId: Long) {
        interactionState.update { it.copy(conflictDialog = null) }
        _navigationEvents.tryEmit(HomeNavigationEvent.OpenActiveWorkout(sessionId))
    }

    fun dismissConflictDialog() {
        interactionState.update { it.copy(conflictDialog = null) }
    }

    fun onOpenSessionDetail(sessionId: Long) {
        _navigationEvents.tryEmit(HomeNavigationEvent.OpenSessionDetail(sessionId))
    }

    fun onOpenCreatePlan() {
        _navigationEvents.tryEmit(HomeNavigationEvent.OpenCreatePlan)
    }

    fun onOpenAnalytics(metricFocus: String) {
        _navigationEvents.tryEmit(HomeNavigationEvent.OpenAnalytics(metricFocus))
    }

    fun onOpenHistory() {
        _navigationEvents.tryEmit(HomeNavigationEvent.OpenHistory)
    }

    fun onOpenProfile() {
        _navigationEvents.tryEmit(HomeNavigationEvent.OpenProfile)
    }

    class Factory(
        private val repository: TrainingRepository,
        private val clock: ClockProvider,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HomeViewModel(repository, clock) as T
    }
}
