package ru.pogosian.kazik.client.presentation.prizes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Size
import ru.pogosian.kazik.client.business.exceptions.ApiException
import ru.pogosian.kazik.client.business.rewards.Prize
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.presentation.PageViewModel
import ru.pogosian.kazik.client.presentation.components.ErrorBlock
import ru.pogosian.kazik.client.presentation.components.InfoCard
import ru.pogosian.kazik.client.presentation.components.Screen
import ru.pogosian.kazik.client.presentation.components.SecondaryButton
import ru.pogosian.kazik.client.presentation.formatDate
import ru.pogosian.kazik.client.presentation.pageItems
import ru.pogosian.kazik.client.presentation.spin.INK
import ru.pogosian.kazik.client.presentation.spin.LIME
import ru.pogosian.kazik.client.presentation.spin.PAPER

@Composable
fun PrizesScreen(viewModel: PageViewModel<Prize>, loadImage: suspend (String) -> ByteArray, reveal: Boolean, profile: @Composable () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }
    val opened = remember { mutableStateOf(emptySet<String>()) }

    val catalog = rememberSaveable { mutableStateOf(false) }

    Screen(title = tr("Призы", "Prizes"), action = profile, onRefresh = viewModel::refresh, refreshing = state.loading) {
        SecondaryButton(tr("Какие бывают призы", "What prizes are there"), { catalog.value = true })
        if (catalog.value) CatalogDialog { catalog.value = false }
        pageItems(
            state,
            tr("Призов пока нет. Их дают за джекпот: соберите капибар в ряд.", "No prizes yet. Win a jackpot by lining up capybaras."),
            viewModel::refresh,
            viewModel::loadMore,
        ) { prize ->
            val hidden = !reveal && prize.prizeId !in opened.value
            val rarity = RARITIES.firstOrNull { it.code == prize.rarity } ?: RARITIES.first()
            InfoCard(color = rarity.color) {
                Text(rarity.title.uppercase(), fontWeight = FontWeight.Black)
                val toggle = { opened.value = if (hidden) opened.value + prize.prizeId else opened.value - prize.prizeId }
                PrizeImage(prize.imageUrl, loadImage, hidden, if (reveal) null else toggle)
                Text(tr("Получен ${formatDate(prize.grantedAt)}", "Received ${formatDate(prize.grantedAt)}"))
            }
        }
    }
}

private const val HIDDEN_PIXELS = 20

private class Rarity(val code: String, val title: String, val chance: String, val content: String, val color: Color)

private val RARITIES
    get() = listOf(
        Rarity("COMMON", tr("Обычная", "Common"), tr("почти всегда", "almost always"), tr("капибары", "capybaras"), PAPER),
        Rarity("RARE", tr("Редкая", "Rare"), tr("1 из 100", "1 in 100"), tr("крольчиха", "the bunny"), Color(0xFF4FC3F7)),
        Rarity("EPIC", tr("Эпическая", "Epic"), tr("1 из 1000", "1 in 1,000"), tr("крольчиха с сердечком", "the bunny with a heart"), Color(0xFFB388FF)),
        Rarity("SECRET", tr("Секретная", "Secret"), tr("1 из 10 000", "1 in 10,000"), "???", LIME),
    )

@Composable
private fun CatalogDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        shape = RoundedCornerShape(28.dp),
        title = { Text(tr("Какие бывают призы", "What prizes are there"), fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Приз выпадает за джекпот. Редкость картинки выбирается случайно.", "A prize drops with a jackpot. The picture's rarity is random."))
                RARITIES.forEach { rarity ->
                    Column(
                        Modifier.fillMaxWidth().background(rarity.color, RoundedCornerShape(16.dp)).border(2.dp, INK, RoundedCornerShape(16.dp)).padding(12.dp),
                    ) {
                        Text("${rarity.title} · ${rarity.chance}", color = INK, fontWeight = FontWeight.Black)
                        Text(rarity.content, color = INK)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(tr("Понятно", "Got it")) } },
    )
}

@Composable
private fun PrizeImage(url: String, load: suspend (String) -> ByteArray, hidden: Boolean, onToggle: (() -> Unit)?) {
    val bytes = remember(url) { mutableStateOf<ByteArray?>(null) }
    val error = remember(url) { mutableStateOf<String?>(null) }
    val attempt = remember(url) { mutableStateOf(0) }
    LaunchedEffect(url, attempt.value) {
        if (bytes.value != null) return@LaunchedEffect
        error.value = null
        try {
            bytes.value = load(url)
        } catch (e: ApiException) {
            error.value = e.userMessage
        }
    }
    val message = error.value
    if (message != null) {
        ErrorBlock(message, onRetry = { attempt.value++ })
        return
    }
    val click = if (onToggle == null) Modifier else Modifier.clickable(onClick = onToggle)
    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).then(click), contentAlignment = Alignment.Center) {
        val data = bytes.value
        if (data == null) {
            CircularProgressIndicator()
        } else {
            val request = ImageRequest.Builder(LocalPlatformContext.current)
                .data(data)
                .apply { if (hidden) size(HIDDEN_PIXELS).precision(Precision.EXACT) else size(Size.ORIGINAL) }
                .build()
            AsyncImage(
                request,
                contentDescription = if (hidden) tr("Скрытый приз", "Hidden prize") else tr("Картинка-приз", "Prize picture"),
                modifier = Modifier.fillMaxSize().then(if (hidden) Modifier.blur(18.dp) else Modifier),
                contentScale = ContentScale.Fit,
            )
            if (hidden) {
                Text(
                    tr("Нажмите, чтобы открыть", "Tap to reveal"),
                    color = PAPER,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.background(INK, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}
