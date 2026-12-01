package dev.hdytrfli.onigiri.feature.film.presentation.mediadetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.models.MetadataRefreshOption
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Backs the refresh-metadata dialog shared by detail pages and list cards. */
@HiltViewModel
class RefreshMetadataViewModel @Inject constructor(private val repository: JellyfinRepository) :
    ViewModel() {
    private val _state = MutableStateFlow(RefreshMetadataState())
    val state = _state.asStateFlow()

    private val eventsChannel = Channel<RefreshMetadataEvent>()
    val events = eventsChannel.receiveAsFlow()

    private var adminLoaded = false

    /** Admins are the only users allowed to refresh metadata, exactly like Jellyfin web. */
    fun loadAdmin() {
        if (adminLoaded) return
        adminLoaded = true
        viewModelScope.launch {
            val canManage =
                try {
                    repository.getUserPolicy()?.isAdministrator == true
                } catch (_: Exception) {
                    false
                }
            _state.update { it.copy(canManage = canManage) }
        }
    }

    fun refresh(
        itemId: UUID,
        option: MetadataRefreshOption,
        replaceAllImages: Boolean,
        regenerateTrickplay: Boolean,
    ) {
        if (_state.value.isRefreshing) return
        _state.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            try {
                repository.refreshMetadata(
                    itemId = itemId,
                    option = option,
                    replaceAllImages = replaceAllImages,
                    regenerateTrickplay = regenerateTrickplay,
                )
                eventsChannel.send(RefreshMetadataEvent.Queued)
            } catch (e: Exception) {
                eventsChannel.send(RefreshMetadataEvent.Error(e))
            } finally {
                _state.update { it.copy(isRefreshing = false) }
            }
        }
    }
}

data class RefreshMetadataState(
    val canManage: Boolean = false,
    val isRefreshing: Boolean = false,
)

sealed interface RefreshMetadataEvent {
    data object Queued : RefreshMetadataEvent

    data class Error(val exception: Exception) : RefreshMetadataEvent
}
