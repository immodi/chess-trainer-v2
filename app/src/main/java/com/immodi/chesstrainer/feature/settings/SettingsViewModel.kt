package com.immodi.chesstrainer.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.data.repository.BoardTheme
import com.immodi.chesstrainer.data.repository.GuidanceLevel
import com.immodi.chesstrainer.data.repository.PieceTheme
import com.immodi.chesstrainer.data.repository.UserSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    val settings = container.settingsRepository.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        UserSettings()
    )

    fun setOrientation(side: ChessSide) = viewModelScope.launch {
        container.settingsRepository.setOrientation(side)
    }

    fun setBoardTheme(theme: BoardTheme) = viewModelScope.launch {
        container.settingsRepository.setBoardTheme(theme)
    }

    fun setPieceTheme(theme: PieceTheme) = viewModelScope.launch {
        container.settingsRepository.setPieceTheme(theme)
    }

    fun setCoordinates(value: Boolean) = viewModelScope.launch {
        container.settingsRepository.setShowCoordinates(value)
    }

    fun setAnnouncements(value: Boolean) = viewModelScope.launch {
        container.settingsRepository.setMoveAnnouncements(value)
    }

    fun setGuidance(value: GuidanceLevel) = viewModelScope.launch {
        container.settingsRepository.setGuidance(value)
    }

    fun setTrainingMinutes(value: Int) = viewModelScope.launch {
        container.settingsRepository.setTrainingMinutes(value)
    }

    fun setThreads(value: Int) = viewModelScope.launch {
        container.settingsRepository.setEngineThreads(value)
    }

    fun setHash(value: Int) = viewModelScope.launch {
        container.settingsRepository.setEngineHash(value)
    }

    fun setDepth(value: Int) = viewModelScope.launch {
        container.settingsRepository.setEngineDepth(value)
    }

    fun setShowEngineLines(value: Boolean) = viewModelScope.launch {
        container.settingsRepository.setShowEngineLines(value)
    }

    fun setCoachingPrompts(value: Boolean) = viewModelScope.launch {
        container.settingsRepository.setCoachingPrompts(value)
    }

    fun clearAllData(onDone: () -> Unit) = viewModelScope.launch {
        container.gameRepository.deleteAll()
        container.progressRepository.clearProgress()
        onDone()
    }
}
