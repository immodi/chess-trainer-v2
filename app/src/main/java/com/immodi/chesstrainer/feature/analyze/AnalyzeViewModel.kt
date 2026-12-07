package com.immodi.chesstrainer.feature.analyze

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.data.local.GameEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AnalyzeUiState(
    val loading: Boolean = true,
    val games: List<GameEntity> = emptyList(),
    val importing: Boolean = false,
    val message: String? = null
)

class AnalyzeViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(AnalyzeUiState())
    val state: StateFlow<AnalyzeUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            container.gameRepository.observeGames().collect { games ->
                _state.value = _state.value.copy(loading = false, games = games)
            }
        }
    }

    fun importText(text: String) {
        if (text.isBlank()) return
        _state.value = _state.value.copy(importing = true, message = null)
        viewModelScope.launch {
            val result = container.gameRepository.importPgn(text)
            _state.value = _state.value.copy(
                importing = false,
                message = if (result.success) {
                    "Imported ${result.ids.size} game${if (result.ids.size == 1) "" else "s"}."
                } else {
                    "Import failed: ${result.error ?: "unknown error"}"
                }
            )
        }
    }

    fun importUri(uri: Uri) {
        _state.value = _state.value.copy(importing = true, message = null)
        viewModelScope.launch {
            val result = container.gameRepository.importFromUri(uri)
            _state.value = _state.value.copy(
                importing = false,
                message = if (result.success) {
                    "Imported ${result.ids.size} game${if (result.ids.size == 1) "" else "s"}."
                } else {
                    "Import failed: ${result.error ?: "could not read the file"}"
                }
            )
        }
    }

    fun loadSample() {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    container.appContext.assets.open("samples/sample_game.pgn")
                        .bufferedReader().use { it.readText() }
                }.getOrNull()
            }
            if (text.isNullOrBlank()) {
                _state.value = _state.value.copy(message = "Sample game is not available.")
            } else {
                importText(text)
            }
        }
    }

    fun delete(gameId: String) {
        viewModelScope.launch {
            container.gameRepository.delete(gameId)
            _state.value = _state.value.copy(message = "Game removed from this device.")
        }
    }

    fun export(gameId: String, uri: Uri) {
        viewModelScope.launch {
            val result = container.gameRepository.exportToUri(gameId, uri)
            _state.value = _state.value.copy(
                message = if (result.isSuccess) "PGN exported." else "Export failed."
            )
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }
}
