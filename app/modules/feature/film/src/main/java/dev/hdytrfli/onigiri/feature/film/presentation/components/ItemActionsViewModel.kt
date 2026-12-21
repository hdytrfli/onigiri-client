package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.swr.SwrStore
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.launch

/** Applies card-level media actions and refreshes any cached media lists afterwards. */
@HiltViewModel
class ItemActionsViewModel
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val swrStore: SwrStore,
    private val mediaStateSync: MediaStateSync,
    private val refresher: ItemContentRefresher,
) : ViewModel() {
    fun loadItemForActions(itemId: UUID, onLoaded: (FindroidItem?) -> Unit) {
        viewModelScope.launch {
            val item = runCatching { repository.getItem(itemId) }.getOrNull()
            if (item != null) onLoaded(item)
        }
    }

    fun setFavorite(item: FindroidItem, favorite: Boolean) {
        propagateItemUpdate(
            swrStore,
            mediaStateSync,
            ItemPatch(itemId = item.id, favorite = favorite, item = item),
        )
        viewModelScope.launch {
            val result = runCatching {
                if (favorite) repository.markAsFavorite(item.id)
                else repository.unmarkAsFavorite(item.id)
            }
            if (result.isSuccess) {
                swrStore.invalidateMediaLists()
            } else {
                propagateItemUpdate(
                    swrStore,
                    mediaStateSync,
                    ItemPatch(itemId = item.id, replacement = item),
                )
            }
        }
    }

    fun setPlayed(item: FindroidItem, played: Boolean) {
        propagateItemUpdate(
            swrStore,
            mediaStateSync,
            ItemPatch(
                itemId = item.id,
                played = played,
                resetPlaybackPosition = played,
                item = item,
            ),
        )
        viewModelScope.launch {
            val result = runCatching {
                if (played) repository.markAsPlayed(item.id) else repository.markAsUnplayed(item.id)
            }
            if (result.isSuccess) {
                refresher.refreshAfterPlayed(item.id)
                swrStore.invalidateMediaLists()
            } else {
                propagateItemUpdate(
                    swrStore,
                    mediaStateSync,
                    ItemPatch(itemId = item.id, replacement = item),
                )
            }
        }
    }

    fun refreshMediaLists() {
        swrStore.invalidateMediaLists()
    }
}
