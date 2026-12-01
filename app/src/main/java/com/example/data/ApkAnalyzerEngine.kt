package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

class ApkAnalyzerEngine(private val context: Context) {

  suspend fun inspectSelfApk(): Result<ApkInspectionReport> = withContext(Dispatchers.IO) {
    runCatching {
      val pm = context.packageManager
      val pkgInfo = getInstalledPackageInfo(pm, context.packageName)
        ?: error("Unable to read current application package metadata.")
      val apkPath = pkgInfo.applicationInfo?.sourceDir
        ?: error("Current application APK path is unavailable.")
      analyzeApkFile(
        apkFile = File(apkPath),
        packageInfo = pkgInfo,
        sourceType = ApkSourceType.SELF_APP,
        fallbackLabel = context.applicationInfo.loadLabel(pm).toString(),
      )
    }
  }

  suspend fun inspectInstalledApp(summary: InstalledAppSummary): Result<ApkInspectionReport> =
    withContext(Dispatchers.IO) {
      runCatching {
        val pm = context.packageManager
        val pkgInfo = getInstalledPackageInfo(pm, summary.packageName)
          ?: error("Package ${summary.packageName} is no longer accessible.")
        val apkFile = File(summary.sourceDir)
        if (!apkFile.exists() || !apkFile.canRead()) {
          error("APK archive at ${summary.sourceDir} is not readable on this device.")
        }
        analyzeApkFile(
          apkFile = apkFile,
          packageInfo = pkgInfo,
          sourceType = ApkSourceType.INSTALLED_APP,
          fallbackLabel = summary.label,
        )
      }
    }

