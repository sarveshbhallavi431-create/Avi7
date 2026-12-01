package com.example.data

enum class ApkSourceType {
  SELF_APP,
  INSTALLED_APP,
  DOCUMENT_URI,
}

enum class ApkEntryCategory(val label: String) {
  DEX("DEX Bytecode"),
  NATIVE_LIB("Native Libs"),
  RESOURCES("Resources"),
  ASSETS("Assets"),
  MANIFEST_META("Manifest & Meta"),
  SIGNATURE("Signatures"),
  OTHER("Other"),
}

enum class ApkDiffStatus(val label: String) {
  REMOVED("Removed"),
  ADDED("Added"),
  RECOMPRESSED("Modified"),
  UNCHANGED("Unchanged"),
}

data class ApkZipEntryInfo(
  val name: String,
  val compressedSize: Long,
  val uncompressedSize: Long,
  val method: String,
  val crc: Long,
  val category: ApkEntryCategory,
  val abi: String? = null,
)

data class ApkSignatureInfo(
  val subject: String,
  val issuer: String,
  val sha256: String,
  val sha1: String,
  val algorithm: String,
  val validFrom: String,
  val validTo: String,
)

data class ApkInspectionReport(
  val sourceType: ApkSourceType,
  val displayName: String,
  val packageName: String,
  val versionName: String,
  val versionCode: Long,
  val minSdk: Int,
  val targetSdk: Int,
  val isDebuggable: Boolean,
  val sourcePath: String,
  val totalApkBytes: Long,
  val totalUncompressedBytes: Long,
  val entryCount: Int,
  val categoryBytes: Map<ApkEntryCategory, Long>,
  val abiBytes: Map<String, Long>,
  val permissions: List<String>,
  val activities: List<String>,
  val services: List<String>,
  val receivers: List<String>,
  val signatures: List<ApkSignatureInfo>,
  val entries: List<ApkZipEntryInfo>,
) {
  val compressionRatioPercent: Int
    get() =
      if (totalUncompressedBytes <= 0L) 0
      else ((1.0 - (totalApkBytes.toDouble() / totalUncompressedBytes.toDouble())) * 100.0)
        .toInt()
        .coerceIn(0, 99)
}

data class InstalledAppSummary(
  val label: String,
  val packageName: String,
  val versionName: String,
  val versionCode: Long,
  val sourceDir: String,
  val apkSizeBytes: Long,
)

data class ApkModConfig(
  val applicationIdSuffix: String = ".mod",
  val versionNameOverride: String = "",
  val versionCodeDelta: Int = 1,
  val minSdkOverride: Int = 24,
  val targetSdkOverride: Int = 36,
  val buildType: String = "release",
  val selectedAbis: Set<String> = emptySet(),
  val stripDebugMetadata: Boolean = true,
  val stripSignatures: Boolean = true,
  val injectBuildStamp: Boolean = true,
  val compressionLevel: Int = 9,
  val minifyEnabled: Boolean = true,
  val shrinkResources: Boolean = true,
  val crunchPngs: Boolean = false,
  val abiSplitsEnabled: Boolean = true,
)

data class ApkDiffItem(
  val path: String,
  val status: ApkDiffStatus,
  val originalBytes: Long,
  val modifiedBytes: Long,
) {
  val deltaBytes: Long
    get() = modifiedBytes - originalBytes
}

data class ApkBuildResult(
  val outputFilePath: String,
  val outputFileName: String,
  val originalBytes: Long,
  val modifiedBytes: Long,
  val savedBytes: Long,
  val removedCount: Int,
  val addedCount: Int,
  val modifiedCount: Int,
  val keptCount: Int,
  val diffItems: List<ApkDiffItem>,
  val generatedAtMillis: Long,
  val modSummaryJson: String,
) {
  val savedPercent: Float
    get() =
      if (originalBytes <= 0L) 0f
      else (savedBytes.toFloat() / originalBytes.toFloat()) * 100f
}

fun formatBytes(bytes: Long): String {
  val abs = kotlin.math.abs(bytes)
  val sign = if (bytes < 0L) "-" else ""
  return when {
    abs < 1024L -> "$sign$abs B"
    abs < 1024L * 1024L -> "$sign${"%.1f".format(abs / 1024.0)} KB"
    else -> "$sign${"%.2f".format(abs / (1024.0 * 1024.0))} MB"
  }
}
