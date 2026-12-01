package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class ApkModifierEngine(private val context: Context) {

  suspend fun buildModifiedApk(
    report: ApkInspectionReport,
    config: ApkModConfig,
  ): Result<ApkBuildResult> = withContext(Dispatchers.IO) {
    runCatching {
      val sourceFile = File(report.sourcePath)
      if (!sourceFile.exists() || !sourceFile.canRead()) {
        error("Source APK file is missing or unreadable.")
      }

      val outputDir = File(context.cacheDir, "modified_builds").apply { mkdirs() }
      val safePkg = report.packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
      val outFileName = "${safePkg}_v${report.versionCode + config.versionCodeDelta}_mod.apk"
      val outFile = File(outputDir, outFileName)
      repackageApkFile(sourceFile = sourceFile, outFile = outFile, report = report, config = config)
    }
  }

  internal fun repackageApkFile(
    sourceFile: File,
    outFile: File,
    report: ApkInspectionReport,
    config: ApkModConfig,
  ): ApkBuildResult = Companion.repackageApkFile(sourceFile, outFile, report, config)

  suspend fun exportModifiedApkToUri(buildResult: ApkBuildResult, destinationUri: Uri): Result<Long> =
    withContext(Dispatchers.IO) {
      runCatching {
        val file = File(buildResult.outputFilePath)
        if (!file.exists()) error("Modified APK build file no longer exists in cache.")
        context.contentResolver.openOutputStream(destinationUri)?.use { out ->
          file.inputStream().use { input ->
            input.copyTo(out, bufferSize = 64 * 1024)
          }
        } ?: error("Unable to open destination file for export.")
        file.length()
      }
    }

  companion object {
    const val MOD_STAMP_ENTRY_PATH = "assets/apk_build_mod.json"

    internal fun repackageApkFile(
      sourceFile: File,
      outFile: File,
      report: ApkInspectionReport,
      config: ApkModConfig,
    ): ApkBuildResult {
      if (outFile.exists()) outFile.delete()
      val outFileName = outFile.name

      val diffItems = mutableListOf<ApkDiffItem>()
      var removedCount = 0
      var addedCount = 0
      var modifiedCount = 0
      var keptCount = 0
      val seenEntries = HashSet<String>()

      val effectiveVersionName = config.versionNameOverride.ifBlank {
        "${report.versionName}-mod"
      }
      val effectiveVersionCode = report.versionCode + config.versionCodeDelta
      val effectiveAppId = buildString {
        append(report.packageName)
        if (config.applicationIdSuffix.isNotBlank() &&
          !report.packageName.endsWith(config.applicationIdSuffix)
        ) {
          append(config.applicationIdSuffix)
        }
      }

      val modTimestamp = System.currentTimeMillis()
      val modStampJson = buildModStampJson(
        report = report,
        config = config,
        effectiveAppId = effectiveAppId,
        effectiveVersionName = effectiveVersionName,
        effectiveVersionCode = effectiveVersionCode,
        timestampMillis = modTimestamp,
      )

      ZipFile(sourceFile).use { zipIn ->
        ZipOutputStream(FileOutputStream(outFile).buffered(64 * 1024)).use { zos ->
          zos.setLevel(config.compressionLevel.coerceIn(1, 9))

          val entries = zipIn.entries()
          while (entries.hasMoreElements()) {
            val entry = entries.nextElement()
            if (entry.isDirectory) continue
            if (!seenEntries.add(entry.name)) continue

            val origBytes = entry.compressedSize.coerceAtLeast(0L)

            if (shouldStripEntry(entry.name, report.abiBytes.keys, config)) {
              removedCount++
              diffItems.add(
                ApkDiffItem(
                  path = entry.name,
                  status = ApkDiffStatus.REMOVED,
                  originalBytes = origBytes,
                  modifiedBytes = 0L,
                ),
              )
              continue
            }

            if (entry.name == MOD_STAMP_ENTRY_PATH && config.injectBuildStamp) {
              continue
            }

            val rawData = zipIn.getInputStream(entry).use { it.readBytes() }
            val preserveStored = entry.method == ZipEntry.STORED || entry.name == "resources.arsc"

            val outEntry = ZipEntry(entry.name)
            if (preserveStored) {
              val crc = CRC32().apply { update(rawData) }.value
              outEntry.method = ZipEntry.STORED
              outEntry.size = rawData.size.toLong()
              outEntry.compressedSize = rawData.size.toLong()
              outEntry.crc = crc
            } else {
              outEntry.method = ZipEntry.DEFLATED
            }

            zos.putNextEntry(outEntry)
            zos.write(rawData)
            zos.closeEntry()

            val newSize = outEntry.compressedSize.takeIf { it >= 0L } ?: rawData.size.toLong()
            val status = if (kotlin.math.abs(newSize - origBytes) > 8L) {
              modifiedCount++
              ApkDiffStatus.RECOMPRESSED
            } else {
              keptCount++
              ApkDiffStatus.UNCHANGED
            }
            diffItems.add(
              ApkDiffItem(
                path = entry.name,
                status = status,
                originalBytes = origBytes,
                modifiedBytes = newSize,
              ),
            )
          }

          if (config.injectBuildStamp) {
            val stampBytes = modStampJson.toByteArray(Charsets.UTF_8)
            val stampEntry = ZipEntry(MOD_STAMP_ENTRY_PATH).apply {
              method = ZipEntry.DEFLATED
            }
            zos.putNextEntry(stampEntry)
            zos.write(stampBytes)
            zos.closeEntry()
            val writtenSize = stampEntry.compressedSize.takeIf { it >= 0L } ?: stampBytes.size.toLong()
            addedCount++
            diffItems.add(
              ApkDiffItem(
                path = MOD_STAMP_ENTRY_PATH,
                status = ApkDiffStatus.ADDED,
                originalBytes = 0L,
                modifiedBytes = writtenSize,
              ),
            )
          }
        }
      }

      val originalTotal = sourceFile.length()
      val modifiedTotal = outFile.length()
      val sortedDiffs = diffItems.sortedWith(
        compareBy<ApkDiffItem> {
          when (it.status) {
            ApkDiffStatus.ADDED -> 0
            ApkDiffStatus.REMOVED -> 1
            ApkDiffStatus.RECOMPRESSED -> 2
            ApkDiffStatus.UNCHANGED -> 3
          }
        }.thenByDescending { kotlin.math.abs(it.deltaBytes) },
      )

      return ApkBuildResult(
        outputFilePath = outFile.absolutePath,
        outputFileName = outFileName,
        originalBytes = originalTotal,
        modifiedBytes = modifiedTotal,
        savedBytes = originalTotal - modifiedTotal,
        removedCount = removedCount,
        addedCount = addedCount,
        modifiedCount = modifiedCount,
        keptCount = keptCount,
        diffItems = sortedDiffs,
        generatedAtMillis = modTimestamp,
        modSummaryJson = modStampJson,
      )
    }

    private fun shouldStripEntry(
      name: String,
      availableAbis: Set<String>,
      config: ApkModConfig,
    ): Boolean {
      if (name.startsWith("lib/") && config.selectedAbis.isNotEmpty() && availableAbis.isNotEmpty()) {
        val abi = name.split("/").getOrNull(1)
        if (abi != null && abi !in config.selectedAbis) {
          return true
        }
      }
      if (config.stripSignatures && name.startsWith("META-INF/")) {
        val upper = name.uppercase()
        if (upper == "META-INF/MANIFEST.MF" ||
          upper.endsWith(".SF") ||
          upper.endsWith(".RSA") ||
          upper.endsWith(".DSA") ||
          upper.endsWith(".EC")
        ) {
          return true
        }
      }
      if (config.stripDebugMetadata) {
        if (name == "kotlin-tooling-metadata.json" ||
          name == "DebugProbesKt.bin" ||
          name.endsWith(".kotlin_builtins") ||
          (name.startsWith("META-INF/") && name.endsWith(".version"))
        ) {
          return true
        }
      }
      return false
    }

    private fun buildModStampJson(
      report: ApkInspectionReport,
      config: ApkModConfig,
      effectiveAppId: String,
      effectiveVersionName: String,
      effectiveVersionCode: Long,
      timestampMillis: Long,
    ): String {
      val keptAbis = if (config.selectedAbis.isEmpty()) report.abiBytes.keys else config.selectedAbis
      val abisJson = keptAbis.joinToString(", ") { "\"$it\"" }
      return """
        {
          "tool": "APK Mod Workbench",
          "timestampMillis": $timestampMillis,
          "sourcePackage": "${report.packageName}",
          "targetApplicationId": "$effectiveAppId",
          "versionName": "$effectiveVersionName",
          "versionCode": $effectiveVersionCode,
          "minSdk": ${config.minSdkOverride},
          "targetSdk": ${config.targetSdkOverride},
          "buildType": "${config.buildType}",
          "compressionLevel": ${config.compressionLevel},
          "strippedSignatures": ${config.stripSignatures},
          "strippedDebugMetadata": ${config.stripDebugMetadata},
          "keptAbis": [$abisJson]
        }
      """.trimIndent()
    }
  }
}

