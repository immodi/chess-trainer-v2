package com.immodi.chesstrainer.feature.openings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.content.OpeningDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class OpeningItem(val opening: OpeningDto, val saved: Boolean)

data class OpeningListUiState(
    val loading: Boolean = true,
    val items: List<OpeningItem> = emptyList(),
    val repertoireOnly: Boolean = false,
    val savedCount: Int = 0
)

class OpeningListViewModel(private val container: AppContainer) : ViewModel() {
    private val repertoireOnly = MutableStateFlow(false)
    private val _state = MutableStateFlow(OpeningListUiState())
    val state: StateFlow<OpeningListUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                container.contentRepository.observeOpenings(),
                container.contentRepository.observeRepertoire(),
                repertoireOnly
            ) { openings, saved, onlySaved ->
                val items = openings.map { OpeningItem(it, it.id in saved) }
                OpeningListUiState(
                    loading = false,
                    items = if (onlySaved) items.filter { it.saved } else items,
                    repertoireOnly = onlySaved,
                    savedCount = items.count { it.saved }
                )
            }.collect { _state.value = it }
        }
    }

    fun setRepertoireOnly(value: Boolean) {
        repertoireOnly.value = value
    }
}

data class OpeningDetailUiState(
    val loading: Boolean = true,
    val opening: OpeningDto? = null,
    val saved: Boolean = false,
    val error: String? = null
)

class OpeningDetailViewModel(
    private val container: AppContainer,
    private val openingId: String
) : ViewModel() {
    private val _state = MutableStateFlow(OpeningDetailUiState())
    val state: StateFlow<OpeningDetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val opening = runCatching { container.contentRepository.opening(openingId) }.getOrNull()
            if (opening == null) {
                _state.value = OpeningDetailUiState(loading = false, error = "Opening not found")
                return@launch
            }
            _state.value = _state.value.copy(loading = false, opening = opening)
            container.contentRepository.observeRepertoire().collect { saved ->
                _state.value = _state.value.copy(saved = openingId in saved)
            }
        }
    }

    fun toggleSaved() {
        viewModelScope.launch {
            container.contentRepository.setRepertoire(openingId, !_state.value.saved)
        }
    }
}
