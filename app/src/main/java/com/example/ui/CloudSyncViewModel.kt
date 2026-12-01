package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApkBuildResult
import com.example.data.ApkInspectionReport
import com.example.data.ApkModConfig
import com.example.data.BuildRecord
import com.example.data.CloudSyncRepository
import com.example.data.ModProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
  data object Loading : CloudUiState<Nothing>
  data class Success<T>(val data: T) : CloudUiState<T>
  data class Error(val message: String) : CloudUiState<Nothing>
}

class CloudSyncViewModel(
  private val repository: CloudSyncRepository,
  private val currentUserId: String,
) : ViewModel() {

  val profilesState: StateFlow<CloudUiState<List<ModProfile>>> =
    repository.observeModProfiles(currentUserId)
      .map<List<ModProfile>, CloudUiState<List<ModProfile>>> { CloudUiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        emit(CloudUiState.Error(rootError.localizedMessage ?: "Failed to load cloud presets."))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudUiState.Loading,
      )

  val buildRecordsState: StateFlow<CloudUiState<List<BuildRecord>>> =
    repository.observeBuildRecords(currentUserId)
      .map<List<BuildRecord>, CloudUiState<List<BuildRecord>>> { CloudUiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        emit(CloudUiState.Error(rootError.localizedMessage ?: "Failed to load build history."))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudUiState.Loading,
      )

  private val _isSaving = MutableStateFlow(false)
  val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

  fun savePreset(
    name: String,
    config: ApkModConfig,
    onResult: (Result<String>) -> Unit,
  ) {
    val cleanName = name.trim()
    if (cleanName.isEmpty() || cleanName.length > 60) {
      onResult(Result.failure(IllegalArgumentException("Preset name must be 1 to 60 characters.")))
      return
    }
    viewModelScope.launch {
      _isSaving.value = true
      val res = repository.saveModProfile(currentUserId, cleanName, config)
      _isSaving.value = false
      onResult(res)
    }
  }

  fun renamePreset(
    profileId: String,
    newName: String,
    onResult: (Result<Unit>) -> Unit,
  ) {
    val cleanName = newName.trim()
    if (cleanName.isEmpty() || cleanName.length > 60) {
      onResult(Result.failure(IllegalArgumentException("Preset name must be 1 to 60 characters.")))
      return
    }
    viewModelScope.launch {
      val res = repository.renameModProfile(currentUserId, profileId, cleanName)
      onResult(res)
    }
  }

  fun deletePreset(profileId: String, onResult: (Result<Unit>) -> Unit) {
    viewModelScope.launch {
      val res = repository.deleteModProfile(currentUserId, profileId)
      onResult(res)
    }
  }

  fun recordBuild(
    report: ApkInspectionReport,
    config: ApkModConfig,
    result: ApkBuildResult,
    onResult: (Result<String>) -> Unit = {},
  ) {
    viewModelScope.launch {
      val res = repository.recordBuild(currentUserId, report, config, result)
      onResult(res)
    }
  }

  fun deleteBuildRecord(recordId: String, onResult: (Result<Unit>) -> Unit) {
    viewModelScope.launch {
      val res = repository.deleteBuildRecord(currentUserId, recordId)
      onResult(res)
    }
  }

  private companion object {
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
