package dev.hdytrfli.onigiri.repository

import android.content.Context
import android.net.Uri
import dev.hdytrfli.onigiri.api.JellyfinApi
import dev.hdytrfli.onigiri.database.ServerDatabaseDao
import dev.hdytrfli.onigiri.models.FindroidCollection
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidGenre
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidMusicAlbum
import dev.hdytrfli.onigiri.models.FindroidMusicArtist
import dev.hdytrfli.onigiri.models.FindroidMusicSong
import dev.hdytrfli.onigiri.models.FindroidPerson
import dev.hdytrfli.onigiri.models.FindroidSeason
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.models.FindroidSource
import dev.hdytrfli.onigiri.models.MetadataRefreshOption
import dev.hdytrfli.onigiri.models.PlaybackStream
import dev.hdytrfli.onigiri.models.RecommendationCategory
import dev.hdytrfli.onigiri.models.RecommendationKind
import dev.hdytrfli.onigiri.models.SortBy
import dev.hdytrfli.onigiri.models.SortOrder
import dev.hdytrfli.onigiri.models.toFindroidBook
import dev.hdytrfli.onigiri.models.toFindroidCollection
import dev.hdytrfli.onigiri.models.toFindroidEpisode
import dev.hdytrfli.onigiri.models.toFindroidItem
import dev.hdytrfli.onigiri.models.toFindroidMovie
import dev.hdytrfli.onigiri.models.toFindroidMusicAlbum
import dev.hdytrfli.onigiri.models.toFindroidMusicArtist
import dev.hdytrfli.onigiri.models.toFindroidMusicFavorite
import dev.hdytrfli.onigiri.models.toFindroidMusicSong
import dev.hdytrfli.onigiri.models.toFindroidPerson
import dev.hdytrfli.onigiri.models.toFindroidSeason
import dev.hdytrfli.onigiri.models.toFindroidShow
import dev.hdytrfli.onigiri.models.toFindroidSource
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.extensions.get
import org.jellyfin.sdk.model.FileInfo
import org.jellyfin.sdk.model.api.AlbumInfo
import org.jellyfin.sdk.model.api.AlbumInfoRemoteSearchQuery
import org.jellyfin.sdk.model.api.ArtistInfo
import org.jellyfin.sdk.model.api.ArtistInfoRemoteSearchQuery
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemDtoQueryResult
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.DeviceOptionsDto
import org.jellyfin.sdk.model.api.DeviceProfile
import org.jellyfin.sdk.model.api.DirectPlayProfile
import org.jellyfin.sdk.model.api.DlnaProfileType
import org.jellyfin.sdk.model.api.EncodingContext
import org.jellyfin.sdk.model.api.GeneralCommandType
import org.jellyfin.sdk.model.api.ImageInfo
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.MetadataRefreshMode
import org.jellyfin.sdk.model.api.MovieInfo
import org.jellyfin.sdk.model.api.MovieInfoRemoteSearchQuery
import org.jellyfin.sdk.model.api.PlayMethod
import org.jellyfin.sdk.model.api.PlaybackInfoDto
import org.jellyfin.sdk.model.api.PlaybackOrder
import org.jellyfin.sdk.model.api.PlaybackProgressInfo
import org.jellyfin.sdk.model.api.PlaybackStartInfo
import org.jellyfin.sdk.model.api.PlaybackStopInfo
import org.jellyfin.sdk.model.api.PublicSystemInfo
import org.jellyfin.sdk.model.api.RecommendationType
import org.jellyfin.sdk.model.api.RemoteImageInfo
import org.jellyfin.sdk.model.api.RemoteSearchResult
import org.jellyfin.sdk.model.api.RemoteSubtitleInfo
import org.jellyfin.sdk.model.api.RepeatMode
import org.jellyfin.sdk.model.api.SearchHint
import org.jellyfin.sdk.model.api.SeriesInfo
import org.jellyfin.sdk.model.api.SeriesInfoRemoteSearchQuery
import org.jellyfin.sdk.model.api.SessionInfoDto
import org.jellyfin.sdk.model.api.SortOrder as ItemSortOrder
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.jellyfin.sdk.model.api.SubtitleProfile
import org.jellyfin.sdk.model.api.TranscodingProfile
import org.jellyfin.sdk.model.api.UpdateUserItemDataDto
import org.jellyfin.sdk.model.api.UserConfiguration
import org.jellyfin.sdk.model.api.UserPolicy
import org.jellyfin.sdk.model.api.request.GetGenresRequest
import org.jellyfin.sdk.model.api.request.GetSearchHintsRequest
import org.jellyfin.sdk.model.api.request.GetSimilarArtistsRequest
import org.jellyfin.sdk.model.api.request.GetSimilarItemsRequest
import timber.log.Timber