  suspend fun inspectDocumentUri(uri: Uri): Result<ApkInspectionReport> = withContext(Dispatchers.IO) {
    runCatching {
      val cacheFolder = File(context.cacheDir, "inspected_apks").apply { mkdirs() }
      val tempApk = File(cacheFolder, "imported_${System.currentTimeMillis()}.apk")
      context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(tempApk).use { output ->
          input.copyTo(output, bufferSize = 64 * 1024)
        }
      } ?: error("Failed to open selected APK stream.")

      if (!tempApk.exists() || tempApk.length() == 0L) {
        error("Selected file is empty or unreadable.")
      }

      val pm = context.packageManager
      val archiveInfo = getArchivePackageInfo(pm, tempApk.absolutePath)
      val fileName = resolveFileName(uri) ?: tempApk.name
      archiveInfo?.applicationInfo?.sourceDir = tempApk.absolutePath
      archiveInfo?.applicationInfo?.publicSourceDir = tempApk.absolutePath

      val fallbackLabel = archiveInfo?.applicationInfo?.loadLabel(pm)?.toString()
        ?.takeIf { it.isNotBlank() } ?: fileName.removeSuffix(".apk")

      analyzeApkFile(
        apkFile = tempApk,
        packageInfo = archiveInfo,
        sourceType = ApkSourceType.DOCUMENT_URI,
        fallbackLabel = fallbackLabel,
      )
    }
  }

  suspend fun queryLauncherApps(): List<InstalledAppSummary> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
      addCategory(Intent.CATEGORY_LAUNCHER)
    }
    @Suppress("DEPRECATION")
    val resolved = pm.queryIntentActivities(launcherIntent, 0)
    resolved
      .asSequence()
      .mapNotNull { info -> info.activityInfo?.applicationInfo }
      .distinctBy { it.packageName }
      .mapNotNull { appInfo ->
        val sourceFile = File(appInfo.sourceDir ?: return@mapNotNull null)
        if (!sourceFile.exists() || !sourceFile.canRead()) return@mapNotNull null
        val pkgInfo = runCatching { getInstalledPackageInfo(pm, appInfo.packageName) }.getOrNull()
        val versionCode = pkgInfo?.let(::extractVersionCode) ?: 0L
        val versionName = pkgInfo?.versionName ?: "1.0"
        InstalledAppSummary(
          label = appInfo.loadLabel(pm).toString().ifBlank { appInfo.packageName },
          packageName = appInfo.packageName,
          versionName = versionName,
          versionCode = versionCode,
          sourceDir = sourceFile.absolutePath,
          apkSizeBytes = sourceFile.length(),
        )
      }
      .sortedWith(
        compareByDescending<InstalledAppSummary> { it.packageName == context.packageName }
          .thenBy { it.label.lowercase(Locale.ROOT) },
      )
      .toList()
  }

  private fun analyzeApkFile(
    apkFile: File,
    packageInfo: PackageInfo?,
    sourceType: ApkSourceType,
    fallbackLabel: String,
  ): ApkInspectionReport {
    val pm = context.packageManager
    val appInfo = packageInfo?.applicationInfo
    val label = appInfo?.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: fallbackLabel

    val entries = mutableListOf<ApkZipEntryInfo>()
    val categoryTotals = linkedMapOf<ApkEntryCategory, Long>()
    val abiTotals = linkedMapOf<String, Long>()
    var totalUncompressed = 0L

    ZipFile(apkFile).use { zip ->
      val enumEntries = zip.entries()
      while (enumEntries.hasMoreElements()) {
        val entry = enumEntries.nextElement()
        if (entry.isDirectory) continue
        val compressed = entry.compressedSize.coerceAtLeast(0L)
        val uncompressed = entry.size.coerceAtLeast(0L)
        totalUncompressed += uncompressed

        val category = categorizeEntry(entry.name)
        categoryTotals[category] = (categoryTotals[category] ?: 0L) + compressed

        val abi = extractAbi(entry.name)
        if (abi != null) {
          abiTotals[abi] = (abiTotals[abi] ?: 0L) + compressed
        }

        val methodLabel = when (entry.method) {
          ZipEntry.STORED -> "STORED"
          ZipEntry.DEFLATED -> "DEFLATED"
          else -> "OTHER"
        }

        entries.add(
          ApkZipEntryInfo(
            name = entry.name,
            compressedSize = compressed,
            uncompressedSize = uncompressed,
            method = methodLabel,
            crc = entry.crc,
            category = category,
            abi = abi,
          ),
        )
      }
    }

    val sortedEntries = entries.sortedByDescending { it.compressedSize }
    val signatures = extractSignatures(packageInfo)
    val permissions = packageInfo?.requestedPermissions?.toList().orEmpty().distinct().sorted()
    val activities = packageInfo?.activities?.map { it.name }.orEmpty()
    val services = packageInfo?.services?.map { it.name }.orEmpty()
    val receivers = packageInfo?.receivers?.map { it.name }.orEmpty()
    val isDebuggable = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    return ApkInspectionReport(
      sourceType = sourceType,
      displayName = label,
      packageName = packageInfo?.packageName ?: fallbackLabel,
      versionName = packageInfo?.versionName ?: "Unknown",
      versionCode = packageInfo?.let(::extractVersionCode) ?: 0L,
      minSdk = appInfo?.minSdkVersion ?: 24,
      targetSdk = appInfo?.targetSdkVersion ?: Build.VERSION.SDK_INT,
      isDebuggable = isDebuggable,
      sourcePath = apkFile.absolutePath,
      totalApkBytes = apkFile.length(),
      totalUncompressedBytes = totalUncompressed,
      entryCount = entries.size,
      categoryBytes = categoryTotals,
      abiBytes = abiTotals,
      permissions = permissions,
      activities = activities,
      services = services,
      receivers = receivers,
      signatures = signatures,
      entries = sortedEntries,
    )
  }

  private fun categorizeEntry(name: String): ApkEntryCategory {
    return when {
      name.endsWith(".dex") -> ApkEntryCategory.DEX
      name.startsWith("lib/") -> ApkEntryCategory.NATIVE_LIB
      name == "resources.arsc" || name.startsWith("res/") -> ApkEntryCategory.RESOURCES
      name.startsWith("assets/") -> ApkEntryCategory.ASSETS
      name.startsWith("META-INF/") &&
        (name.endsWith(".RSA") || name.endsWith(".DSA") || name.endsWith(".EC") ||
          name.endsWith(".SF") || name == "META-INF/MANIFEST.MF") -> ApkEntryCategory.SIGNATURE
      name == "AndroidManifest.xml" || name.startsWith("META-INF/") ||
        name.endsWith(".properties") || name.endsWith(".version") -> ApkEntryCategory.MANIFEST_META
      else -> ApkEntryCategory.OTHER
    }
  }

  private fun extractAbi(name: String): String? {
    if (!name.startsWith("lib/")) return null
    val parts = name.split("/")
    return if (parts.size >= 3 && parts[1].isNotBlank()) parts[1] else null
  }

  @Suppress("DEPRECATION")
  private fun getInstalledPackageInfo(pm: PackageManager, packageName: String): PackageInfo? {
    val flags = PackageManager.GET_PERMISSIONS or
      PackageManager.GET_ACTIVITIES or
      PackageManager.GET_SERVICES or
      PackageManager.GET_RECEIVERS or
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        PackageManager.GET_SIGNING_CERTIFICATES
      } else {
        PackageManager.GET_SIGNATURES
      }
    return pm.getPackageInfo(packageName, flags)
  }

  @Suppress("DEPRECATION")
  private fun getArchivePackageInfo(pm: PackageManager, apkPath: String): PackageInfo? {
    val flags = PackageManager.GET_PERMISSIONS or
      PackageManager.GET_ACTIVITIES or
      PackageManager.GET_SERVICES or
      PackageManager.GET_RECEIVERS or
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        PackageManager.GET_SIGNING_CERTIFICATES
      } else {
        PackageManager.GET_SIGNATURES
      }
    return pm.getPackageArchiveInfo(apkPath, flags)
  }

  @Suppress("DEPRECATION")
  private fun extractVersionCode(info: PackageInfo): Long {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      info.longVersionCode
    } else {
      info.versionCode.toLong()
    }
  }

  @Suppress("DEPRECATION")
  private fun extractSignatures(packageInfo: PackageInfo?): List<ApkSignatureInfo> {
    if (packageInfo == null) return emptyList()
    val rawSignatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val signingInfo = packageInfo.signingInfo
      when {
        signingInfo == null -> emptyArray()
        signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
        else -> signingInfo.signingCertificateHistory
      }
    } else {
      packageInfo.signatures ?: emptyArray()
    }

    val certFactory = CertificateFactory.getInstance("X.509")
    val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    return rawSignatures.mapNotNull { sig ->
      runCatching {
        val bytes = sig.toByteArray()
        val cert = certFactory.generateCertificate(ByteArrayInputStream(bytes)) as X509Certificate
        ApkSignatureInfo(
          subject = cert.subjectX500Principal.name,
          issuer = cert.issuerX500Principal.name,
          sha256 = digestHex(bytes, "SHA-256"),
          sha1 = digestHex(bytes, "SHA-1"),
          algorithm = cert.sigAlgName,
          validFrom = dateFmt.format(Date(cert.notBefore.time)),
          validTo = dateFmt.format(Date(cert.notAfter.time)),
        )
      }.getOrNull()
    }
  }

  private fun digestHex(bytes: ByteArray, algorithm: String): String {
    val digest = MessageDigest.getInstance(algorithm).digest(bytes)
    return digest.joinToString(":") { "%02X".format(it) }
  }

  private fun resolveFileName(uri: Uri): String? {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
      val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
      if (idx >= 0 && cursor.moveToFirst()) {
        return cursor.getString(idx)
      }
    }
    return uri.lastPathSegment?.substringAfterLast('/')
  }
}