object GradleScriptGenerator {

  fun generateBuildGradleKts(
    report: ApkInspectionReport?,
    config: ApkModConfig,
  ): String {
    val pkg = report?.packageName ?: "com.example.app"
    val verCode = (report?.versionCode ?: 1L) + config.versionCodeDelta
    val verName = config.versionNameOverride.ifBlank {
      report?.versionName?.let { "$it-mod" } ?: "1.0.0-mod"
    }
    val abis = when {
      config.selectedAbis.isNotEmpty() -> config.selectedAbis.sorted()
      report != null && report.abiBytes.isNotEmpty() -> report.abiBytes.keys.sorted()
      else -> listOf("arm64-v8a", "armeabi-v7a")
    }
    val abiListLiteral = abis.joinToString(", ") { "\"$it\"" }
    val suffixLine = if (config.applicationIdSuffix.isNotBlank()) {
      "            applicationIdSuffix = \"${config.applicationIdSuffix}\"\n"
    } else {
      ""
    }
    val splitsBlock = if (config.abiSplitsEnabled) {
      """
    splits {
        abi {
            isEnable = true
            reset()
            include($abiListLiteral)
            isUniversalApk = false
        }
    }
"""
    } else {
      ""
    }
    val packagingExcludes = buildList {
      if (config.stripDebugMetadata) {
        add("\"DebugProbesKt.bin\"")
        add("\"kotlin-tooling-metadata.json\"")
        add("\"META-INF/*.version\"")
      }
    }
    val packagingBlock = if (packagingExcludes.isNotEmpty()) {
      val excludesJoined = packagingExcludes.joinToString(", ")
      """
    packaging {
        resources {
            excludes += listOf($excludesJoined)
        }
    }
"""
    } else {
      ""
    }

    return """
android {
    namespace = "$pkg"
    compileSdk = ${config.targetSdkOverride}

    defaultConfig {
        applicationId = "$pkg"
        minSdk = ${config.minSdkOverride}
        targetSdk = ${config.targetSdkOverride}
        versionCode = $verCode
        versionName = "$verName"

        ndk {
            abiFilters += listOf($abiListLiteral)
        }
    }

    buildTypes {
        getByName("${config.buildType}") {
$suffixLine            isMinifyEnabled = ${config.minifyEnabled}
            isShrinkResources = ${config.shrinkResources && config.minifyEnabled}
            isCrunchPngs = ${config.crunchPngs}
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
$splitsBlock$packagingBlock}
    """.trimIndent()
  }

  fun generateProguardAndSigningSnippet(
    report: ApkInspectionReport?,
    config: ApkModConfig,
    buildResult: ApkBuildResult?,
  ): String {
    val apkName = buildResult?.outputFileName
      ?: "${report?.packageName ?: "app"}_mod.apk"
    return """
# proguard-rules.pro (R8 optimization)
-optimizationpasses 5
-allowaccessmodification
-repackageclasses 'o'
${if (config.stripDebugMetadata) "-assumenosideeffects class android.util.Log {\n    public static int d(...);\n    public static int v(...);\n}" else "# Keep debug logging enabled"}

# Re-align & re-sign modified APK for installation:
zipalign -p -f 4 $apkName aligned_$apkName
apksigner sign --ks release-key.jks --out signed_$apkName aligned_$apkName
apksigner verify --verbose signed_$apkName
    """.trimIndent()
  }
}
