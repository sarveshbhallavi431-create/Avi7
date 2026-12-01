package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ModProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val applicationIdSuffix: String = ".mod",
  val versionNameOverride: String = "",
  val versionCodeDelta: Long = 1L,
  val buildType: String = "release",
  val selectedAbis: List<String> = emptyList(),
  val stripDebugMetadata: Boolean = true,
  val stripSignatures: Boolean = true,
  val injectBuildStamp: Boolean = true,
  val compressionLevel: Long = 9L,
  val minifyEnabled: Boolean = true,
  val shrinkResources: Boolean = true,
  val crunchPngs: Boolean = false,
  val abiSplitsEnabled: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toApkModConfig(): ApkModConfig = ApkModConfig(
    applicationIdSuffix = applicationIdSuffix,
    versionNameOverride = versionNameOverride,
    versionCodeDelta = versionCodeDelta.toInt().coerceIn(0, 10000),
    buildType = buildType.takeIf { it in VALID_BUILD_TYPES } ?: "release",
    selectedAbis = selectedAbis.toSet(),
    stripDebugMetadata = stripDebugMetadata,
    stripSignatures = stripSignatures,
    injectBuildStamp = injectBuildStamp,
    compressionLevel = compressionLevel.toInt().coerceIn(1, 9),
    minifyEnabled = minifyEnabled,
    shrinkResources = shrinkResources,
    crunchPngs = crunchPngs,
    abiSplitsEnabled = abiSplitsEnabled,
  )

  companion object {
    val VALID_BUILD_TYPES = setOf("release", "debug", "benchmark")
  }
}

@Keep
@IgnoreExtraProperties
data class BuildRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val packageName: String = "",
  val displayName: String = "",
  val outputFileName: String = "",
  val originalBytes: Long = 0L,
  val modifiedBytes: Long = 0L,
  val savedBytes: Long = 0L,
  val removedCount: Long = 0L,
  val addedCount: Long = 0L,
  val modifiedCount: Long = 0L,
  val keptCount: Long = 0L,
  val buildType: String = "release",
  val compressionLevel: Long = 9L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)
