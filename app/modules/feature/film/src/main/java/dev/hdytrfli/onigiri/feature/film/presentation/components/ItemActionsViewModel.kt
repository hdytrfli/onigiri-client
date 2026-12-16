package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.swr.SwrStore
import javax.inject.Inject
import kotlinx.coroutines.launch

/** Applies card-level media actions and refreshes any cached media lists afterwards. */
@HiltViewModel
class ItemActionsViewModel
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val swrStore: SwrStore,
) : ViewModel() {
    fun toggleFavorite(item: FindroidItem) {
        viewModelScope.launch {
            val result = runCatching {
                if (item.favorite) repository.unmarkAsFavorite(item.id)
                else repository.markAsFavorite(item.id)
            }
            if (result.isSuccess) swrStore.invalidateMediaLists()
        }
    }

    fun togglePlayed(item: FindroidItem) {
        viewModelScope.launch {
            val result = runCatching {
                if (item.played) repository.markAsUnplayed(item.id)
                else repository.markAsPlayed(item.id)
            }
            if (result.isSuccess) swrStore.invalidateMediaLists()
        }
    }

    fun refreshMediaLists() {
        swrStore.invalidateMediaLists()
    }
}
