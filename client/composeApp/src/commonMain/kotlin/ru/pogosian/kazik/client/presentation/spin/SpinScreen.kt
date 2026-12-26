package ru.pogosian.kazik.client.presentation.spin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.pogosian.kazik.client.business.Money
import ru.pogosian.kazik.client.business.games.SlotMachine
import ru.pogosian.kazik.client.business.games.SpinResult
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.presentation.components.Capybara
import ru.pogosian.kazik.client.presentation.components.ConfirmDialog
import ru.pogosian.kazik.client.presentation.components.ErrorBlock
import ru.pogosian.kazik.client.presentation.components.LoadingBlock
import ru.pogosian.kazik.client.presentation.components.LocalDarkTheme
import ru.pogosian.kazik.client.presentation.components.SlowHint
import ru.pogosian.kazik.client.presentation.components.StatusBarFade
import ru.pogosian.kazik.client.presentation.components.SymbolRow
import ru.pogosian.kazik.client.presentation.components.machineStyle
import ru.pogosian.kazik.client.presentation.sound.SoundPlayer

@Composable
fun SpinScreen(viewModel: SpinViewModel, sounds: SoundPlayer, onBack: () -> Unit, onTopUp: () -> Unit, onPrizes: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }
    val rules = rememberSaveable { mutableStateOf(false) }

    ArcadeTheme {
        Box(Modifier.fillMaxSize()) {
            Sunburst(state.spinning, Modifier.matchParentSize())
            CompositionLocalProvider(LocalContentColor provides if (LocalDarkTheme.current) PAPER else INK) {
                Column(
                    Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Header(state.balance?.let { "$it" }, onBack)
                    state.loadError?.let { ErrorBlock(it, onRetry = viewModel::load) }
                    val machine = state.machine
                    if (machine == null) {
                        if (state.loading) LoadingBlock()
                    } else {
                        Title(machine.title)
                        val result = state.result
                        Reels(
                            color = machineStyle(machine.code).color,
                            mechanic = machine.mechanic,
                            spinning = state.spinning,
                            roundId = result?.roundId,
                            result = result?.takeIf { it.status == "COMPLETED" }?.reels,
                            winningCells = result?.winningCells.orEmpty(),
                            win = result != null && result.win > Money(0),
                            sounds = sounds,
                            onSettled = viewModel::reelsStopped,
                        )
                        if (result != null && !state.reelsMoving) Verdict(result)

                        val pending = state.pending
                        if (pending != null && !state.spinning) {
                            ErrorBlock(
                                (state.error?.let { "$it\n\n" } ?: "") +
                                    tr(
                                        "Неизвестно, прошёл ли спин со ставкой ${pending.bet} наеБ. ",
                                        "The ${pending.bet} NB spin may or may not have gone through. ",
                                    ) +
                                    tr(
                                        "Проверка повторит тот же запрос — вторая ставка не спишется.",
                                        "Checking repeats the same request — you won't be charged twice.",
                                    ),
                                onRetry = viewModel::checkPending,
                                retryText = tr("Узнать результат спина", "Check the spin result"),
                            )
                            WideButton(tr("Не проверять (результат будет в истории)", "Skip (the result will be in history)"), PAPER, viewModel::forgetPending)
                        } else {
                            state.error?.let { ErrorBlock(it) }
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                BetPanel(state.bet, state.betError, machine, !state.reelsMoving, viewModel::bet, Modifier.weight(1f))
                                SpinButton(busy = state.reelsMoving, onClick = viewModel::requestSpin)
                            }
                        }
                        SlowHint(state.spinning)
                        WideButton(tr("Пополнить кошелёк", "Top up wallet"), LIME, onTopUp, enabled = !state.reelsMoving)
                        WideButton(tr("Правила и выплаты", "Rules and payouts"), PAPER, { rules.value = true })
                        if (rules.value) RulesDialog(machine) { rules.value = false }
                    }
                }
            }
            StatusBarFade(arcadeBackground())
        }

        state.confirmBet?.let { bet ->
            ConfirmDialog(
                title = tr("Поставить $bet наеБ.?", "Bet $bet NB?"),
                text = tr(
                    "Ставку нельзя отменить. Для следующих спинов с этой же суммой спрашивать не будем.",
                    "A bet can't be undone. We won't ask again for the same amount.",
                ),
                confirmText = tr("Поставить", "Place bet"),
                onConfirm = viewModel::confirmSpin,
                onDismiss = viewModel::dismissConfirm,
            )
        }

        if (state.showJackpot && !state.reelsMoving) {
            AlertDialog(
                onDismissRequest = viewModel::dismissJackpot,
                icon = { Capybara(72.dp) },
                title = { Text(tr("Джекпот!", "Jackpot!")) },
                text = {
                    Text(tr("Картинка-приз появится в разделе «Призы» через несколько секунд.", "The prize picture will appear in “Prizes” in a few seconds."))
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.dismissJackpot()
                        onPrizes()
                    }) { Text(tr("Открыть призы", "Open prizes")) }
                },
                dismissButton = { TextButton(onClick = viewModel::dismissJackpot) { Text(tr("Позже", "Later")) } },
            )
        }
    }
}

