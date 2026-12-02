package com.example.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.core.designsystem.EditorialDivider
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.pressableScale
import com.example.core.time.ClockProvider
import com.example.data.repository.TrainingRepository
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import com.example.feature.auth.AuthScreen
import com.example.feature.auth.OnboardingSetupScreen
import com.example.feature.destinations.ActiveWorkoutScreen
import com.example.feature.destinations.ExerciseDetailScreen
import com.example.feature.destinations.ExploreDestinationScreen
import com.example.feature.destinations.PlansDestinationScreen
import com.example.feature.destinations.ProfileDestinationScreen
import com.example.feature.destinations.ProgressDestinationScreen
import com.example.feature.destinations.SessionDetailScreen
import com.example.feature.home.HomeDashboardScreen
import com.example.feature.home.HomeNavigationEvent
import com.example.feature.home.HomeViewModel
import com.example.ui.theme.TrainingTheme

object TrainingRoutes {
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val PLANS = "plans"
    const val PROGRESS = "progress"
    const val PROFILE = "profile"
    const val ACTIVE_WORKOUT = "active_workout/{sessionId}"
    const val SESSION_DETAIL = "session_detail/{sessionId}"
    const val EXERCISE_DETAIL = "exercise_detail/{exerciseId}?targetDayId={targetDayId}"

    fun activeWorkout(sessionId: Long): String = "active_workout/$sessionId"
    fun sessionDetail(sessionId: Long): String = "session_detail/$sessionId"
    fun exerciseDetail(exerciseId: String, targetDayId: Long? = null): String =
        if (targetDayId != null) {
            "exercise_detail/$exerciseId?targetDayId=$targetDayId"
        } else {
            "exercise_detail/$exerciseId?targetDayId=-1"
        }
}

