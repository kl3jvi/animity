package com.kl3jvi.animity.ui.fragments.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.kl3jvi.animity.analytics.Analytics
import com.kl3jvi.animity.data.enums.SortType
import com.kl3jvi.animity.data.repository.SearchResult
import com.kl3jvi.animity.domain.model.AniListMedia
import com.kl3jvi.animity.domain.repositories.HomeRepository
import com.kl3jvi.animity.domain.repositories.PersistenceRepository
import com.kl3jvi.animity.domain.repositories.SearchRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SearchViewModel
@Inject
constructor(
    private val searchRepository: SearchRepository,
    homeRepository: HomeRepository,
    localRepository: PersistenceRepository,
    private val analytics: Analytics,
    ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    val myId = localRepository.aniListUserId ?: "-1"

    private val _searchList = MutableStateFlow<PagingData<SearchResult>>(PagingData.empty())
    val searchList: StateFlow<PagingData<SearchResult>> = _searchList.asStateFlow()

    /** Shown before the user types: everything on the home page, once each. */
    val browseList: StateFlow<List<AniListMedia>> =
        homeRepository.getHomeData()
            .map { it.allMedia }
            .catch { emit(emptyList()) }
            .flowOn(ioDispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val sortTypes = mutableListOf<SortType>()
    var lastSearchQuery = ""

    // Channels and Flows for Anime and User search
    private val currentQueryChannel = Channel<SearchQuery>(Channel.UNLIMITED)
    private val searchFlow =
        currentQueryChannel
            .receiveAsFlow()
            .debounce(500)
            .filter { it.query.length >= MIN_QUERY_LENGTH }
            .onEach(::logSearch)
            .flatMapLatest { searchRepository.fetchSearchDataCombined(it.query, it.sortTypes) }
            .cachedIn(viewModelScope)
            .flowOn(ioDispatcher)

    private var lastLoggedTerm = ""

    /** Logs each settled term once; changing only the sort re-runs the search but isn't logged. */
    private fun logSearch(query: SearchQuery) {
        val term = query.query.trim()
        if (term.equals(lastLoggedTerm, ignoreCase = true)) return
        lastLoggedTerm = term
        analytics.search(term)
    }

    init {
        viewModelScope.launch {
            searchFlow.collectLatest {
                _searchList.value = it
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        lastSearchQuery = query.trim()
        search(lastSearchQuery)
    }

    private fun search(query: String) {
        currentQueryChannel.trySend(SearchQuery(query, sortTypes)).isSuccess
    }

    fun isSortEnabled(sortType: SortType) = sortType in sortTypes

    /** Turns a sort on or off and re-runs the current search with it. */
    fun setSortEnabled(
        sortType: SortType,
        enabled: Boolean,
    ) {
        if (enabled == isSortEnabled(sortType)) return
        if (enabled) sortTypes.add(sortType) else sortTypes.remove(sortType)
        search(lastSearchQuery)
    }
}

/** Searches start at this many characters; shorter input shows the browse grid. */
const val MIN_QUERY_LENGTH = 3

data class SearchQuery(
    val query: String,
    val sortTypes: MutableList<SortType>,
)
