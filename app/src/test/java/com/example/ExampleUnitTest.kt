package com.example

import com.example.data.ApkEntryCategory
import com.example.data.ApkInspectionReport
import com.example.data.ApkModConfig
import com.example.data.ApkModifierEngine
import com.example.data.ApkSourceType
import com.example.data.GradleScriptGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.lang.reflect.Proxy
import java.nio.file.Files
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class ExampleUnitTest {

  @Test
  fun `repackages apk with abi pruning, metadata strip, and build stamp`() {
    val tempDir = Files.createTempDirectory("apk_mod_test").toFile()
    try {
      val inputApk = File(tempDir, "sample_input.apk")
      val outputApk = File(tempDir, "sample_output_mod.apk")
      val arscBytes = ByteArray(128) { 0x42 }

      ZipOutputStream(FileOutputStream(inputApk)).use { zos ->
        zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
        zos.write("<manifest/>".toByteArray())
        zos.closeEntry()

        zos.putNextEntry(ZipEntry("classes.dex"))
        zos.write(ByteArray(256) { 0x11 })
        zos.closeEntry()

        val arscEntry = ZipEntry("resources.arsc").apply {
          method = ZipEntry.STORED
          size = arscBytes.size.toLong()
          compressedSize = arscBytes.size.toLong()
          crc = CRC32().apply { update(arscBytes) }.value
        }
        zos.putNextEntry(arscEntry)
        zos.write(arscBytes)
        zos.closeEntry()

        zos.putNextEntry(ZipEntry("lib/arm64-v8a/libcore.so"))
        zos.write(ByteArray(1024) { 0x55 })
        zos.closeEntry()

        zos.putNextEntry(ZipEntry("lib/x86_64/libcore.so"))
        zos.write(ByteArray(2048) { 0x66 })
        zos.closeEntry()

        zos.putNextEntry(ZipEntry("DebugProbesKt.bin"))
        zos.write(ByteArray(512) { 0x77 })
        zos.closeEntry()

        zos.putNextEntry(ZipEntry("META-INF/CERT.RSA"))
        zos.write(ByteArray(256) { 0x88.toByte() })
        zos.closeEntry()
      }

      val report = ApkInspectionReport(
        sourceType = ApkSourceType.DOCUMENT_URI,
        displayName = "SampleApp",
        packageName = "com.example.sample",
        versionName = "1.0.0",
        versionCode = 10L,
        minSdk = 24,
        targetSdk = 36,
        isDebuggable = false,
        sourcePath = inputApk.absolutePath,
        totalApkBytes = inputApk.length(),
        totalUncompressedBytes = 4224L,
        entryCount = 7,
        categoryBytes = mapOf(ApkEntryCategory.DEX to 256L),
        abiBytes = mapOf("arm64-v8a" to 1024L, "x86_64" to 2048L),
        permissions = emptyList(),
        activities = emptyList(),
        services = emptyList(),
        receivers = emptyList(),
        signatures = emptyList(),
        entries = emptyList(),
      )

      val config = ApkModConfig(
        selectedAbis = setOf("arm64-v8a"),
        stripDebugMetadata = true,
        stripSignatures = true,
        injectBuildStamp = true,
        compressionLevel = 9,
      )

      val result = ApkModifierEngine.repackageApkFile(inputApk, outputApk, report, config)

      assertEquals(3, result.removedCount)
      assertEquals(1, result.addedCount)

      ZipFile(outputApk).use { outZip ->
        assertTrue(outZip.getEntry("lib/arm64-v8a/libcore.so") != null)
        assertFalse(outZip.getEntry("lib/x86_64/libcore.so") != null)
        assertFalse(outZip.getEntry("DebugProbesKt.bin") != null)
        assertFalse(outZip.getEntry("META-INF/CERT.RSA") != null)
        assertTrue(outZip.getEntry(ApkModifierEngine.MOD_STAMP_ENTRY_PATH) != null)
        assertEquals(ZipEntry.STORED, outZip.getEntry("resources.arsc").method)
      }

      val gradle = GradleScriptGenerator.generateBuildGradleKts(report, config)
      assertTrue(gradle.contains("versionCode = 11"))
      assertTrue(gradle.contains("arm64-v8a"))
    } finally {
      tempDir.deleteRecursively()
    }
  }
}