enum class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME(TrainingRoutes.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_tab_home"),
    EXPLORE(TrainingRoutes.EXPLORE, R.string.nav_explore, Icons.Filled.Explore, Icons.Outlined.Explore, "nav_tab_explore"),
    PLANS(TrainingRoutes.PLANS, R.string.nav_plans, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_tab_plans"),
    PROGRESS(TrainingRoutes.PROGRESS, R.string.nav_progress, Icons.Filled.Insights, Icons.Outlined.Insights, "nav_tab_progress"),
    PROFILE(TrainingRoutes.PROFILE, R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person, "nav_tab_profile"),
}

/**
 * Root TRAINING Application Shell.
 */
@Composable
fun TrainingApp(
    repository: TrainingRepository,
    clock: ClockProvider,
    navController: NavHostController = rememberNavController(),
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion

    LaunchedEffect(repository) {
        runCatching { repository.initializeIfNeeded() }
    }

    val userProfile by repository.observeUserProfile().collectAsStateWithLifecycle(initialValue = null)
    val activeProfile = userProfile

    if (activeProfile == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
        )
        return
    }

    if (!activeProfile.isLoggedIn) {
        AuthScreen(repository = repository)
        return
    }

    if (!activeProfile.onboardingCompleted) {
        OnboardingSetupScreen(
            repository = repository,
            initialDisplayName = activeProfile.displayName,
            email = activeProfile.email,
        )
        return
    }

    val snackbarHostState = remember { SnackbarHostState() }

    val homeViewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.Factory(repository, clock),
    )
    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()

    var progressMetricFocus by rememberSaveable { mutableStateOf("overview") }
    var exploreTargetDayId by rememberSaveable { mutableStateOf<Long?>(null) }
    var exploreMuscleFilter by rememberSaveable { mutableStateOf<String?>(null) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    val showTopLevelChrome = currentRoute in TopLevelDestination.entries.map { it.route }
    val applyTopStatusBarInset = showTopLevelChrome && currentRoute != TrainingRoutes.HOME

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(homeViewModel) {
        homeViewModel.navigationEvents.collect { event ->
            when (event) {
                is HomeNavigationEvent.OpenActiveWorkout -> {
                    navController.navigate(TrainingRoutes.activeWorkout(event.sessionId)) {
                        launchSingleTop = true
                    }
                }
                is HomeNavigationEvent.OpenSessionDetail -> {
                    navController.navigate(TrainingRoutes.sessionDetail(event.sessionId)) {
                        launchSingleTop = true
                    }
                }
                HomeNavigationEvent.OpenCreatePlan -> {
                    navigateTopLevel(TrainingRoutes.PLANS)
                }
                is HomeNavigationEvent.OpenAnalytics -> {
                    progressMetricFocus = event.metricFocus
                    navigateTopLevel(TrainingRoutes.PROGRESS)
                }
                HomeNavigationEvent.OpenHistory -> {
                    progressMetricFocus = "history"
                    navigateTopLevel(TrainingRoutes.PROGRESS)
                }
                HomeNavigationEvent.OpenProfile -> {
                    navigateTopLevel(TrainingRoutes.PROFILE)
                }
            }
        }
    }

    LaunchedEffect(homeViewModel) {
        homeViewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        val useNavigationRail = maxWidth >= 680.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavigationRail && showTopLevelChrome) {
                TrainingEditorialNavRail(
                    currentRoute = currentRoute,
                    onSelectDestination = { dest ->
                        if (dest == TopLevelDestination.PROGRESS) progressMetricFocus = "overview"
                        if (dest == TopLevelDestination.EXPLORE) {
                            exploreTargetDayId = null
                            exploreMuscleFilter = null
                        }
                        navigateTopLevel(dest.route)
                    },
                )
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = colors.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail && showTopLevelChrome) {
                        TrainingEditorialBottomBar(
                            currentDestination = currentDestination,
                            onSelectDestination = { dest ->
                                if (dest == TopLevelDestination.PROGRESS) progressMetricFocus = "overview"
                                if (dest == TopLevelDestination.EXPLORE) {
                                    exploreTargetDayId = null
                                    exploreMuscleFilter = null
                                }
                                navigateTopLevel(dest.route)
                            },
                        )
                    }
                },
            ) { innerPadding ->
                val contentModifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .then(if (applyTopStatusBarInset) Modifier.statusBarsPadding() else Modifier)

                NavHost(
                    navController = navController,
                    startDestination = TrainingRoutes.HOME,
                    modifier = contentModifier,
                    enterTransition = { fadeIn(TrainingMotion.pageTween(reducedMotion)) },
                    exitTransition = { fadeOut(TrainingMotion.microTween(reducedMotion)) },
                    popEnterTransition = { fadeIn(TrainingMotion.standardTween(reducedMotion)) },
                    popExitTransition = { fadeOut(TrainingMotion.microTween(reducedMotion)) },
                ) {
                    composable(TrainingRoutes.HOME) {
                        HomeDashboardScreen(
                            uiState = homeUiState,
                            onRefreshClock = homeViewModel::refreshClock,
                            onProfileClick = homeViewModel::onOpenProfile,
                            onNotificationsClick = homeViewModel::onNotificationsTapped,
                            onStartWorkout = homeViewModel::onStartWorkout,
                            onResumeWorkout = homeViewModel::onResumeActiveSession,
                            onViewSummary = homeViewModel::onOpenSessionDetail,
                            onCreateFirstPlan = homeViewModel::onOpenCreatePlan,
                            onDismissConflict = homeViewModel::dismissConflictDialog,
                            onSelectDate = homeViewModel::selectDate,
                            onPreviousWeek = homeViewModel::navigatePreviousWeek,
                            onNextWeek = homeViewModel::navigateNextWeek,
                            onJumpToToday = homeViewModel::jumpToToday,
                            onOpenAnalytics = homeViewModel::onOpenAnalytics,
                            onSelectRecentFilter = homeViewModel::selectRecentActivityFilter,
                            onViewAllHistory = homeViewModel::onOpenHistory,
                        )
                    }

                    composable(TrainingRoutes.EXPLORE) {
                        ExploreDestinationScreen(
                            repository = repository,
                            initialTargetDayId = exploreTargetDayId,
                            initialMuscleFilter = exploreMuscleFilter,
                            onClearDayContext = {
                                exploreTargetDayId = null
                                exploreMuscleFilter = null
                            },
                            onOpenExerciseDetail = { exerciseId, targetDayId ->
                                navController.navigate(TrainingRoutes.exerciseDetail(exerciseId, targetDayId)) {
                                    launchSingleTop = true
                                }
                            },
                        )
                    }

                    composable(TrainingRoutes.PLANS) {
                        PlansDestinationScreen(
                            repository = repository,
                            onPlanCreatedReturnHome = { navigateTopLevel(TrainingRoutes.HOME) },
                            onBrowseExercisesForDay = { dayId, primaryMuscle ->
                                exploreTargetDayId = dayId
                                exploreMuscleFilter = primaryMuscle
                                navigateTopLevel(TrainingRoutes.EXPLORE)
                            },
                        )
                    }

                    composable(TrainingRoutes.PROGRESS) {
                        ProgressDestinationScreen(
                            repository = repository,
                            clock = clock,
                            metricFocus = progressMetricFocus,
                            onOpenSessionDetail = { sessionId ->
                                navController.navigate(TrainingRoutes.sessionDetail(sessionId))
                            },
                        )
                    }

                    composable(TrainingRoutes.PROFILE) {
                        ProfileDestinationScreen(repository = repository)
                    }

                    composable(
                        route = TrainingRoutes.EXERCISE_DETAIL,
                        arguments = listOf(
                            navArgument("exerciseId") { type = NavType.StringType },
                            navArgument("targetDayId") {
                                type = NavType.LongType
                                defaultValue = -1L
                            },
                        ),
                        enterTransition = {
                            if (reducedMotion) fadeIn(TrainingMotion.microTween(true))
                            else slideInHorizontally(TrainingMotion.standardTween(false)) { it / 5 } +
                                fadeIn(TrainingMotion.standardTween(false))
                        },
                        popExitTransition = {
                            if (reducedMotion) fadeOut(TrainingMotion.microTween(true))
                            else slideOutHorizontally(TrainingMotion.standardTween(false)) { it / 5 } +
                                fadeOut(TrainingMotion.microTween(false))
                        },
                    ) { entry ->
                        val exerciseId = entry.arguments?.getString("exerciseId") ?: return@composable
                        val rawDayId = entry.arguments?.getLong("targetDayId") ?: -1L
                        ExerciseDetailScreen(
                            exerciseId = exerciseId,
                            targetDayId = rawDayId.takeIf { it > 0L },
                            repository = repository,
                            onNavigateBack = { navController.popBackStack() },
                            onOpenAlternative = { altId ->
                                navController.navigate(
                                    TrainingRoutes.exerciseDetail(altId, rawDayId.takeIf { it > 0L }),
                                )
                            },
                        )
                    }

                    composable(
                        route = TrainingRoutes.ACTIVE_WORKOUT,
                        arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
                        enterTransition = {
                            if (reducedMotion) fadeIn(TrainingMotion.microTween(true))
                            else slideInHorizontally(TrainingMotion.standardTween(false)) { it / 5 } +
                                fadeIn(TrainingMotion.standardTween(false))
                        },
                        popExitTransition = {
                            if (reducedMotion) fadeOut(TrainingMotion.microTween(true))
                            else slideOutHorizontally(TrainingMotion.standardTween(false)) { it / 5 } +
                                fadeOut(TrainingMotion.microTween(false))
                        },
                    ) { entry ->
                        val sessionId = entry.arguments?.getLong("sessionId") ?: return@composable
                        ActiveWorkoutScreen(
                            sessionId = sessionId,
                            repository = repository,
                            onNavigateBack = { navController.popBackStack() },
                            onSessionCompleted = { navController.popBackStack() },
                        )
                    }

                    composable(
                        route = TrainingRoutes.SESSION_DETAIL,
                        arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
                        enterTransition = {
                            if (reducedMotion) fadeIn(TrainingMotion.microTween(true))
                            else slideInHorizontally(TrainingMotion.standardTween(false)) { it / 5 } +
                                fadeIn(TrainingMotion.standardTween(false))
                        },
                        popExitTransition = {
                            if (reducedMotion) fadeOut(TrainingMotion.microTween(true))
                            else slideOutHorizontally(TrainingMotion.standardTween(false)) { it / 5 } +
                                fadeOut(TrainingMotion.microTween(false))
                        },
                    ) { entry ->
                        val sessionId = entry.arguments?.getLong("sessionId") ?: return@composable
                        SessionDetailScreen(
                            sessionId = sessionId,
                            repository = repository,
                            onNavigateBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainingEditorialBottomBar(
    currentDestination: androidx.navigation.NavDestination?,
    onSelectDestination: (TopLevelDestination) -> Unit,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.secondarySurface.copy(alpha = 0.97f))
            .navigationBarsPadding()
            .testTag("training_bottom_navigation"),
    ) {
        EditorialDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            TopLevelDestination.entries.forEach { dest ->
                val isSelected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                val interactionSource = remember { MutableInteractionSource() }
                val label = stringResource(dest.labelRes)

                val pillColor by animateColorAsState(
                    targetValue = if (isSelected) colors.accentSubtle else Color.Transparent,
                    animationSpec = TrainingMotion.microTween(reducedMotion),
                    label = "nav_pill_color",
                )
                val pillWidth by animateDpAsState(
                    targetValue = if (isSelected) 52.dp else 0.dp,
                    animationSpec = TrainingMotion.popSpring(reducedMotion),
                    label = "nav_pill_width",
                )
                val indicatorWidth by animateDpAsState(
                    targetValue = if (isSelected) 22.dp else 0.dp,
                    animationSpec = TrainingMotion.popSpring(reducedMotion),
                    label = "nav_top_indicator_width",
                )
                val iconTint by animateColorAsState(
                    targetValue = if (isSelected) colors.accent else colors.mutedText,
                    animationSpec = TrainingMotion.microTween(reducedMotion),
                    label = "nav_icon_tint",
                )
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) colors.primaryText else colors.mutedText,
                    animationSpec = TrainingMotion.microTween(reducedMotion),
                    label = "nav_label_color",
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected && !reducedMotion) 1.12f else 1f,
                    animationSpec = TrainingMotion.popSpring(reducedMotion),
                    label = "nav_icon_scale",
                )
                val iconLiftPx by animateFloatAsState(
                    targetValue = if (isSelected && !reducedMotion) -3f else 0f,
                    animationSpec = TrainingMotion.popSpring(reducedMotion),
                    label = "nav_icon_lift",
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 56.dp)
                        .pressableScale(interactionSource, pressedScale = 0.91f, pressDepthDp = 1.dp)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            role = Role.Tab,
                            onClick = {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelectDestination(dest)
                            },
                        )
                        .semantics { selected = isSelected }
                        .testTag(dest.testTag),
                ) {
                    Box(
                        modifier = Modifier
                            .width(indicatorWidth)
                            .height(2.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colors.accent),
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(28.dp)
                            .fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(pillWidth)
                                .height(28.dp)
                                .clip(RoundedCornerShape(50))
                                .background(pillColor),
                        )
                        Icon(
                            imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = label,
                            tint = iconTint,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                    translationY = iconLiftPx
                                },
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = labelColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrainingEditorialNavRail(
    currentRoute: String?,
    onSelectDestination: (TopLevelDestination) -> Unit,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = Modifier
            .fillMaxHeight()
            .background(colors.secondarySurface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("training_navigation_rail"),
    ) {
        Column(
            modifier = Modifier
                .width(86.dp)
                .fillMaxHeight()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TopLevelDestination.entries.forEach { dest ->
                val isSelected = currentRoute == dest.route
                val interactionSource = remember { MutableInteractionSource() }
                val label = stringResource(dest.labelRes)

                val pillColor by animateColorAsState(
                    targetValue = if (isSelected) colors.accentSubtle else Color.Transparent,
                    animationSpec = TrainingMotion.microTween(reducedMotion),
                    label = "rail_pill_color",
                )
                val iconTint by animateColorAsState(
                    targetValue = if (isSelected) colors.accent else colors.mutedText,
                    animationSpec = TrainingMotion.microTween(reducedMotion),
                    label = "rail_icon_tint",
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected && !reducedMotion) 1.12f else 1f,
                    animationSpec = TrainingMotion.popSpring(reducedMotion),
                    label = "rail_icon_scale",
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 66.dp, minHeight = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .pressableScale(interactionSource, pressedScale = 0.92f, pressDepthDp = 1.dp)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            role = Role.Tab,
                            onClick = {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelectDestination(dest)
                            },
                        )
                        .semantics { selected = isSelected }
                        .padding(vertical = 4.dp)
                        .testTag(dest.testTag),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(48.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(pillColor),
                    ) {
                        Icon(
                            imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = label,
                            tint = iconTint,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) colors.primaryText else colors.mutedText,
                        maxLines = 1,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(colors.divider),
        )
    }
}
