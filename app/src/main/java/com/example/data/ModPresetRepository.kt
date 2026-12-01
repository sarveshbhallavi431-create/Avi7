package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.apkModDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "apk_mod_presets",
)

class ModPresetRepository(private val context: Context) {

  val configFlow: Flow<ApkModConfig> = context.apkModDataStore.data.map { prefs ->
    ApkModConfig(
      applicationIdSuffix = prefs[KEY_APP_ID_SUFFIX] ?: ".mod",
      versionNameOverride = prefs[KEY_VERSION_NAME] ?: "",
      versionCodeDelta = prefs[KEY_VERSION_DELTA] ?: 1,
      minSdkOverride = prefs[KEY_MIN_SDK] ?: 24,
      targetSdkOverride = prefs[KEY_TARGET_SDK] ?: 36,
      buildType = prefs[KEY_BUILD_TYPE] ?: "release",
      selectedAbis = prefs[KEY_SELECTED_ABIS] ?: emptySet(),
      stripDebugMetadata = prefs[KEY_STRIP_DEBUG] ?: true,
      stripSignatures = prefs[KEY_STRIP_SIGNATURES] ?: true,
      injectBuildStamp = prefs[KEY_INJECT_STAMP] ?: true,
      compressionLevel = prefs[KEY_COMPRESSION_LEVEL] ?: 9,
      minifyEnabled = prefs[KEY_MINIFY] ?: true,
      shrinkResources = prefs[KEY_SHRINK_RES] ?: true,
      crunchPngs = prefs[KEY_CRUNCH_PNGS] ?: false,
      abiSplitsEnabled = prefs[KEY_ABI_SPLITS] ?: true,
    )
  }

  suspend fun saveConfig(config: ApkModConfig) {
    context.apkModDataStore.edit { prefs ->
      prefs[KEY_APP_ID_SUFFIX] = config.applicationIdSuffix
      prefs[KEY_VERSION_NAME] = config.versionNameOverride
      prefs[KEY_VERSION_DELTA] = config.versionCodeDelta
      prefs[KEY_MIN_SDK] = config.minSdkOverride
      prefs[KEY_TARGET_SDK] = config.targetSdkOverride
      prefs[KEY_BUILD_TYPE] = config.buildType
      prefs[KEY_SELECTED_ABIS] = config.selectedAbis
      prefs[KEY_STRIP_DEBUG] = config.stripDebugMetadata
      prefs[KEY_STRIP_SIGNATURES] = config.stripSignatures
      prefs[KEY_INJECT_STAMP] = config.injectBuildStamp
      prefs[KEY_COMPRESSION_LEVEL] = config.compressionLevel
      prefs[KEY_MINIFY] = config.minifyEnabled
      prefs[KEY_SHRINK_RES] = config.shrinkResources
      prefs[KEY_CRUNCH_PNGS] = config.crunchPngs
      prefs[KEY_ABI_SPLITS] = config.abiSplitsEnabled
    }
  }

  companion object {
    private val KEY_APP_ID_SUFFIX = stringPreferencesKey("app_id_suffix")
    private val KEY_VERSION_NAME = stringPreferencesKey("version_name_override")
    private val KEY_VERSION_DELTA = intPreferencesKey("version_code_delta")
    private val KEY_MIN_SDK = intPreferencesKey("min_sdk_override")
    private val KEY_TARGET_SDK = intPreferencesKey("target_sdk_override")
    private val KEY_BUILD_TYPE = stringPreferencesKey("build_type")
    private val KEY_SELECTED_ABIS = stringSetPreferencesKey("selected_abis")
    private val KEY_STRIP_DEBUG = booleanPreferencesKey("strip_debug_metadata")
    private val KEY_STRIP_SIGNATURES = booleanPreferencesKey("strip_signatures")
    private val KEY_INJECT_STAMP = booleanPreferencesKey("inject_build_stamp")
    private val KEY_COMPRESSION_LEVEL = intPreferencesKey("compression_level")
    private val KEY_MINIFY = booleanPreferencesKey("minify_enabled")
    private val KEY_SHRINK_RES = booleanPreferencesKey("shrink_resources")
    private val KEY_CRUNCH_PNGS = booleanPreferencesKey("crunch_pngs")
    private val KEY_ABI_SPLITS = booleanPreferencesKey("abi_splits_enabled")
  }
}
