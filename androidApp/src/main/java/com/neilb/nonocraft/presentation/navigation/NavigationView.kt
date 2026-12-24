package com.neilb.nonocraft.presentation.navigation

import com.neilb.nonocraft.presentation.screens.daily.DailyCalendarScreen
import com.neilb.nonocraft.presentation.screens.settings.subscreens.blocked.BlockedUsersScreen
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import com.neilb.nonocraft.presentation.screens.campaign.CampaignMapScreen
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.neilb.nonocraft.presentation.screens.gameplay.components.GameModeSheet

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import org.koin.androidx.compose.koinViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.currentBackStackEntryAsState
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.presentation.text.toMessage
import com.neilb.nonocraft.presentation.screens.auth.forgot_password.ForgotPasswordScreen
import com.neilb.nonocraft.presentation.screens.auth.forgot_password.ResetPasswordScreen
import com.neilb.nonocraft.presentation.screens.auth.gateway.AuthGatewayScreen
import com.neilb.nonocraft.presentation.screens.auth.login.LoginScreen
import com.neilb.nonocraft.presentation.screens.auth.register.RegisterScreen
import com.neilb.nonocraft.presentation.screens.crafting.CraftingScreen
import com.neilb.nonocraft.presentation.screens.dashboard.DashboardScreen
import com.neilb.nonocraft.presentation.screens.dashboard.library.detail.LibraryDetailScreen
import com.neilb.nonocraft.presentation.screens.gameplay.GameScreen
import com.neilb.nonocraft.presentation.screens.gameplay.GameViewModel
import com.neilb.nonocraft.presentation.screens.intro.OnboardingScreen
import com.neilb.nonocraft.presentation.screens.intro.SplashScreen
import com.neilb.nonocraft.presentation.screens.intro.TutorialScreen
import com.neilb.nonocraft.domain.model.PaywallSource
import com.neilb.nonocraft.presentation.screens.premium.PremiumScreen
import com.neilb.nonocraft.presentation.screens.profile.ProfileScreen
import com.neilb.nonocraft.presentation.screens.profile.follow.FollowListScreen
import com.neilb.nonocraft.presentation.screens.leaderboard.LeaderboardScreen
import com.neilb.nonocraft.presentation.screens.settings.SettingsScreen
import com.neilb.nonocraft.presentation.screens.settings.subscreens.account.ChangePasswordScreen
import com.neilb.nonocraft.presentation.screens.settings.subscreens.account.EditProfileScreen
import com.neilb.nonocraft.presentation.screens.settings.subscreens.icons.AppIconScreen
import com.neilb.nonocraft.presentation.screens.settings.subscreens.notifications.NotificationSettingsScreen
import com.neilb.nonocraft.presentation.screens.settings.subscreens.theme.ThemeScreen