@Composable
private fun Header(balance: String?, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        ArcadeButton(onBack, PAPER, Modifier.size(52.dp), radius = 26.dp, label = tr("Назад", "Back")) {
            Text("←", color = INK, fontSize = 24.sp, fontWeight = FontWeight.Black)
        }
        Column(
            Modifier.graphicsLayer { rotationZ = 3f }.sticker(LIME, 14.dp, 5.dp).padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(tr("БАЛАНС, наеБ.", "BALANCE, NB"), color = INK, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(balance ?: tr("недоступен", "unavailable"), color = INK, fontSize = 22.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun Title(title: String) {
    val first = title.substringBefore(' ').uppercase()
    val rest = title.substringAfter(' ', "").uppercase()
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        PosterText(first, if (first.length > 8) 42 else 56, shade = INK)
        if (rest.isNotEmpty()) {
            Text(
                rest,
                color = INK,
                fontWeight = FontWeight.Black,
                fontSize = 16.sp,
                letterSpacing = 4.sp,
                modifier = Modifier.padding(top = 56.dp).graphicsLayer { rotationZ = -4f }
                    .sticker(TANGERINE, 8.dp, 4.dp).padding(horizontal = 14.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun Verdict(result: SpinResult) {
    val won = result.status == "COMPLETED" && result.win > Money(0)
    Column(
        Modifier.fillMaxWidth().graphicsLayer { rotationZ = if (won) -2f else 1f }
            .sticker(if (won) LIME else PAPER).padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val (headline, details) = when {
            result.status == "REJECTED" -> tr("МИМО КАССЫ", "NO CASH") to tr("Ставка не принята: не хватило наеБАЛЛОВ.", "Bet rejected: not enough naeBALLS.")
            result.status != "COMPLETED" -> tr("СЕКУНДУ…", "ONE SEC…") to tr("Раунд ещё выполняется.", "The round is still in progress.")
            result.jackpotWin > Money(0) -> tr("ДЖЕКПОТ!", "JACKPOT!") to tr("Выигрыш ${result.win} наеБ.", "You won ${result.win} NB")
            won -> "+${result.win}" to tr("Выигрыш ${result.win} наеБ.", "You won ${result.win} NB")
            else -> tr("НЕ СЕГОДНЯ", "NOT TODAY") to tr("Без выигрыша. Ставка ${result.bet} наеБ.", "No win. Bet ${result.bet} NB")
        }
        Text(headline, color = INK, fontSize = 30.sp, fontWeight = FontWeight.Black)
        Text(details, color = INK, textAlign = TextAlign.Center)
    }
}

@Composable
private fun BetPanel(bet: String, error: String?, machine: SlotMachine, enabled: Boolean, onChange: (String) -> Unit, modifier: Modifier) {
    Column(modifier.sticker(PAPER).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            tr("СТАВКА ${machine.minBet}–${machine.maxBet}", "BET ${machine.minBet}–${machine.maxBet}"),
            color = INK,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        BasicTextField(
            bet,
            onChange,
            enabled = enabled,
            singleLine = true,
            textStyle = TextStyle(color = INK, fontSize = 34.sp, fontWeight = FontWeight.Black),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = tr("Ставка", "Bet") },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("10", "50", "100").forEach { value ->
                val chosen = bet == value
                Text(
                    value,
                    color = if (chosen) PAPER else INK,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                        .background(if (chosen) INK else PAPER, CircleShape)
                        .border(2.dp, INK, CircleShape)
                        .clickable(enabled = enabled) { onChange(value) }
                        .padding(vertical = 6.dp),
                )
            }
        }
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
    }
}

@Composable
private fun SpinButton(busy: Boolean, onClick: () -> Unit) {
    ArcadeButton(onClick, TANGERINE, Modifier.size(124.dp), enabled = !busy, radius = 62.dp, label = tr("Крутить барабаны", "Spin the reels")) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = INK, strokeWidth = 3.dp)
            Text(if (busy) tr("КРУТИМ", "SPINNING") else tr("КРУТИТЬ", "SPIN"), color = INK, fontSize = 20.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun WideButton(text: String, color: Color, onClick: () -> Unit, enabled: Boolean = true) {
    ArcadeButton(onClick, color, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = enabled) {
        Text(text, color = INK, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    }
}

@Composable
private fun RulesDialog(machine: SlotMachine, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        CompositionLocalProvider(LocalContentColor provides INK) {
            Column(
                Modifier.fillMaxWidth().sticker(PAPER, 20.dp).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Receipt(machine)
                WideButton(tr("Понятно", "Got it"), LIME, onClose)
            }
        }
    }
}

@Composable
private fun ColumnScope.Receipt(machine: SlotMachine) {
    Text(
        tr("*** ВЫПЛАТЫ · МНОЖИТЕЛЬ СТАВКИ ***", "*** PAYOUTS · BET MULTIPLIER ***"),
        color = INK,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        modifier = Modifier.align(Alignment.CenterHorizontally),
    )
    Note(
        when (machine.mechanic) {
            "GRID" -> tr(
                "Поле 3×3. Платят три одинаковых на любой из пяти линий: три строки и две диагонали. Выигрыши линий складываются.",
                "A 3×3 field. Three in a row pays on any of five lines: three rows and two diagonals. Line wins add up.",
            )

            "FIVE" -> tr(
                "Пять барабанов. Считаются одинаковые символы подряд, начиная с левого. Числа — за три, четыре и пять в ряд.",
                "Five reels. Matching symbols are counted from the leftmost one. Numbers are for three, four and five in a row.",
            )

            "RESPIN" -> tr(
                "Выпала пара — она удерживается, а третий барабан бесплатно крутится ещё раз.",
                "A pair is held and the third reel spins once more for free.",
            )

            else -> tr("Три барабана, одна линия посередине.", "Three reels, one line in the middle.")
        },
    )
    val five = machine.mechanic == "FIVE"
    machine.threeOfKind.entries.sortedBy { it.value }.forEach { (code, multiplier) ->
        val pays = if (five) "$multiplier · ×${multiplier * machine.fourFactor} · ×${multiplier * machine.fiveFactor}" else "$multiplier"
        PayoutRow(List(3) { code }, pays)
    }
    if (machine.twoCherries > 0) PayoutRow(List(2) { "CHERRY" }, machine.twoCherries)
    if (machine.twoCapybaras > 0) PayoutRow(List(2) { "CAPY" }, machine.twoCapybaras)
    if (five) PayoutRow(List(3) { "CAPY" }, machine.twoCapybaras * machine.fourFactor)
    Note(
        when (machine.mechanic) {
            "GRID" -> tr("Три капибары на линии — джекпот и картинка-приз.", "Three capybaras on a line: jackpot and a prize picture.")
            "FIVE" -> tr("Четыре капибары подряд — джекпот и картинка-приз.", "Four capybaras in a row: jackpot and a prize picture.")
            else -> tr("Три капибары — джекпот и картинка-приз.", "Three capybaras: jackpot and a prize picture.")
        },
    )
}

@Composable
private fun Note(text: String) = Text(text, color = INK, fontFamily = FontFamily.Monospace, fontSize = 12.sp)

@Composable
private fun PayoutRow(codes: List<String>, multiplier: Any) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SymbolRow(codes, 28.dp)
        Text(
            " · · · · · · · · · · · · · · · · · · · ·",
            color = INK,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(1f).clipToBounds(),
        )
        Text("×$multiplier", color = INK, fontFamily = FontFamily.Monospace, fontSize = 16.sp, fontWeight = FontWeight.Black)
    }
}
