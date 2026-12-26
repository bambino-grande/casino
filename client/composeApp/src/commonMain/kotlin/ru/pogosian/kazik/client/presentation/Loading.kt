package ru.pogosian.kazik.client.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.pogosian.kazik.client.business.PAGE_SIZE
import ru.pogosian.kazik.client.business.exceptions.ApiException

data class LoadState<T>(val data: T?, val loading: Boolean, val error: String?)

class LoadViewModel<T>(private val loader: suspend () -> T) : ViewModel() {
    private val mutable = MutableStateFlow(LoadState<T>(data = null, loading = false, error = null))
    val state: StateFlow<LoadState<T>> = mutable

    fun load() {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            mutable.value = try {
                LoadState(loader(), loading = false, error = null)
            } catch (e: ApiException) {
                mutable.value.copy(loading = false, error = e.userMessage)
            }
        }
    }
}

data class PageState<T>(val items: List<T>?, val loading: Boolean, val error: String?, val hasMore: Boolean, val nextPage: Int)

class PageViewModel<T>(private val loader: suspend (page: Int) -> List<T>) : ViewModel() {
    private val mutable = MutableStateFlow(PageState<T>(items = null, loading = false, error = null, hasMore = false, nextPage = 0))
    val state: StateFlow<PageState<T>> = mutable

    fun refresh() = request(page = 0)

    fun loadMore() = request(mutable.value.nextPage)

    private fun request(page: Int) {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val items = loader(page)
                mutable.update {
                    PageState(
                        items = if (page == 0) items else it.items.orEmpty() + items,
                        loading = false,
                        error = null,
                        hasMore = items.size == PAGE_SIZE,
                        nextPage = page + 1,
                    )
                }
            } catch (e: ApiException) {
                mutable.update { it.copy(loading = false, error = e.userMessage) }
            }
        }
    }
}
