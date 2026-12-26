package ru.pogosian.kazik.client.presentation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import ru.pogosian.kazik.client.AppContainer
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.presentation.components.SymbolImage
import ru.pogosian.kazik.client.presentation.donations.DonateScreen
import ru.pogosian.kazik.client.presentation.donations.DonationViewModel
import ru.pogosian.kazik.client.presentation.donations.DonationWallScreen
import ru.pogosian.kazik.client.presentation.history.HistoryScreen
import ru.pogosian.kazik.client.presentation.lobby.LobbyScreen
import ru.pogosian.kazik.client.presentation.prizes.PrizesScreen
import ru.pogosian.kazik.client.presentation.settings.ProfileMenu
import ru.pogosian.kazik.client.presentation.settings.SettingsScreen
import ru.pogosian.kazik.client.presentation.spin.INK
import ru.pogosian.kazik.client.presentation.spin.SpinScreen
import ru.pogosian.kazik.client.presentation.spin.SpinViewModel
import ru.pogosian.kazik.client.presentation.wallet.PaymentsScreen
import ru.pogosian.kazik.client.presentation.wallet.TopUpScreen
import ru.pogosian.kazik.client.presentation.wallet.TopUpViewModel
import ru.pogosian.kazik.client.presentation.wallet.WalletScreen

@Serializable private data object GamesRoute

@Serializable private data class SpinRoute(val code: String)

@Serializable private data object HistoryRoute

@Serializable private data object SettingsRoute

@Serializable private data object WalletRoute

@Serializable private data object TopUpRoute

@Serializable private data object PaymentsRoute

@Serializable private data object PrizesRoute

@Serializable private data object DonationsRoute

@Serializable private data object DonateRoute

private class Tab(val route: Any, val icon: String, val title: String)

private val TABS
    get() = listOf(
        Tab(GamesRoute, "SEVEN", tr("Игры", "Games")),
        Tab(WalletRoute, "DIAMOND", tr("Кошелёк", "Wallet")),
        Tab(PrizesRoute, "BELL", tr("Призы", "Prizes")),
        Tab(DonationsRoute, "CAPY", tr("Донаты", "Donate")),
    )

@Composable
fun MainNavigation(container: AppContainer, username: String) {
    val navigation = rememberNavController()
    val entry by navigation.currentBackStackEntryAsState()
    val games = container.gameService
    val wallets = container.walletService
    val payments = container.paymentService
    val prizes = container.prizeService

    val settings by container.settingsService.settings.collectAsStateWithLifecycle()

    val destination = entry?.destination
    val onTab = TABS.any { destination?.hasRoute(it.route::class) == true }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (onTab) {
                NavigationBar(
                    Modifier.drawBehind {
                        drawLine(INK, Offset.Zero, Offset(size.width, 0f), 4.dp.toPx())
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    TABS.forEach { tab ->
                        NavigationBarItem(
                            selected = destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true,
                            onClick = {
                                navigation.navigate(tab.route) {
                                    popUpTo(navigation.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { SymbolImage(tab.icon, 34.dp) },
                            label = { Text(tab.title) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        val back: () -> Unit = { navigation.popBackStack() }
        val open: (Any) -> Unit = { navigation.navigate(it) { launchSingleTop = true } }
        val direction = LocalLayoutDirection.current
        val area = PaddingValues(
            start = padding.calculateStartPadding(direction),
            end = padding.calculateEndPadding(direction),
            bottom = if (onTab) padding.calculateBottomPadding() else 0.dp,
        )
        val profile: @Composable () -> Unit = {
            ProfileMenu(username, settings.avatar, { open(SettingsRoute) }, container.authService::logout)
        }
        NavHost(navigation, startDestination = GamesRoute, modifier = Modifier.padding(area).consumeWindowInsets(area)) {
            composable<GamesRoute> {
                LobbyScreen(
                    viewModel = viewModel { LoadViewModel { games.lobby() } },
                    profile = profile,
                    onMachine = { open(SpinRoute(it)) },
                    onHistory = { open(HistoryRoute) },
                )
            }
            composable<SpinRoute> { route ->
                val code = route.toRoute<SpinRoute>().code
                SpinScreen(viewModel { SpinViewModel(games, wallets, code) }, container.sounds, back, { open(TopUpRoute) }, { open(PrizesRoute) })
            }
            composable<SettingsRoute> { SettingsScreen(container.settingsService, username, container.authService::logout, back) }
            composable<HistoryRoute> { HistoryScreen(viewModel { PageViewModel { games.rounds(it) } }, back) }
            composable<WalletRoute> {
                WalletScreen(
                    wallet = viewModel(key = "wallet") { LoadViewModel { wallets.wallet() } },
                    onTopUp = { open(TopUpRoute) },
                    onPayments = { open(PaymentsRoute) },
                    profile = profile,
                )
            }
            composable<TopUpRoute> { TopUpScreen(viewModel { TopUpViewModel(payments, wallets) }, back) }
            composable<PaymentsRoute> { PaymentsScreen(viewModel { PageViewModel { payments.payments(it) } }, back) }
            composable<PrizesRoute> { PrizesScreen(viewModel { PageViewModel { prizes.prizes(it) } }, prizes::image, settings.revealPrizes, profile) }
            composable<DonationsRoute> {
                DonationWallScreen(viewModel { PageViewModel { payments.donationWall(it) } }, onDonate = { open(DonateRoute) }, profile = profile)
            }
            composable<DonateRoute> { DonateScreen(viewModel { DonationViewModel(payments) }, back) }
        }
    }
}