class JellyfinRepositoryImpl(
    private val context: Context,
    private val jellyfinApi: JellyfinApi,
    private val database: ServerDatabaseDao,
    private val appPreferences: AppPreferences,
) : JellyfinRepository {
    // Cached so opening a detail screen doesn't re-fetch the policy every time. Invalidated when
    // the signed-in user changes.
    private var cachedUserPolicy: UserPolicy? = null
    private var cachedUserPolicyUserId: UUID? = null

    override suspend fun getPublicSystemInfo(): PublicSystemInfo =
        withContext(Dispatchers.IO) { jellyfinApi.systemApi.getPublicSystemInfo().content }

    override suspend fun getUserViews(): List<BaseItemDto> =
        withContext(Dispatchers.IO) {
            jellyfinApi.viewsApi.getUserViews(jellyfinApi.userId!!).content.items
        }

    override suspend fun getEpisode(itemId: UUID): FindroidEpisode =
        withContext(Dispatchers.IO) {
            jellyfinApi.userLibraryApi
                .getItem(itemId, jellyfinApi.userId!!)
                .content
                .toFindroidEpisode(this@JellyfinRepositoryImpl, database)
                ?: error("Episode $itemId could not be mapped from the server response")
        }

    override suspend fun getMovie(itemId: UUID): FindroidMovie =
        withContext(Dispatchers.IO) {
            jellyfinApi.userLibraryApi
                .getItem(itemId, jellyfinApi.userId!!)
                .content
                .toFindroidMovie(this@JellyfinRepositoryImpl, database)
        }

    override suspend fun getSimilarItems(itemId: UUID): List<FindroidItem> =
        withContext(Dispatchers.IO) {
            jellyfinApi.libraryApi
                .getSimilarItems(
                    GetSimilarItemsRequest(
                        itemId = itemId,
                        userId = jellyfinApi.userId,
                        limit = 12,
                        fields = listOf(ItemFields.PRIMARY_IMAGE_ASPECT_RATIO),
                    )
                )
                .content
                .items
                ?.mapNotNull { it.toFindroidItem(this@JellyfinRepositoryImpl, database) }
                .orEmpty()
        }

    override suspend fun getSimilarArtists(artistId: UUID): List<FindroidMusicArtist> =
        withContext(Dispatchers.IO) {
            jellyfinApi.libraryApi
                .getSimilarArtists(
                    GetSimilarArtistsRequest(
                        itemId = artistId,
                        userId = jellyfinApi.userId,
                        limit = 12,
                        fields = listOf(ItemFields.PRIMARY_IMAGE_ASPECT_RATIO),
                    )
                )
                .content
                .items
                ?.map { it.toFindroidMusicArtist(this@JellyfinRepositoryImpl) }
                .orEmpty()
        }

    override suspend fun getItemCollections(itemId: UUID): List<FindroidItem> =
        withContext(Dispatchers.IO) {
            jellyfinApi.api
                .get<BaseItemDtoQueryResult>(
                    "/Items/{itemId}/Collections",
                    mapOf("itemId" to itemId),
                    mapOf(
                        "userId" to jellyfinApi.userId,
                        "fields" to ItemFields.PRIMARY_IMAGE_ASPECT_RATIO.serialName,
                    ),
                )
                .content
                .items
                ?.mapNotNull { it.toFindroidItem(this@JellyfinRepositoryImpl, database) }
                .orEmpty()
        }

    override suspend fun getAdditionalParts(itemId: UUID): List<BaseItemDto> =
        withContext(Dispatchers.IO) {
            jellyfinApi.videosApi.getAdditionalPart(itemId = itemId).content.items
        }

    override suspend fun getShow(itemId: UUID): FindroidShow =
        withContext(Dispatchers.IO) {
            jellyfinApi.userLibraryApi
                .getItem(itemId, jellyfinApi.userId!!)
                .content
                .toFindroidShow(this@JellyfinRepositoryImpl)
        }

    override suspend fun getSeason(itemId: UUID): FindroidSeason =
        withContext(Dispatchers.IO) {
            jellyfinApi.userLibraryApi
                .getItem(itemId, jellyfinApi.userId!!)
                .content
                .toFindroidSeason(this@JellyfinRepositoryImpl)
        }

    override suspend fun getLibraries(): List<FindroidCollection> =
        withContext(Dispatchers.IO) {
            jellyfinApi.itemsApi.getItems(jellyfinApi.userId!!).content.items.mapNotNull {
                it.toFindroidCollection(this@JellyfinRepositoryImpl)
            }
        }

    override suspend fun getItem(itemId: UUID): FindroidItem? =
        withContext(Dispatchers.IO) {
            jellyfinApi.itemsApi
                .getItems(
                    jellyfinApi.userId!!,
                    ids = listOf(itemId),
                    fields =
                        listOf(
                            ItemFields.OVERVIEW,
                            ItemFields.PEOPLE,
                            ItemFields.PRIMARY_IMAGE_ASPECT_RATIO,
                            ItemFields.STUDIOS,
                            ItemFields.GENRES,
                            ItemFields.TAGS,
                            ItemFields.PROVIDER_IDS,
                            ItemFields.PRODUCTION_LOCATIONS,
                            ItemFields.EXTERNAL_URLS,
                            ItemFields.MEDIA_SOURCES,
                            ItemFields.ITEM_COUNTS,
                            ItemFields.RECURSIVE_ITEM_COUNT,
                            ItemFields.PATH,
                        ),
                )
                .content
                .items
                .firstOrNull()
                ?.toFindroidItem(this@JellyfinRepositoryImpl, database)
        }

    override suspend fun getMusicArtists(): List<FindroidMusicArtist> =
        withContext(Dispatchers.IO) {
            // Jellyfin's /Items endpoint is not scoped to a library for music artists, so a
            // global MusicArtist query also returns contributors from audiobook libraries. Query
            // the Artists endpoint per music library instead, matching jellyfin-web.
            val libraryIds = getMusicLibraryIds()
            val items = buildList {
                if (libraryIds.isEmpty()) {
                    addAll(
                        jellyfinApi.artistsApi
                            .getAlbumArtists(
                                userId = jellyfinApi.userId,
                                fields = listOf(ItemFields.ITEM_COUNTS),
                                sortBy = listOf(ItemSortBy.fromName(SortBy.NAME.sortString)),
                                sortOrder =
                                    listOf(ItemSortOrder.fromName(SortOrder.ASCENDING.sortString)),
                            )
                            .content
                            .items
                    )
                } else {
                    for (libraryId in libraryIds) {
                        addAll(
                            jellyfinApi.artistsApi
                                .getAlbumArtists(
                                    userId = jellyfinApi.userId,
                                    parentId = libraryId,
                                    fields = listOf(ItemFields.ITEM_COUNTS),
                                    sortBy = listOf(ItemSortBy.fromName(SortBy.NAME.sortString)),
                                    sortOrder =
                                        listOf(
                                            ItemSortOrder.fromName(SortOrder.ASCENDING.sortString)
                                        ),
                                )
                                .content
                                .items
                        )
                    }
                }
            }

            items.distinctBy { it.id }.map { it.toFindroidMusicArtist(this@JellyfinRepositoryImpl) }
        }

    override suspend fun getMusicAlbums(): List<FindroidMusicAlbum> =
        withContext(Dispatchers.IO) {
            val libraryIds = getMusicLibraryIds()
            val items = buildList {
                if (libraryIds.isEmpty()) {
                    addAll(getMusicAlbumsForParent(parentId = null))
                } else {
                    for (libraryId in libraryIds) {
                        addAll(getMusicAlbumsForParent(parentId = libraryId))
                    }
                }
            }

            items.distinctBy { it.id }.map { it.toFindroidMusicAlbum(this@JellyfinRepositoryImpl) }
        }

    override suspend fun getMusicSongs(): List<FindroidMusicSong> =
        withContext(Dispatchers.IO) {
            val libraryIds = getMusicLibraryIds()
            val items = buildList {
                if (libraryIds.isEmpty()) {
                    addAll(getMusicSongsForParent(parentId = null))
                } else {
                    for (libraryId in libraryIds) {
                        addAll(getMusicSongsForParent(parentId = libraryId))
                    }
                }
            }

            items.distinctBy { it.id }.map { it.toFindroidMusicSong(this@JellyfinRepositoryImpl) }
        }

    /**
     * Music libraries only. A global item query includes audiobook contributors because their
     * people and audio entries reuse the music item kinds.
     */
    private suspend fun getMusicLibraryIds(): List<UUID> =
        jellyfinApi.viewsApi
            .getUserViews(jellyfinApi.userId!!)
            .content
            .items
            .filter { it.collectionType?.serialName == "music" }
            .mapNotNull { it.id }

    private suspend fun getMusicAlbumsForParent(parentId: UUID?): List<BaseItemDto> =
        jellyfinApi.itemsApi
            .getItems(
                jellyfinApi.userId!!,
                parentId = parentId,
                includeItemTypes = listOf(BaseItemKind.MUSIC_ALBUM),
                recursive = true,
                sortBy = listOf(ItemSortBy.fromName(SortBy.NAME.sortString)),
                sortOrder = listOf(ItemSortOrder.fromName(SortOrder.ASCENDING.sortString)),
            )
            .content
            .items

    private suspend fun getMusicSongsForParent(parentId: UUID?): List<BaseItemDto> =
        jellyfinApi.itemsApi
            .getItems(
                jellyfinApi.userId!!,
                parentId = parentId,
                includeItemTypes = listOf(BaseItemKind.AUDIO),
                recursive = true,
                sortBy = listOf(ItemSortBy.fromName(SortBy.NAME.sortString)),
                sortOrder = listOf(ItemSortOrder.fromName(SortOrder.ASCENDING.sortString)),
                limit = 500,
            )
            .content
            .items

    override suspend fun getMusicSong(itemId: UUID): FindroidMusicSong? =
        withContext(Dispatchers.IO) {
            jellyfinApi.userLibraryApi
                .getItem(itemId, jellyfinApi.userId!!)
                .content
                .toFindroidMusicSong(this@JellyfinRepositoryImpl)
        }

    override suspend fun getMusicArtist(itemId: UUID): FindroidMusicArtist? =
        withContext(Dispatchers.IO) {
            jellyfinApi.userLibraryApi
                .getItem(itemId, jellyfinApi.userId!!)
                .content
                .toFindroidMusicArtist(this@JellyfinRepositoryImpl)
        }

    override suspend fun getMusicAlbum(itemId: UUID): FindroidMusicAlbum? =
        withContext(Dispatchers.IO) {
            jellyfinApi.userLibraryApi
                .getItem(itemId, jellyfinApi.userId!!)
                .content
                .toFindroidMusicAlbum(this@JellyfinRepositoryImpl)
        }

    override suspend fun getMusicAlbums(artistId: UUID): List<FindroidMusicAlbum> =
        withContext(Dispatchers.IO) {
            jellyfinApi.itemsApi
                .getItems(
                    jellyfinApi.userId!!,
                    albumArtistIds = listOf(artistId),
                    includeItemTypes = listOf(BaseItemKind.MUSIC_ALBUM),
                    recursive = true,
                    sortBy = listOf(ItemSortBy.fromName(SortBy.NAME.sortString)),
                    sortOrder = listOf(ItemSortOrder.fromName(SortOrder.ASCENDING.sortString)),
                )
                .content
                .items
                .map { it.toFindroidMusicAlbum(this@JellyfinRepositoryImpl) }
        }

    override suspend fun getMusicSongs(albumId: UUID): List<FindroidMusicSong> =
        withContext(Dispatchers.IO) {
            jellyfinApi.itemsApi
                .getItems(
                    jellyfinApi.userId!!,
                    parentId = albumId,
                    includeItemTypes = listOf(BaseItemKind.AUDIO),
                    recursive = false,
                    fields = listOf(ItemFields.MEDIA_SOURCES),
                    sortBy = listOf(ItemSortBy.fromName(SortBy.NAME.sortString)),
                    sortOrder = listOf(ItemSortOrder.fromName(SortOrder.ASCENDING.sortString)),
                )
                .content
                .items
                .map { it.toFindroidMusicSong(this@JellyfinRepositoryImpl) }
        }

    override suspend fun getMusicSongsByArtist(artistId: UUID): List<FindroidMusicSong> =
        withContext(Dispatchers.IO) {
            jellyfinApi.itemsApi
                .getItems(
                    jellyfinApi.userId!!,
                    albumArtistIds = listOf(artistId),
                    includeItemTypes = listOf(BaseItemKind.AUDIO),
                    recursive = true,
                    sortBy =
                        listOf(
                            ItemSortBy.ALBUM,
                            ItemSortBy.PARENT_INDEX_NUMBER,
                            ItemSortBy.INDEX_NUMBER,
                            ItemSortBy.SORT_NAME,
                        ),
                    sortOrder = listOf(ItemSortOrder.fromName(SortOrder.ASCENDING.sortString)),
                )
                .content
                .items
                .map { it.toFindroidMusicSong(this@JellyfinRepositoryImpl) }
        }

    override suspend fun getItems(
        parentId: UUID?,
        includeTypes: List<BaseItemKind>?,
        recursive: Boolean,
        sortBy: SortBy,
        sortOrder: SortOrder,
        startIndex: Int?,
        limit: Int?,
        searchTerm: String?,
        genreIds: List<UUID>?,
        fields: List<ItemFields>?,
    ): List<FindroidItem> =
        withContext(Dispatchers.IO) {
            jellyfinApi.itemsApi
                .getItems(
                    jellyfinApi.userId!!,
                    parentId = parentId,
                    includeItemTypes = includeTypes,
                    recursive = recursive,
                    sortBy = listOf(ItemSortBy.fromName(sortBy.sortString)),
                    sortOrder = listOf(ItemSortOrder.fromName(sortOrder.sortString)),
                    startIndex = startIndex,
                    limit = limit,
                    searchTerm = searchTerm,
                    genreIds = genreIds,
                    fields = fields,
                )
                .content
                .items
                .mapNotNull { it.toFindroidItem(this@JellyfinRepositoryImpl, database) }
        }

    override suspend fun getGenres(includeTypes: List<BaseItemKind>): List<FindroidGenre> =
        withContext(Dispatchers.IO) {
            jellyfinApi.genresApi
                .getGenres(
                    GetGenresRequest(
                        userId = jellyfinApi.userId,
                        includeItemTypes = includeTypes,
                    )
                )
                .content
                .items
                .map { FindroidGenre(id = it.id, name = it.name.orEmpty()) }
        }

    override suspend fun getPerson(personId: UUID): FindroidPerson =
        withContext(Dispatchers.IO) {
            jellyfinApi.userLibraryApi
                .getItem(personId, jellyfinApi.userId!!)
                .content
                .toFindroidPerson(this@JellyfinRepositoryImpl)
        }

    override suspend fun getPersonItems(
        personIds: List<UUID>,
        includeTypes: List<BaseItemKind>?,
        recursive: Boolean,
    ): List<FindroidItem> =
        withContext(Dispatchers.IO) {
            jellyfinApi.itemsApi
                .getItems(
                    jellyfinApi.userId!!,
                    personIds = personIds,
                    includeItemTypes = includeTypes,
                    recursive = recursive,
                )
                .content
                .items
                .mapNotNull { it.toFindroidItem(this@JellyfinRepositoryImpl, database) }
        }

    override suspend fun getFavoriteItems(): List<FindroidItem> =
        withContext(Dispatchers.IO) {
            jellyfinApi.itemsApi
                .getItems(
                    jellyfinApi.userId!!,
                    filters = listOf(ItemFilter.IS_FAVORITE),
                    includeItemTypes =
                        listOf(
                            BaseItemKind.MOVIE,
                            BaseItemKind.SERIES,
                            BaseItemKind.SEASON,
                            BaseItemKind.EPISODE,
                            BaseItemKind.BOOK,
                            BaseItemKind.AUDIO_BOOK,
                            BaseItemKind.AUDIO,
                            BaseItemKind.MUSIC_ALBUM,
                            BaseItemKind.MUSIC_ARTIST,
                        ),
                    recursive = true,
                )
                .content
                .items
                .mapNotNull { dto ->
                    when (dto.type) {
                        BaseItemKind.AUDIO,
                        BaseItemKind.MUSIC_ALBUM,
                        BaseItemKind.MUSIC_ARTIST ->
                            dto.toFindroidMusicFavorite(this@JellyfinRepositoryImpl)
                        else -> dto.toFindroidItem(this@JellyfinRepositoryImpl, database)
                    }
                }
        }

    override suspend fun getSearchItems(query: String): List<FindroidItem> =
        withContext(Dispatchers.IO) {
            jellyfinApi.itemsApi
                .getItems(
                    jellyfinApi.userId!!,
                    searchTerm = query,
                    includeItemTypes =
                        listOf(
                            BaseItemKind.MOVIE,
                            BaseItemKind.SERIES,
                            BaseItemKind.BOOK,
                            BaseItemKind.AUDIO_BOOK,
                        ),
                    recursive = true,
                )
                .content
                .items
                .mapNotNull { it.toFindroidItem(this@JellyfinRepositoryImpl, database) }
        }

    override suspend fun getSearchHints(query: String): List<SearchHint> =
        withContext(Dispatchers.IO) {
            jellyfinApi.searchApi
                .getSearchHints(
                    GetSearchHintsRequest(
                        userId = jellyfinApi.userId,
                        searchTerm = query,
                        limit = 80,
                        includePeople = true,
                        includeMedia = true,
                        includeArtists = true,
                    )
                )
                .content
                .searchHints
        }

    override suspend fun getSuggestions(): List<FindroidItem> =
        withContext(Dispatchers.IO) {
            jellyfinApi.suggestionsApi
                .getSuggestions(
                    jellyfinApi.userId!!,
                    limit = 12,
                    type = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
                )
                .content
                .items
                .mapNotNull { it.toFindroidItem(this@JellyfinRepositoryImpl, database) }
        }

    override suspend fun getResumeItems(): List<FindroidItem> =
        withContext(Dispatchers.IO) {
            jellyfinApi.itemsApi
                .getResumeItems(
                    jellyfinApi.userId!!,
                    limit = 12,
                    includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.EPISODE),
                )
                .content
                .items
                .mapNotNull { it.toFindroidItem(this@JellyfinRepositoryImpl, database) }
        }

    override suspend fun getLatestMedia(parentId: UUID): List<FindroidItem> =
        withContext(Dispatchers.IO) {
            val items =
                jellyfinApi.userLibraryApi
                    .getLatestMedia(jellyfinApi.userId!!, parentId = parentId, limit = 16)
                    .content
                    .mapNotNull { it.toFindroidItem(this@JellyfinRepositoryImpl, database) }
            val shows = mutableMapOf<UUID, FindroidShow?>()
            items.map { item ->
                if (
                    item is FindroidSeason &&
                        (item.communityRating == null || item.officialRating == null)
                ) {
                    val show =
                        shows.getOrPut(item.seriesId) {
                            runCatching { getShow(item.seriesId) }.getOrNull()
                        }
                    item.copy(
                        communityRating = item.communityRating ?: show?.communityRating,
                        officialRating = item.officialRating ?: show?.officialRating,
                    )
                } else {
                    item
                }
            }
        }

    override suspend fun getMovieRecommendations(parentId: UUID?): List<RecommendationCategory> =
        withContext(Dispatchers.IO) {
            jellyfinApi.moviesApi
                .getMovieRecommendations(
                    jellyfinApi.userId!!,
                    parentId = parentId,
                    categoryLimit = 6,
                    itemLimit = 20,
                )
                .content
                .mapNotNull { dto ->
                    val items =
                        dto.items
                            ?.mapNotNull {
                                it.toFindroidItem(this@JellyfinRepositoryImpl, database)
                            }
                            .orEmpty()
                    if (items.isEmpty()) {
                        null
                    } else {
                        RecommendationCategory(
                            kind =
                                when (dto.recommendationType) {
                                    RecommendationType.SIMILAR_TO_RECENTLY_PLAYED ->
                                        RecommendationKind.BecauseYouWatched
                                    RecommendationType.SIMILAR_TO_LIKED_ITEM ->
                                        RecommendationKind.BecauseYouLike
                                    RecommendationType.HAS_DIRECTOR_FROM_RECENTLY_PLAYED,
                                    RecommendationType.HAS_LIKED_DIRECTOR ->
                                        RecommendationKind.DirectedBy
                                    RecommendationType.HAS_ACTOR_FROM_RECENTLY_PLAYED,
                                    RecommendationType.HAS_LIKED_ACTOR ->
                                        RecommendationKind.Starring
                                },
                            baselineName = dto.baselineItemName,
                            categoryId = dto.categoryId,
                            items = items,
                        )
                    }
                }
        }

    override suspend fun getSeasons(seriesId: UUID, offline: Boolean): List<FindroidSeason> =
        withContext(Dispatchers.IO) {
            if (!offline) {
                jellyfinApi.showsApi.getSeasons(seriesId, jellyfinApi.userId!!).content.items.map {
                    it.toFindroidSeason(this@JellyfinRepositoryImpl)
                }
            } else {
                database.getSeasonsByShowId(seriesId).map {
                    it.toFindroidSeason(database, jellyfinApi.userId!!)
                }
            }
        }

    override suspend fun getNextUp(seriesId: UUID?): List<FindroidEpisode> =
        withContext(Dispatchers.IO) {
            jellyfinApi.showsApi
                .getNextUp(
                    jellyfinApi.userId!!,
                    limit = 24,
                    seriesId = seriesId,
                    enableResumable = false,
                )
                .content
                .items
                .mapNotNull { it.toFindroidEpisode(this@JellyfinRepositoryImpl) }
        }

    override suspend fun getEpisodes(
        seriesId: UUID,
        seasonId: UUID,
        fields: List<ItemFields>?,
        startItemId: UUID?,
        limit: Int?,
        offline: Boolean,
    ): List<FindroidEpisode> =
        withContext(Dispatchers.IO) {
            if (!offline) {
                jellyfinApi.showsApi
                    .getEpisodes(
                        seriesId,
                        jellyfinApi.userId!!,
                        seasonId = seasonId,
                        fields = fields,
                        startItemId = startItemId,
                        limit = limit,
                    )
                    .content
                    .items
                    .mapNotNull { it.toFindroidEpisode(this@JellyfinRepositoryImpl, database) }
            } else {
                database.getEpisodesBySeasonId(seasonId).map {
                    it.toFindroidEpisode(database, jellyfinApi.userId!!)
                }
            }
        }

    override suspend fun getMediaSources(itemId: UUID, includePath: Boolean): List<FindroidSource> =
        withContext(Dispatchers.IO) {
            val sources = mutableListOf<FindroidSource>()
            sources.addAll(
                jellyfinApi.mediaInfoApi
                    .getPostedPlaybackInfo(
                        itemId,
                        PlaybackInfoDto(
                            userId = jellyfinApi.userId!!,
                            deviceProfile =
                                DeviceProfile(
                                    name = "Direct play all",
                                    maxStaticBitrate = 1_000_000_000,
                                    maxStreamingBitrate = 1_000_000_000,
                                    codecProfiles = emptyList(),
                                    containerProfiles = emptyList(),
                                    directPlayProfiles = emptyList(),
                                    transcodingProfiles = emptyList(),
                                    subtitleProfiles =
                                        listOf(
                                            SubtitleProfile("srt", SubtitleDeliveryMethod.EXTERNAL),
                                            SubtitleProfile("ass", SubtitleDeliveryMethod.EXTERNAL),
                                        ),
                                ),
                            maxStreamingBitrate = 1_000_000_000,
                        ),
                    )
                    .content
                    .mediaSources
                    .map { it.toFindroidSource(this@JellyfinRepositoryImpl, itemId, includePath) }
            )
            sources.addAll(database.getSources(itemId).map { it.toFindroidSource(database) })
            sources
        }

    override suspend fun getStreamUrl(itemId: UUID, mediaSourceId: String): String =
        withContext(Dispatchers.IO) {
            try {
                jellyfinApi.videosApi.getVideoStreamUrl(
                    itemId,
                    static = true,
                    mediaSourceId = mediaSourceId,
                )
            } catch (e: Exception) {
                Timber.e(e)
                ""
            }
        }

    override suspend fun getTranscodedStreamUrl(
        itemId: UUID,
        mediaSourceId: String,
        maxBitrate: Int,
    ): PlaybackStream? =
        withContext(Dispatchers.IO) {
            try {
                val response =
                    jellyfinApi.mediaInfoApi
                        .getPostedPlaybackInfo(
                            itemId,
                            PlaybackInfoDto(
                                userId = jellyfinApi.userId!!,
                                mediaSourceId = mediaSourceId,
                                maxStreamingBitrate = maxBitrate,
                                deviceProfile = streamingDeviceProfile(maxBitrate),
                            ),
                        )
                        .content
                val source =
                    response.mediaSources?.firstOrNull { it.id == mediaSourceId }
                        ?: response.mediaSources?.firstOrNull()
                val transcodingUrl = source?.transcodingUrl
                if (!transcodingUrl.isNullOrBlank()) {
                    val url =
                        if (
                            transcodingUrl.startsWith("http://") ||
                                transcodingUrl.startsWith("https://")
                        ) {
                            transcodingUrl
                        } else {
                            val base = getBaseUrl().trimEnd('/')
                            val path =
                                if (transcodingUrl.startsWith("/")) transcodingUrl
                                else "/$transcodingUrl"
                            base + path
                        }
                    PlaybackStream(url, response.playSessionId)
                } else {
                    PlaybackStream(getStreamUrl(itemId, mediaSourceId), null)
                }
            } catch (e: Exception) {
                Timber.e(e)
                null
            }
        }

    private fun streamingDeviceProfile(maxBitrate: Int): DeviceProfile =
        DeviceProfile(
            name = "Onigiri",
            maxStaticBitrate = maxBitrate,
            maxStreamingBitrate = maxBitrate,
            containerProfiles = emptyList(),
            codecProfiles = emptyList(),
            directPlayProfiles =
                listOf(
                    DirectPlayProfile(
                        container = "mp4,mkv,mov,webm,ts,m2ts,avi,flv,wmv,mpeg,mpg,3gp",
                        type = DlnaProfileType.VIDEO,
                        videoCodec = "h264,hevc,vp8,vp9,av1,mpeg4,mpeg2video,vvc",
                        audioCodec =
                            "aac,mp3,ac3,eac3,flac,opus,vorbis,dts,truehd,alac,pcm,pcm_s16le",
                    )
                ),
            transcodingProfiles =
                listOf(
                    TranscodingProfile(
                        container = "ts",
                        type = DlnaProfileType.VIDEO,
                        videoCodec = "h264",
                        audioCodec = "aac",
                        protocol = MediaStreamProtocol.HLS,
                        context = EncodingContext.STREAMING,
                        maxAudioChannels = "2",
                        minSegments = 1,
                        breakOnNonKeyFrames = true,
                        conditions = emptyList(),
                    )
                ),
            subtitleProfiles =
                listOf(
                    SubtitleProfile("srt", SubtitleDeliveryMethod.EXTERNAL),
                    SubtitleProfile("ass", SubtitleDeliveryMethod.EXTERNAL),
                    SubtitleProfile("vtt", SubtitleDeliveryMethod.EXTERNAL),
                ),
        )

    override suspend fun getAudioStreamUrl(itemId: UUID): String =
        withContext(Dispatchers.IO) {
            try {
                val url = jellyfinApi.audioApi.getAudioStreamUrl(itemId = itemId, static = true)
                // The SDK's URL builder does not attach the session token, while ExoPlayer is
                // outside the authenticated API client. Jellyfin's media endpoints accept it as
                // the standard api_key query parameter.
                jellyfinApi.api.accessToken?.let { token ->
                    Uri.parse(url)
                        .buildUpon()
                        .appendQueryParameter("api_key", token)
                        .build()
                        .toString()
                } ?: url
            } catch (e: Exception) {
                Timber.e(e)
                ""
            }
        }

    override suspend fun getDownload(itemId: UUID): ByteArray =
        withContext(Dispatchers.IO) { jellyfinApi.libraryApi.getDownload(itemId).content }

    override suspend fun getTrickplayData(itemId: UUID, width: Int, index: Int): ByteArray? =
        withContext(Dispatchers.IO) {
            try {
                try {
                    val sources = File(context.filesDir, "trickplay/$itemId").listFiles()
                    if (sources != null) {
                        return@withContext File(sources.first(), index.toString()).readBytes()
                    }
                } catch (_: Exception) {}

                return@withContext jellyfinApi.trickplayApi
                    .getTrickplayTileImage(itemId, width, index)
                    .content
            } catch (_: Exception) {
                return@withContext null
            }
        }

    override suspend fun postCapabilities() {
        Timber.d("Sending capabilities")
        withContext(Dispatchers.IO) {
            jellyfinApi.sessionApi.postCapabilities(
                playableMediaTypes = listOf(MediaType.VIDEO),
                supportedCommands =
                    listOf(
                        GeneralCommandType.VOLUME_UP,
                        GeneralCommandType.VOLUME_DOWN,
                        GeneralCommandType.TOGGLE_MUTE,
                        GeneralCommandType.SET_AUDIO_STREAM_INDEX,
                        GeneralCommandType.SET_SUBTITLE_STREAM_INDEX,
                        GeneralCommandType.MUTE,
                        GeneralCommandType.UNMUTE,
                        GeneralCommandType.SET_VOLUME,
                        GeneralCommandType.DISPLAY_MESSAGE,
                        GeneralCommandType.PLAY,
                        GeneralCommandType.PLAY_STATE,
                        GeneralCommandType.PLAY_NEXT,
                        GeneralCommandType.PLAY_MEDIA_SOURCE,
                    ),
                supportsMediaControl = true,
            )
        }
    }

    override suspend fun postPlaybackStart(
        itemId: UUID,
        playMethod: PlayMethod,
        mediaSourceId: String?,
        playSessionId: String?,
    ) {
        Timber.d("Sending start $itemId ($playMethod)")
        withContext(Dispatchers.IO) {
            jellyfinApi.playStateApi.reportPlaybackStart(
                PlaybackStartInfo(
                    itemId = itemId,
                    mediaSourceId = mediaSourceId,
                    playSessionId = playSessionId,
                    canSeek = true,
                    isPaused = false,
                    isMuted = false,
                    playMethod = playMethod,
                    repeatMode = RepeatMode.REPEAT_NONE,
                    playbackOrder = PlaybackOrder.DEFAULT,
                )
            )
        }
    }

    override suspend fun postPlaybackStop(
        itemId: UUID,
        positionTicks: Long,
        playedPercentage: Int,
    ) {
        Timber.d("Sending stop $itemId")
        withContext(Dispatchers.IO) {
            val userId = jellyfinApi.userId!!
            try {
                jellyfinApi.playStateApi.reportPlaybackStopped(
                    PlaybackStopInfo(itemId = itemId, positionTicks = positionTicks, failed = false)
                )
                updateLocalPlaybackStop(userId, itemId, positionTicks, playedPercentage, false)
            } catch (e: Exception) {
                Timber.e(e, "Failed to report playback stop for $itemId")
                updateLocalPlaybackStop(userId, itemId, positionTicks, playedPercentage, true)
            }
        }
    }

    private suspend fun updateLocalPlaybackStop(
        userId: UUID,
        itemId: UUID,
        positionTicks: Long,
        playedPercentage: Int,
        pendingSync: Boolean,
    ) {
        database.getUserDataOrCreateNew(itemId, userId)
        when {
            playedPercentage < 10 -> {
                database.setPlaybackPositionTicks(itemId, userId, 0)
                database.setPlayed(userId, itemId, false)
            }
            playedPercentage > 90 -> {
                database.setPlaybackPositionTicks(itemId, userId, 0)
                database.setPlayed(userId, itemId, true)
            }
            else -> {
                database.setPlaybackPositionTicks(itemId, userId, positionTicks)
                database.setPlayed(userId, itemId, false)
            }
        }
        if (pendingSync) {
            database.setUserDataToBeSynced(userId, itemId, true)
        }
    }

    override suspend fun postPlaybackProgress(
        itemId: UUID,
        positionTicks: Long,
        isPaused: Boolean,
        playMethod: PlayMethod,
        mediaSourceId: String?,
        playSessionId: String?,
    ) {
        Timber.d("Posting progress of $itemId, position: $positionTicks ($playMethod)")
        withContext(Dispatchers.IO) {
            val userId = jellyfinApi.userId!!
            try {
                jellyfinApi.playStateApi.reportPlaybackProgress(
                    PlaybackProgressInfo(
                        itemId = itemId,
                        mediaSourceId = mediaSourceId,
                        playSessionId = playSessionId,
                        canSeek = true,
                        isPaused = isPaused,
                        isMuted = false,
                        playMethod = playMethod,
                        repeatMode = RepeatMode.REPEAT_NONE,
                        playbackOrder = PlaybackOrder.DEFAULT,
                        positionTicks = positionTicks,
                    )
                )
                updateLocalPlaybackProgress(userId, itemId, positionTicks, false)
            } catch (e: Exception) {
                Timber.e(e, "Failed to report playback progress for $itemId")
                updateLocalPlaybackProgress(userId, itemId, positionTicks, true)
            }
        }
    }

    private suspend fun updateLocalPlaybackProgress(
        userId: UUID,
        itemId: UUID,
        positionTicks: Long,
        pendingSync: Boolean,
    ) {
        database.getUserDataOrCreateNew(itemId, userId)
        database.setPlaybackPositionTicks(itemId, userId, positionTicks)
        if (pendingSync) {
            database.setUserDataToBeSynced(userId, itemId, true)
        }
    }

    override suspend fun getPlaybackSession(): SessionInfoDto? =
        withContext(Dispatchers.IO) {
            // Without our own device id the query would answer with every session on the server,
            // including other users', so don't ask at all.
            val deviceId = jellyfinApi.jellyfin.deviceInfo?.id ?: return@withContext null
            jellyfinApi.sessionApi.getSessions(deviceId = deviceId).content.firstOrNull()
        }

    override suspend fun markAsFavorite(itemId: UUID) {
        withContext(Dispatchers.IO) {
            val userId = jellyfinApi.userId!!
            jellyfinApi.itemsApi.updateItemUserData(
                itemId = itemId,
                userId = userId,
                data = UpdateUserItemDataDto(isFavorite = true),
            )
            database.getUserDataOrCreateNew(itemId, userId)
            database.setFavorite(userId, itemId, true)
        }
    }

    override suspend fun unmarkAsFavorite(itemId: UUID) {
        withContext(Dispatchers.IO) {
            val userId = jellyfinApi.userId!!
            jellyfinApi.itemsApi.updateItemUserData(
                itemId = itemId,
                userId = userId,
                data = UpdateUserItemDataDto(isFavorite = false),
            )
            database.getUserDataOrCreateNew(itemId, userId)
            database.setFavorite(userId, itemId, false)
        }
    }

    override suspend fun markAsPlayed(itemId: UUID) {
        withContext(Dispatchers.IO) {
            val userId = jellyfinApi.userId!!
            jellyfinApi.playStateApi.markPlayedItem(itemId)
            database.getUserDataOrCreateNew(itemId, userId)
            database.setPlayed(userId, itemId, true)
            database.setPlaybackPositionTicks(itemId, userId, 0)
        }
    }

    override suspend fun markAsUnplayed(itemId: UUID) {
        withContext(Dispatchers.IO) {
            val userId = jellyfinApi.userId!!
            jellyfinApi.playStateApi.markUnplayedItem(itemId)
            database.getUserDataOrCreateNew(itemId, userId)
            database.setPlayed(userId, itemId, false)
        }
    }

    override fun getBaseUrl() = jellyfinApi.api.baseUrl.orEmpty()

    override suspend fun updateDeviceName(name: String) {
        withContext(Dispatchers.IO) {
            jellyfinApi.jellyfin.deviceInfo?.id?.let { id ->
                jellyfinApi.devicesApi.updateDeviceOptions(
                    id,
                    DeviceOptionsDto(0, customName = name),
                )
            }
        }
    }

    override suspend fun getUserConfiguration(): UserConfiguration =
        withContext(Dispatchers.IO) { jellyfinApi.userApi.getCurrentUser().content.configuration!! }

    override suspend fun getUserPolicy(): UserPolicy? =
        withContext(Dispatchers.IO) {
            val userId = jellyfinApi.userId
            val cached = cachedUserPolicy
            if (cached != null && cachedUserPolicyUserId == userId) {
                return@withContext cached
            }
            jellyfinApi.userApi.getCurrentUser().content.policy?.also { policy ->
                cachedUserPolicy = policy
                cachedUserPolicyUserId = userId
            }
        }

    override suspend fun searchRemoteSubtitles(
        itemId: UUID,
        language: String,
    ): List<RemoteSubtitleInfo> =
        withContext(Dispatchers.IO) {
            jellyfinApi.subtitleApi
                .searchRemoteSubtitles(itemId = itemId, language = language)
                .content
        }

    override suspend fun downloadRemoteSubtitle(itemId: UUID, subtitleId: String) {
        withContext(Dispatchers.IO) {
            jellyfinApi.subtitleApi.downloadRemoteSubtitles(
                itemId = itemId,
                subtitleId = subtitleId,
            )
        }
    }

    override suspend fun deleteSubtitle(itemId: UUID, index: Int) {
        withContext(Dispatchers.IO) { jellyfinApi.subtitleApi.deleteSubtitle(itemId, index) }
    }

    override suspend fun searchRemoteMovies(
        itemId: UUID,
        name: String,
        year: Int?,
        providerIds: Map<String, String>,
    ): List<RemoteSearchResult> =
        withContext(Dispatchers.IO) {
            jellyfinApi.itemLookupApi
                .getMovieRemoteSearchResults(
                    MovieInfoRemoteSearchQuery(
                        MovieInfo(
                            name,
                            null,
                            null,
                            null,
                            null,
                            providerIds,
                            year,
                            null,
                            null,
                            null,
                            false,
                        ),
                        itemId,
                        null,
                        false,
                    )
                )
                .content
        }

    override suspend fun searchRemoteSeries(
        itemId: UUID,
        name: String,
        year: Int?,
        providerIds: Map<String, String>,
    ): List<RemoteSearchResult> =
        withContext(Dispatchers.IO) {
            jellyfinApi.itemLookupApi
                .getSeriesRemoteSearchResults(
                    SeriesInfoRemoteSearchQuery(
                        SeriesInfo(
                            name,
                            null,
                            null,
                            null,
                            null,
                            providerIds,
                            year,
                            null,
                            null,
                            null,
                            false,
                        ),
                        itemId,
                        null,
                        false,
                    )
                )
                .content
        }

    override suspend fun searchRemoteMusicArtists(
        itemId: UUID,
        name: String,
        year: Int?,
        providerIds: Map<String, String>,
    ): List<RemoteSearchResult> =
        withContext(Dispatchers.IO) {
            jellyfinApi.itemLookupApi
                .getMusicArtistRemoteSearchResults(
                    ArtistInfoRemoteSearchQuery(
                        ArtistInfo(
                            name = name,
                            originalTitle = null,
                            path = null,
                            metadataLanguage = null,
                            metadataCountryCode = null,
                            providerIds = providerIds,
                            year = year,
                            indexNumber = null,
                            parentIndexNumber = null,
                            premiereDate = null,
                            isAutomated = false,
                            songInfos = emptyList(),
                        ),
                        itemId,
                        null,
                        false,
                    )
                )
                .content
        }

    override suspend fun searchRemoteMusicAlbums(
        itemId: UUID,
        name: String,
        year: Int?,
        providerIds: Map<String, String>,
    ): List<RemoteSearchResult> =
        withContext(Dispatchers.IO) {
            jellyfinApi.itemLookupApi
                .getMusicAlbumRemoteSearchResults(
                    AlbumInfoRemoteSearchQuery(
                        AlbumInfo(
                            name = name,
                            originalTitle = null,
                            path = null,
                            metadataLanguage = null,
                            metadataCountryCode = null,
                            providerIds = providerIds,
                            year = year,
                            indexNumber = null,
                            parentIndexNumber = null,
                            premiereDate = null,
                            isAutomated = false,
                            albumArtists = emptyList(),
                            artistProviderIds = emptyMap(),
                            songInfos = emptyList(),
                        ),
                        itemId,
                        null,
                        false,
                    )
                )
                .content
        }

    override suspend fun applyRemoteSearchResult(
        itemId: UUID,
        result: RemoteSearchResult,
        replaceAllImages: Boolean,
    ) {
        withContext(Dispatchers.IO) {
            jellyfinApi.itemLookupApi.applySearchCriteria(itemId, replaceAllImages, result)
        }
    }

    override suspend fun getItemImages(itemId: UUID): List<ImageInfo> =
        withContext(Dispatchers.IO) { jellyfinApi.imageApi.getItemImageInfos(itemId).content }

    override suspend fun uploadItemImage(
        itemId: UUID,
        type: ImageType,
        index: Int?,
        content: ByteArray,
        mediaType: String,
    ) {
        withContext(Dispatchers.IO) {
            val fileInfo = FileInfo(content, mediaType)
            if (index != null) {
                jellyfinApi.imageApi.setItemImageByIndex(itemId, type, index, fileInfo)
            } else {
                jellyfinApi.imageApi.setItemImage(itemId, type, fileInfo)
            }
        }
    }

    override suspend fun deleteItemImage(itemId: UUID, type: ImageType, index: Int?) {
        withContext(Dispatchers.IO) { jellyfinApi.imageApi.deleteItemImage(itemId, type, index) }
    }

    override suspend fun deleteItem(itemId: UUID) {
        withContext(Dispatchers.IO) { jellyfinApi.libraryApi.deleteItem(itemId) }
    }

    override suspend fun refreshMetadata(
        itemId: UUID,
        option: MetadataRefreshOption,
        replaceAllImages: Boolean,
        regenerateTrickplay: Boolean,
    ) {
        withContext(Dispatchers.IO) {
            // Jellyfin web maps its three dialog options onto two refresh modes: a scan uses the
            // default mode, while both "missing" and "all" use a full refresh.
            val mode =
                if (option == MetadataRefreshOption.SCAN) {
                    MetadataRefreshMode.DEFAULT
                } else {
                    MetadataRefreshMode.FULL_REFRESH
                }
            jellyfinApi.itemRefreshApi.refreshItem(
                itemId = itemId,
                metadataRefreshMode = mode,
                imageRefreshMode = mode,
                replaceAllMetadata = option == MetadataRefreshOption.ALL,
                replaceAllImages = option != MetadataRefreshOption.SCAN && replaceAllImages,
                regenerateTrickplay = option != MetadataRefreshOption.SCAN && regenerateTrickplay,
            )
        }
    }

    override suspend fun updateItemImageIndex(
        itemId: UUID,
        type: ImageType,
        oldIndex: Int,
        newIndex: Int,
    ) {
        withContext(Dispatchers.IO) {
            jellyfinApi.imageApi.updateItemImageIndex(itemId, type, oldIndex, newIndex)
        }
    }

    override suspend fun getRemoteImages(
        itemId: UUID,
        type: ImageType,
        includeAllLanguages: Boolean,
    ): List<RemoteImageInfo> =
        withContext(Dispatchers.IO) {
            jellyfinApi.remoteImageApi
                .getRemoteImages(
                    itemId = itemId,
                    type = type,
                    includeAllLanguages = includeAllLanguages,
                )
                .content
                .images
                .orEmpty()
        }

    override suspend fun downloadRemoteImage(itemId: UUID, type: ImageType, imageUrl: String) {
        withContext(Dispatchers.IO) {
            jellyfinApi.remoteImageApi.downloadRemoteImage(
                itemId = itemId,
                type = type,
                imageUrl = imageUrl,
            )
        }
    }

    override suspend fun getDownloads(): List<FindroidItem> =
        withContext(Dispatchers.IO) {
            val items = mutableListOf<FindroidItem>()
            items.addAll(
                database
                    .getMoviesByServerId(appPreferences.getValue(appPreferences.currentServer)!!)
                    .map { it.toFindroidMovie(database, jellyfinApi.userId!!) }
            )
            items.addAll(
                database
                    .getBooksByServerId(appPreferences.getValue(appPreferences.currentServer)!!)
                    .map { it.toFindroidBook(database, jellyfinApi.userId!!) }
            )
            items.addAll(
                database
                    .getShowsByServerId(appPreferences.getValue(appPreferences.currentServer)!!)
                    .map { it.toFindroidShow(database, jellyfinApi.userId!!) }
            )
            items
        }

    override fun getUserId(): UUID {
        return jellyfinApi.userId!!
    }
}
