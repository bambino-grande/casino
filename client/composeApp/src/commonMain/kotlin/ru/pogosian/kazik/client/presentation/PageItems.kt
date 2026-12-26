package ru.pogosian.kazik.client.presentation

import androidx.compose.runtime.Composable
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.presentation.components.EmptyBlock
import ru.pogosian.kazik.client.presentation.components.ErrorBlock
import ru.pogosian.kazik.client.presentation.components.LoadingBlock
import ru.pogosian.kazik.client.presentation.components.SecondaryButton

@Composable
fun <T> pageItems(state: PageState<T>, emptyText: String, onRefresh: () -> Unit, onMore: () -> Unit, item: @Composable (T) -> Unit) {
    state.error?.let { ErrorBlock(it, onRetry = onRefresh) }
    val items = state.items
    if (items != null) {
        if (items.isEmpty()) EmptyBlock(emptyText)
        items.forEach { item(it) }
    }
    if (state.loading) LoadingBlock()
    if (state.hasMore && !state.loading) SecondaryButton(tr("Показать ещё", "Show more"), onMore)
}
