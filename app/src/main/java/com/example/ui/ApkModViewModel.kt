package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApkAnalyzerEngine
import com.example.data.ApkBuildResult
import com.example.data.ApkDiffStatus
import com.example.data.ApkInspectionReport
import com.example.data.ApkModConfig
import com.example.data.ApkModifierEngine
import com.example.data.InstalledAppSummary
import com.example.data.ModPresetRepository
import com.example.data.formatBytes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface InspectionState {
  data object Loading : InspectionState
  data class Ready(val report: ApkInspectionReport) : InspectionState
  data class Error(val message: String) : InspectionState
}

enum class DiffFilter(val label: String) {
  ALL("All"),
  REMOVED("Removed"),
  ADDED("Added"),
  MODIFIED("Modified"),
}

data class ApkModUiState(
  val inspectionState: InspectionState = InspectionState.Loading,
  val modConfig: ApkModConfig = ApkModConfig(),
  val buildResult: ApkBuildResult? = null,
  val isBuildingApk: Boolean = false,
  val launcherApps: List<InstalledAppSummary> = emptyList(),
  val isLoadingApps: Boolean = false,
  val entrySearchQuery: String = "",
  val diffSearchQuery: String = "",
  val diffFilter: DiffFilter = DiffFilter.ALL,
  val statusMessage: String? = null,
) {
  val currentReport: ApkInspectionReport?
    get() = (inspectionState as? InspectionState.Ready)?.report

  val estimatedSavingsBytes: Long
    get() {
      val report = currentReport ?: return 0L
      var saved = 0L
      if (modConfig.selectedAbis.isNotEmpty() && report.abiBytes.isNotEmpty()) {
        report.abiBytes.forEach { (abi, bytes) ->
          if (abi !in modConfig.selectedAbis) saved += bytes
        }
      }
      if (modConfig.stripSignatures) {
        report.entries.forEach { entry ->
          val upper = entry.name.uppercase()
          if (upper.startsWith("META-INF/") &&
            (upper == "META-INF/MANIFEST.MF" || upper.endsWith(".SF") ||
              upper.endsWith(".RSA") || upper.endsWith(".DSA") || upper.endsWith(".EC"))
          ) {
            saved += entry.compressedSize
          }
        }
      }
      if (modConfig.stripDebugMetadata) {
        report.entries.forEach { entry ->
          if (entry.name == "kotlin-tooling-metadata.json" ||
            entry.name == "DebugProbesKt.bin" ||
            entry.name.endsWith(".kotlin_builtins") ||
            (entry.name.startsWith("META-INF/") && entry.name.endsWith(".version"))
          ) {
            saved += entry.compressedSize
          }
        }
      }
      return saved
    }
}

class ApkModViewModel(application: Application) : AndroidViewModel(application) {

  private val analyzer = ApkAnalyzerEngine(application)
  private val modifier = ApkModifierEngine(application)
  private val presetRepo = ModPresetRepository(application)