@Composable
fun NavigationView() {
    val rootNavController = rememberNavController()
    val context = LocalContext.current
    val launchViewModel: AppViewModel = koinViewModel()
    fun openPremium(from: PaywallSource) = rootNavController.navigate(Route.Premium(from.id))
    // Once per launch: UMP consent (first launch), then the ads SDK.
    LaunchedEffect(Unit) { launchViewModel.onAppStarted() }
    // Force update, maintenance and "update available" from /config, over every screen.
    AppGateOverlay(launchViewModel)
    var modeChoice by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val gameLauncher = remember {
        GameLauncher(
            onChoose = { gameId, colourCount -> modeChoice = gameId to colourCount },
            onStart = { gameId, mode -> rootNavController.navigate(Route.Game(gameId, mode.apiName)) },
            onResume = { gameId, mode -> rootNavController.navigate(Route.Game(gameId, mode.apiName, resume = true)) },
        )
    }

    // Share links (D§13): resolve once the player is past splash, onboarding, sign-in and tutorial.
    val sharedPuzzle by launchViewModel.sharedPuzzle.collectAsStateWithLifecycle()
    val currentEntry by rootNavController.currentBackStackEntryAsState()
    val inApp = currentEntry?.destination?.hierarchy?.none {
        it.hasRoute<Route.Splash>() || it.hasRoute<Route.Onboarding>() || it.hasRoute<Route.AuthRoot>() || it.hasRoute<Route.Tutorial>()
    } ?: false
    // Where the law wants it: one question about usage statistics, after the intro and never over the tutorial or a game (D§18).
    val analyticsQuestion by launchViewModel.analyticsQuestion.collectAsStateWithLifecycle()
    val canAsk = currentEntry?.destination?.hierarchy?.none {
        it.hasRoute<Route.Splash>() || it.hasRoute<Route.Onboarding>() || it.hasRoute<Route.Tutorial>() || it.hasRoute<Route.Game>()
    } ?: false
    if (analyticsQuestion && canAsk) AnalyticsQuestionDialog(onAnswer = launchViewModel::answerAnalyticsQuestion)
    LaunchedEffect(sharedPuzzle.pendingId, inApp) {
        if (inApp && sharedPuzzle.pendingId != null) launchViewModel.resolveSharedPuzzle()
    }
    LaunchedEffect(sharedPuzzle.ready) {
        sharedPuzzle.ready?.let {
            launchViewModel.clearSharedPuzzle()
            gameLauncher.choose(it.id, it.grid)
        }
    }
    sharedPuzzle.error?.let { code ->
        AlertDialog(
            onDismissRequest = launchViewModel::clearSharedPuzzle,
            containerColor = SurfaceDark,
            title = { Text(stringResource(R.string.shared_puzzle_title), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (code == ErrorCode.PUZZLE_NOT_FOUND || code == ErrorCode.NOT_FOUND) stringResource(R.string.shared_puzzle_not_found)
                    else code.toMessage(context),
                    color = TextMuted, fontFamily = AppFont,
                )
            },
            confirmButton = {
                TextButton(onClick = launchViewModel::clearSharedPuzzle) {
                    Text(stringResource(R.string.common_ok), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    modeChoice?.let { (gameId, colourCount) ->
        GameModeSheet(
            colourCount = colourCount,
            onPlay = { mode ->
                modeChoice = null
                rootNavController.navigate(Route.Game(gameId, mode.apiName))
            },
            onDismiss = { modeChoice = null }
        )
    }

    // A session the server refused (refresh token rejected): say so, then sign-in. Guests never see this.
    val sessionExpired by launchViewModel.sessionExpired.collectAsStateWithLifecycle()
    if (sessionExpired) {
        val toSignIn = {
            launchViewModel.onSessionExpiredHandled()
            rootNavController.navigate(Route.AuthRoot) { popUpTo(rootNavController.graph.id) { inclusive = true } }
        }
        AlertDialog(
            onDismissRequest = toSignIn,
            containerColor = SurfaceDark,
            title = { Text(stringResource(R.string.session_expired_title), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.error_session_expired), color = TextMuted, fontFamily = AppFont) },
            confirmButton = {
                TextButton(onClick = toSignIn) {
                    Text(stringResource(R.string.common_ok), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    // Offline banner over every in-app screen but the game (it has its own OFFLINE badge).
    val isOffline by launchViewModel.isOffline.collectAsStateWithLifecycle()
    val inGame = currentEntry?.destination?.hasRoute<Route.Game>() == true
    val showOfflineBanner = isOffline && inApp && !inGame
    Column(Modifier.fillMaxSize()) {
    OfflineBanner(visible = showOfflineBanner)
    Box(
        Modifier
            .weight(1f)
            .then(if (showOfflineBanner) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)
    ) {
    CompositionLocalProvider(LocalGameLauncher provides gameLauncher, LocalOpenPremium provides { openPremium(PaywallSource.DOWNLOAD) }) {
    NavHost(rootNavController, startDestination = Route.Splash) {
        composable<Route.Splash> {
            SplashScreen(
                onNavigateToOnboarding = {
                    rootNavController.navigate(Route.Onboarding) {
                        popUpTo(Route.Splash) { inclusive = true }
                    }
                },
                onNavigateToAuthGateway = {
                    rootNavController.navigate(Route.AuthRoot) {
                        popUpTo(Route.Splash) { inclusive = true }
                    }
                },
                onNavigateToDashboard = {
                    rootNavController.navigate(Route.DashboardRoot) {
                        popUpTo(Route.Splash) { inclusive = true }
                    }
                },
                onNavigateToTutorial = {
                    rootNavController.navigate(Route.Tutorial) {
                        popUpTo(Route.Splash) { inclusive = true }
                    }
                }
            )
        }

        composable<Route.Onboarding> {
            val appViewModel: AppViewModel = koinViewModel()
            OnboardingScreen(onFinishOnboarding = {
                appViewModel.completeOnboarding()
                rootNavController.navigate(Route.AuthRoot) {
                    popUpTo(Route.Onboarding) { inclusive = true }
                }
            })
        }

        navigation<Route.AuthRoot>(startDestination = Route.AuthGateway) {
            composable<Route.AuthGateway> {
                val appViewModel: AppViewModel = koinViewModel()
                AuthGatewayScreen(
                    onNavigateToLogin = { rootNavController.navigate(Route.Login) },
                    onNavigateToRegister = { rootNavController.navigate(Route.Register) },
                    onContinueAsGuest = {
                        appViewModel.enterGuestMode()
                        navigateAfterAuth(rootNavController, appViewModel, Route.AuthRoot)
                    },
                    onGoogleLoginSuccess = {
                        navigateAfterAuth(rootNavController, appViewModel, Route.AuthRoot)
                    }
                )
            }

            composable<Route.Register> {
                val appViewModel: AppViewModel = koinViewModel()
                RegisterScreen(
                    onNavigateBack = { rootNavController.popBackStack() },
                    onNavigateToLogin = {
                        rootNavController.navigate(Route.Login) {
                            popUpTo(Route.AuthGateway)
                        }
                    },
                    onRegisterSuccess = {
                        navigateAfterAuth(rootNavController, appViewModel, Route.AuthRoot)
                    }
                )
            }

            composable<Route.Login> {
                val appViewModel: AppViewModel = koinViewModel()
                LoginScreen(
                    onNavigateBack = { rootNavController.popBackStack() },
                    onNavigateToForgotPassword = { rootNavController.navigate(Route.ForgotPassword) },
                    onNavigateToRegister = {
                        rootNavController.navigate(Route.Register) {
                            popUpTo(Route.AuthGateway)
                        }
                    },
                    onLoginSuccess = {
                        navigateAfterAuth(rootNavController, appViewModel, Route.AuthRoot)
                    }
                )
            }

            composable<Route.ForgotPassword> {
                ForgotPasswordScreen(
                    onNavigateBack = { rootNavController.popBackStack() },
                    onCodeSentSuccess = { email ->
                        rootNavController.navigate(Route.ResetPassword(email))
                    }
                )
            }

            composable<Route.ResetPassword> { entry ->
                ResetPasswordScreen(
                    email = entry.toRoute<Route.ResetPassword>().email,
                    onNavigateBack = { rootNavController.popBackStack() },
                    onResetSuccess = {
                        rootNavController.navigate(Route.Login) {
                            popUpTo(Route.AuthGateway) { inclusive = false }
                        }
                    }
                )
            }
        }

        composable<Route.DashboardRoot> {
            DashboardScreen(
                onNavigateToGame = { gameId -> rootNavController.navigate(Route.Game(gameId)) },
                onNavigateToProfile = { userId -> rootNavController.navigate(Route.Profile(userId)) },
                onNavigateToFollowList = { userId, kind -> rootNavController.navigate(Route.FollowList(userId, kind.name)) },
                onNavigateToPremium = ::openPremium,
                onNavigateToSettings = { rootNavController.navigate(Route.SettingsRoot) },
                onNavigateToCrafting = { rootNavController.navigate(Route.Crafting()) },
                onNavigateToDraft = { draftId -> rootNavController.navigate(Route.Crafting(draftId)) },
                onNavigateToDailyCalendar = { rootNavController.navigate(Route.DailyCalendar) },
                onNavigateToCampaignMap = { rootNavController.navigate(Route.CampaignMap) },
                onNavigateToLeaderboard = { rootNavController.navigate(Route.Leaderboard) },
                onNavigateToCategory = { categoryId ->
                    rootNavController.navigate(if (categoryId == "dailies") Route.DailyCalendar else Route.LibraryDetail(categoryId))
                },
                onNavigateToPlaylist = { playlistId -> rootNavController.navigate(Route.LibraryDetail(playlistId)) },
                onNavigateToTutorial = {
                    // Home stays underneath, so Back returns to it.
                    rootNavController.navigate(Route.Tutorial) { launchSingleTop = true }
                },
                onExitApp = {
                    (context as? Activity)?.finish()
                },
                onNavigateToAuthGateway = {
                    rootNavController.navigate(Route.AuthRoot) {
                        popUpTo(Route.DashboardRoot) { inclusive = true }
                    }
                }
            )
            // D§12: a guest just bought Pro; offer once to link an account so Pro survives a new phone.
            val linkPrompt by launchViewModel.linkAccountPrompt.collectAsStateWithLifecycle()
            if (linkPrompt) {
                LinkAccountDialog(
                    onLink = {
                        launchViewModel.dismissLinkAccountPrompt()
                        rootNavController.navigate(Route.AuthRoot) { popUpTo(Route.DashboardRoot) { inclusive = true } }
                    },
                    onDismiss = launchViewModel::dismissLinkAccountPrompt,
                )
            }
        }

        composable<Route.Game> {
            val viewModel: GameViewModel = koinViewModel()

            GameScreen(
                viewModel = viewModel,
                // Ignored once the game is leaving, so a double tap can't pop the dashboard too.
                onNavigateBack = dropUnlessResumed { rootNavController.popBackStack() },
                onNavigateToPremium = { openPremium(PaywallSource.GAME) },
                onPlayRandom = {
                    rootNavController.navigate(Route.Game("random-10")) {
                        popUpTo<Route.Game> { inclusive = true }
                    }
                },
                // Next level after a campaign win: replaces this game, same mode.
                onPlayNext = { gameId, mode ->
                    rootNavController.navigate(Route.Game(gameId, mode.apiName)) {
                        popUpTo<Route.Game> { inclusive = true }
                    }
                },
            )
        }

        composable<Route.Tutorial> {
            val appViewModel: AppViewModel = koinViewModel()
            TutorialScreen(
                onFinished = { isSkipped ->
                    appViewModel.completeTutorial(isSkipped)
                    if (!rootNavController.popBackStack(Route.DashboardRoot, inclusive = false)) {
                        rootNavController.navigate(Route.DashboardRoot) {
                            popUpTo(Route.Tutorial) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable<Route.Crafting> { entry ->
            CraftingScreen(
                onNavigateBack = dropUnlessResumed { rootNavController.popBackStack() },
                onNavigateToPremium = { openPremium(PaywallSource.EDITOR) },
                onNavigateToSignIn = {
                    rootNavController.navigate(Route.AuthRoot) { popUpTo(Route.DashboardRoot) { inclusive = true } }
                },
                draftId = entry.toRoute<Route.Crafting>().draftId,
            )
        }

        composable<Route.CampaignMap> {
            CampaignMapScreen(
                onNavigateBack = dropUnlessResumed { rootNavController.popBackStack() },
                onNavigateToGame = { gameId -> rootNavController.navigate(Route.Game(gameId)) },
            )
        }

        composable<Route.DailyCalendar> {
            DailyCalendarScreen(
                onNavigateBack = dropUnlessResumed { rootNavController.popBackStack() },
                onNavigateToGame = { gameId -> rootNavController.navigate(Route.Game(gameId)) },
                onNavigateToPremium = { openPremium(PaywallSource.DAILY) },
            )
        }

        composable<Route.Premium> { entry ->
            PremiumScreen(
                source = PaywallSource.fromId(entry.toRoute<Route.Premium>().from),
                onNavigateBack = { rootNavController.popBackStack() }
            )
        }

        navigation<Route.SettingsRoot>(startDestination = Route.SettingsMain) {
            composable<Route.SettingsMain> {
                SettingsScreen(
                    onNavigateBack = { rootNavController.popBackStack() },
                    onNavigateToTheme = { rootNavController.navigate(Route.SettingsTheme) },
                    onNavigateToAppIcon = { rootNavController.navigate(Route.SettingsAppIcon) },
                    onNavigateToEditProfile = { rootNavController.navigate(Route.SettingsEditProfile) },
                    onNavigateToChangePassword = { rootNavController.navigate(Route.SettingsChangePassword) },
                    onNavigateToNotifications = { rootNavController.navigate(Route.SettingsNotifications) },
                    onNavigateToBlockedUsers = { rootNavController.navigate(Route.SettingsBlockedUsers) },
                    onLogoutSuccess = {
                        rootNavController.navigate(Route.AuthRoot) {
                            popUpTo(Route.DashboardRoot) { inclusive = true }
                        }
                    }
                )
            }

            composable<Route.SettingsTheme> {
                ThemeScreen(
                    onNavigateBack = { rootNavController.popBackStack() },
                    onNavigateToPremium = { openPremium(PaywallSource.THEME) }
                )
            }

            composable<Route.SettingsAppIcon> {
                AppIconScreen(
                    onNavigateBack = { rootNavController.popBackStack() },
                    onNavigateToPremium = { openPremium(PaywallSource.APP_ICON) }
                )
            }

            composable<Route.SettingsEditProfile> {
                EditProfileScreen(
                    onNavigateBack = { rootNavController.popBackStack() }
                )
            }

            composable<Route.SettingsChangePassword> {
                ChangePasswordScreen(
                    onNavigateBack = { rootNavController.popBackStack() }
                )
            }

            composable<Route.SettingsBlockedUsers> {
                BlockedUsersScreen(onNavigateBack = { rootNavController.popBackStack() })
            }

            composable<Route.SettingsNotifications> {
                NotificationSettingsScreen(
                    onNavigateBack = { rootNavController.popBackStack() }
                )
            }
        }

        composable<Route.Profile> {
            ProfileScreen(
                onNavigateToCrafting = { rootNavController.navigate(Route.Crafting()) },
                onNavigateBack = dropUnlessResumed { rootNavController.popBackStack() },
                onNavigateToProfile = { userId -> rootNavController.navigate(Route.Profile(userId)) },
                onNavigateToFollowList = { userId, kind -> rootNavController.navigate(Route.FollowList(userId, kind.name)) },
                onNavigateToSignIn = {
                    rootNavController.navigate(Route.AuthRoot) { popUpTo(Route.DashboardRoot) { inclusive = true } }
                },
            )
        }

        composable<Route.Leaderboard> {
            LeaderboardScreen(
                onNavigateBack = dropUnlessResumed { rootNavController.popBackStack() },
                onNavigateToProfile = { userId -> rootNavController.navigate(Route.Profile(userId)) },
                onNavigateToSignIn = { rootNavController.navigate(Route.AuthRoot) { popUpTo(Route.DashboardRoot) { inclusive = true } } },
            )
        }

        composable<Route.FollowList> {
            FollowListScreen(
                onNavigateBack = dropUnlessResumed { rootNavController.popBackStack() },
                onNavigateToProfile = { userId -> rootNavController.navigate(Route.Profile(userId)) },
                onNavigateToSignIn = {
                    rootNavController.navigate(Route.AuthRoot) { popUpTo(Route.DashboardRoot) { inclusive = true } }
                },
            )
        }

        composable<Route.LibraryDetail> {
            LibraryDetailScreen(
                onNavigateBack = { rootNavController.popBackStack() },
                onNavigateToGame = { gameId -> rootNavController.navigate(Route.Game(gameId)) },
                onNavigateToProfile = { userId -> rootNavController.navigate(Route.Profile(userId)) },
                onNavigateToDraft = { draftId -> rootNavController.navigate(Route.Crafting(draftId)) }
            )
        }
    }
    }
    }
    }
}

/** Slim strip under the status bar while there is no connection. */
@Composable
private fun OfflineBanner(visible: Boolean) {
    AnimatedVisibility(visible = visible, enter = expandVertically(), exit = shrinkVertically()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceDark)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Default.CloudOff, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.offline_banner), color = TextPrimary, fontFamily = AppFont, fontSize = 13.sp)
        }
    }
}

private fun navigateAfterAuth(
    navController: NavHostController,
    appViewModel: AppViewModel,
    popUpToRoute: Any,
) {
    if (appViewModel.hasSeenTutorial) {
        navController.navigate(Route.DashboardRoot) {
            popUpTo(popUpToRoute) { inclusive = true }
        }
    } else {
        navController.navigate(Route.Tutorial) {
            popUpTo(popUpToRoute) { inclusive = true }
        }
    }
}

@Composable
private fun LinkAccountDialog(onLink: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text(stringResource(R.string.link_account_title), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
        text = { Text(stringResource(R.string.link_account_message), color = TextMuted, fontFamily = AppFont) },
        confirmButton = {
            TextButton(onClick = onLink) {
                Text(stringResource(R.string.link_account_button), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_not_now), color = TextMuted, fontFamily = AppFont)
            }
        },
    )
}
