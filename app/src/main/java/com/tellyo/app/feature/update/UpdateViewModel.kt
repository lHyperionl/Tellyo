package com.tellyo.app.feature.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tellyo.app.core.update.AppUpdate
import com.tellyo.app.core.update.UpdateDownloader
import com.tellyo.app.core.update.UpdateRepository
import com.tellyo.app.core.update.UpdateVerificationException
import com.tellyo.app.core.update.UpdateVerificationException.Reason
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class UpdatePhase { AVAILABLE, DOWNLOADING, READY, BLOCKED }
enum class UpdateCheckStatus { IDLE, CHECKING, NONE_AVAILABLE, FAILED }
enum class UpdateError { DOWNLOAD, INTEGRITY, PACKAGE, CERTIFICATE_UNAVAILABLE, SIGNER_MISMATCH, INSTALL }

data class UpdateUiState(
    val update: AppUpdate? = null,
    val phase: UpdatePhase = UpdatePhase.AVAILABLE,
    val progress: Float = 0f,
    val apk: File? = null,
    val error: UpdateError? = null,
)

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val repository: UpdateRepository,
    private val downloader: UpdateDownloader,
) : ViewModel() {
    private val _uiState = MutableStateFlow(UpdateUiState())
    val uiState = _uiState.asStateFlow()
    private val _checkStatus = MutableStateFlow(UpdateCheckStatus.IDLE)
    val checkStatus = _checkStatus.asStateFlow()
    private var checkedOnStartup = false
    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    /** Invoked after the first Activity frame, once across configuration changes. */
    fun checkOnStartup() {
        if (checkedOnStartup) return
        checkedOnStartup = true
        checkForUpdate()
    }

    fun checkFromSettings() {
        if (_uiState.value.update != null) return
        _checkStatus.value = UpdateCheckStatus.CHECKING
        checkForUpdate()
    }

    private fun checkForUpdate() {
        // A manual request can join the startup check and show its result.
        if (checkJob?.isActive == true || _uiState.value.update != null) return
        checkJob = viewModelScope.launch {
            try {
                val update = repository.checkForUpdate()
                if (update != null) {
                    _checkStatus.value = UpdateCheckStatus.IDLE
                    _uiState.value = UpdateUiState(update = update)
                } else if (_checkStatus.value == UpdateCheckStatus.CHECKING) {
                    _checkStatus.value = UpdateCheckStatus.NONE_AVAILABLE
                }
            } catch (error: CancellationException) {
                _checkStatus.value = UpdateCheckStatus.IDLE
                throw error
            } catch (_: Exception) {
                if (_checkStatus.value == UpdateCheckStatus.CHECKING) {
                    _checkStatus.value = UpdateCheckStatus.FAILED
                }
            }
        }
    }

    fun downloadUpdate() {
        val update = _uiState.value.update ?: return
        if (_uiState.value.phase != UpdatePhase.AVAILABLE) return
        _uiState.update { it.copy(phase = UpdatePhase.DOWNLOADING, progress = 0f, error = null) }
        downloadJob = viewModelScope.launch {
            try {
                val apk = downloader.download(update) { progress ->
                    _uiState.update { state ->
                        if (state.update == update && state.phase == UpdatePhase.DOWNLOADING)
                            state.copy(progress = progress) else state
                    }
                }
                _uiState.update { it.copy(phase = UpdatePhase.READY, apk = apk, progress = 1f) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: UpdateVerificationException) {
                val failure = when (error.reason) {
                    Reason.INTEGRITY -> UpdateError.INTEGRITY
                    Reason.PACKAGE -> UpdateError.PACKAGE
                    Reason.CERTIFICATE_UNAVAILABLE -> UpdateError.CERTIFICATE_UNAVAILABLE
                    Reason.SIGNER_MISMATCH -> UpdateError.SIGNER_MISMATCH
                }
                val phase = if (failure == UpdateError.INTEGRITY) UpdatePhase.AVAILABLE else UpdatePhase.BLOCKED
                _uiState.value = UpdateUiState(update = update, phase = phase, error = failure)
            } catch (_: Exception) {
                _uiState.value = UpdateUiState(update = update, error = UpdateError.DOWNLOAD)
            }
        }
    }

    fun dismiss() {
        downloadJob?.cancel()
        _uiState.value = UpdateUiState()
    }

    fun installFailed() {
        _uiState.update { it.copy(error = UpdateError.INSTALL) }
    }
}