  private val _uiState = MutableStateFlow(ApkModUiState())
  val uiState: StateFlow<ApkModUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      val savedConfig = runCatching { presetRepo.configFlow.first() }.getOrDefault(ApkModConfig())
      _uiState.update { it.copy(modConfig = savedConfig) }
      inspectSelfApk()
    }
  }

  fun inspectSelfApk() {
    viewModelScope.launch {
      _uiState.update { it.copy(inspectionState = InspectionState.Loading) }
      analyzer.inspectSelfApk()
        .onSuccess { report -> applyLoadedReport(report) }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              inspectionState = InspectionState.Error(
                err.message ?: "Failed to inspect current APK.",
              ),
            )
          }
        }
    }
  }

  fun inspectDocumentUri(uri: Uri) {
    viewModelScope.launch {
      _uiState.update { it.copy(inspectionState = InspectionState.Loading) }
      analyzer.inspectDocumentUri(uri)
        .onSuccess { report ->
          applyLoadedReport(report)
          postStatus("Loaded ${report.displayName} (${formatBytes(report.totalApkBytes)})")
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              inspectionState = InspectionState.Error(
                err.message ?: "Could not parse selected .apk archive.",
              ),
            )
          }
        }
    }
  }

  fun inspectInstalledApp(summary: InstalledAppSummary) {
    viewModelScope.launch {
      _uiState.update { it.copy(inspectionState = InspectionState.Loading) }
      analyzer.inspectInstalledApp(summary)
        .onSuccess { report ->
          applyLoadedReport(report)
          postStatus("Inspecting ${report.displayName}")
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              inspectionState = InspectionState.Error(
                err.message ?: "Unable to read ${summary.packageName}.",
              ),
            )
          }
        }
    }
  }

  fun loadLauncherApps() {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingApps = true) }
      val apps = analyzer.queryLauncherApps()
      _uiState.update { it.copy(launcherApps = apps, isLoadingApps = false) }
    }
  }

  private fun applyLoadedReport(report: ApkInspectionReport) {
    _uiState.update { state ->
      val validSelectedAbis = if (report.abiBytes.isEmpty()) {
        emptySet()
      } else {
        val overlap = state.modConfig.selectedAbis.intersect(report.abiBytes.keys)
        overlap.ifEmpty { report.abiBytes.keys }
      }
      val syncedConfig = state.modConfig.copy(
        minSdkOverride = report.minSdk.coerceIn(21, 36),
        targetSdkOverride = report.targetSdk.coerceIn(24, 36),
        selectedAbis = validSelectedAbis,
      )
      state.copy(
        inspectionState = InspectionState.Ready(report),
        modConfig = syncedConfig,
        buildResult = null,
        entrySearchQuery = "",
      )
    }
  }

  fun updateConfig(transform: (ApkModConfig) -> ApkModConfig) {
    _uiState.update { state ->
      val updated = transform(state.modConfig)
      viewModelScope.launch { presetRepo.saveConfig(updated) }
      state.copy(modConfig = updated)
    }
  }

  fun toggleAbi(abi: String) {
    val report = _uiState.value.currentReport ?: return
    val allAbis = report.abiBytes.keys
    updateConfig { cfg ->
      val current = cfg.selectedAbis.ifEmpty { allAbis }
      val next = if (abi in current) {
        if (current.size <= 1) current else current - abi
      } else {
        current + abi
      }
      cfg.copy(selectedAbis = next)
    }
  }

  fun resetConfigToDefaults() {
    val report = _uiState.value.currentReport
    val fresh = ApkModConfig(
      minSdkOverride = report?.minSdk ?: 24,
      targetSdkOverride = report?.targetSdk ?: 36,
      selectedAbis = report?.abiBytes?.keys ?: emptySet(),
    )
    _uiState.update { it.copy(modConfig = fresh) }
    viewModelScope.launch { presetRepo.saveConfig(fresh) }
    postStatus("Reset build modifications to defaults")
  }

  fun buildModifiedApk() {
    val report = _uiState.value.currentReport ?: return
    if (_uiState.value.isBuildingApk) return

    viewModelScope.launch {
      _uiState.update { it.copy(isBuildingApk = true) }
      modifier.buildModifiedApk(report, _uiState.value.modConfig)
        .onSuccess { result ->
          _uiState.update {
            it.copy(
              isBuildingApk = false,
              buildResult = result,
            )
          }
          val deltaText = if (result.savedBytes >= 0L) {
            "saved ${formatBytes(result.savedBytes)}"
          } else {
            "+${formatBytes(-result.savedBytes)}"
          }
          postStatus("Built ${result.outputFileName} ($deltaText)")
        }
        .onFailure { err ->
          _uiState.update { it.copy(isBuildingApk = false) }
          postStatus("Build failed: ${err.message ?: "Unknown error"}")
        }
    }
  }

  fun exportModifiedApk(destinationUri: Uri) {
    val result = _uiState.value.buildResult ?: return
    viewModelScope.launch {
      modifier.exportModifiedApkToUri(result, destinationUri)
        .onSuccess { bytes ->
          postStatus("Exported modified APK (${formatBytes(bytes)})")
        }
        .onFailure { err ->
          postStatus("Export failed: ${err.message ?: "Unable to write file"}")
        }
    }
  }

  fun exportSourceApk(destinationUri: Uri) {
    val report = _uiState.value.currentReport ?: return
    viewModelScope.launch {
      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
          val src = java.io.File(report.sourcePath)
          if (!src.exists() || !src.canRead()) error("Source APK is not readable.")
          getApplication<Application>().contentResolver.openOutputStream(destinationUri)?.use { out ->
            src.inputStream().use { input -> input.copyTo(out, bufferSize = 64 * 1024) }
          } ?: error("Unable to open destination file.")
          src.length()
        }
      }.onSuccess { bytes ->
        postStatus("Saved ${report.displayName} APK (${formatBytes(bytes)})")
      }.onFailure { err ->
        postStatus("Export failed: ${err.message ?: "Unable to save APK"}")
      }
    }
  }

  fun updateEntrySearch(query: String) {
    _uiState.update { it.copy(entrySearchQuery = query) }
  }

  fun updateDiffSearch(query: String) {
    _uiState.update { it.copy(diffSearchQuery = query) }
  }

  fun updateDiffFilter(filter: DiffFilter) {
    _uiState.update { it.copy(diffFilter = filter) }
  }

  fun postStatus(message: String) {
    _uiState.update { it.copy(statusMessage = message) }
  }

  fun clearStatusMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }

  fun filteredDiffItems() = _uiState.value.buildResult?.diffItems.orEmpty().filter { item ->
    val matchesFilter = when (_uiState.value.diffFilter) {
      DiffFilter.ALL -> true
      DiffFilter.REMOVED -> item.status == ApkDiffStatus.REMOVED
      DiffFilter.ADDED -> item.status == ApkDiffStatus.ADDED
      DiffFilter.MODIFIED -> item.status == ApkDiffStatus.RECOMPRESSED
    }
    val q = _uiState.value.diffSearchQuery.trim()
    val matchesQuery = q.isEmpty() || item.path.contains(q, ignoreCase = true)
    matchesFilter && matchesQuery
  }
}
