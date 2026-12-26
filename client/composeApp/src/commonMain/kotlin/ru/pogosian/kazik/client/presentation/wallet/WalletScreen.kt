package ru.pogosian.kazik.client.presentation.wallet

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.painterResource
import ru.pogosian.kazik.client.business.payments.Payment
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.business.wallet.Wallet
import ru.pogosian.kazik.client.presentation.LoadViewModel
import ru.pogosian.kazik.client.presentation.PageViewModel
import ru.pogosian.kazik.client.presentation.components.ErrorBlock
import ru.pogosian.kazik.client.presentation.components.InfoCard
import ru.pogosian.kazik.client.presentation.components.LabeledRow
import ru.pogosian.kazik.client.presentation.components.LoadingBlock
import ru.pogosian.kazik.client.presentation.components.PrimaryButton
import ru.pogosian.kazik.client.presentation.components.Screen
import ru.pogosian.kazik.client.presentation.components.SecondaryButton
import ru.pogosian.kazik.client.presentation.formatDate
import ru.pogosian.kazik.client.presentation.pageItems
import ru.pogosian.kazik.client.presentation.spin.LIME
import ru.pogosian.kazik.client.resources.Res
import ru.pogosian.kazik.client.resources.capy_tulip

private val PAYMENT_STATUS
    get() = mapOf(
        "CREATED" to tr("обрабатывается", "processing"),
        "SUCCEEDED" to tr("прошёл", "succeeded"),
        "FAILED" to tr("отклонён", "rejected"),
        "EXPIRED" to tr("истёк", "expired"),
    )

@Composable
fun WalletScreen(wallet: LoadViewModel<Wallet>, onTopUp: () -> Unit, onPayments: () -> Unit, profile: @Composable () -> Unit) {
    val balance by wallet.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { wallet.load() }

    Screen(title = tr("Кошелёк", "Wallet"), action = profile, onRefresh = wallet::load, refreshing = balance.loading) {
        balance.error?.let { ErrorBlock(it, onRetry = wallet::load) }
        val data = balance.data
        if (data == null) {
            if (balance.loading) LoadingBlock()
        } else {
            InfoCard(color = LIME) {
                Image(painterResource(Res.drawable.capy_tulip), null, Modifier.size(140.dp).align(Alignment.CenterHorizontally))
                Text(tr("Баланс", "Balance"))
                Text("${data.balance} ${data.currency}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
            }
        }
        PrimaryButton(tr("Пополнить картой", "Top up by card"), onTopUp)
        SecondaryButton(tr("Мои платежи", "My payments"), onPayments)
    }
}

@Composable
fun PaymentsScreen(viewModel: PageViewModel<Payment>, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }

    Screen(title = tr("Мои платежи", "My payments"), onBack = onBack, onRefresh = viewModel::refresh, refreshing = state.loading) {
        pageItems(state, tr("Платежей пока нет.", "No payments yet."), viewModel::refresh, viewModel::loadMore) { payment ->
            InfoCard {
                LabeledRow(
                    if (payment.purpose ==
                        "AUTHOR_DONATION"
                    ) {
                        tr("Донат автору", "Donation to the author")
                    } else {
                        tr("Пополнение", "Top-up")
                    },
                    "${payment.amount} ₽",
                )
                LabeledRow(formatDate(payment.createdAt), PAYMENT_STATUS[payment.status] ?: payment.status)
            }
        }
    }
}
