package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id),
    ),
  )

  private fun requireUserId(expectedUid: String): String {
    val uid = auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    check(uid == expectedUid) { "Signed-in user changed; refusing cross-user operation." }
    return uid
  }

  fun observeModProfiles(userId: String): Flow<List<ModProfile>> = flow {
    val uid = requireUserId(userId)
    val path = "users/$uid/modProfiles"
    emitAll(
      db.collection("users").document(uid).collection("modProfiles")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            ModProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ).sortedByDescending { it.updatedAt ?: it.createdAt }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        },
    )
  }

  fun observeBuildRecords(userId: String): Flow<List<BuildRecord>> = flow {
    val uid = requireUserId(userId)
    val path = "users/$uid/buildRecords"
    emitAll(
      db.collection("users").document(uid).collection("buildRecords")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            BuildRecord::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ).sortedByDescending { it.createdAt }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        },
    )
  }

  suspend fun saveModProfile(
    userId: String,
    name: String,
    config: ApkModConfig,
  ): Result<String> {
    var docPath = "users/$userId/modProfiles"
    return try {
      val uid = requireUserId(userId)
      val cleanName = name.trim()
      require(cleanName.length in 1..60) { "Preset name must be 1 to 60 characters." }

      val docRef = db.collection("users").document(uid).collection("modProfiles").document()
      docPath = docRef.path

      val cleanBuildType = config.buildType.takeIf { it in ModProfile.VALID_BUILD_TYPES } ?: "release"
      val cleanAbis = config.selectedAbis.take(8).map { it.take(32) }
      val payload = mapOf(
        "userId" to uid,
        "name" to cleanName,
        "applicationIdSuffix" to config.applicationIdSuffix.take(30),
        "versionNameOverride" to config.versionNameOverride.take(40),
        "versionCodeDelta" to config.versionCodeDelta.coerceIn(0, 10000).toLong(),
        "buildType" to cleanBuildType,
        "selectedAbis" to cleanAbis,
        "stripDebugMetadata" to config.stripDebugMetadata,
        "stripSignatures" to config.stripSignatures,
        "injectBuildStamp" to config.injectBuildStamp,
        "compressionLevel" to config.compressionLevel.coerceIn(1, 9).toLong(),
        "minifyEnabled" to config.minifyEnabled,
        "shrinkResources" to config.shrinkResources,
        "crunchPngs" to config.crunchPngs,
        "abiSplitsEnabled" to config.abiSplitsEnabled,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun renameModProfile(
    userId: String,
    profileId: String,
    newName: String,
  ): Result<Unit> {
    var docPath = "users/$userId/modProfiles/$profileId"
    return try {
      val uid = requireUserId(userId)
      require(profileId.isNotBlank()) { "Profile ID must not be blank." }
      val cleanName = newName.trim()
      require(cleanName.length in 1..60) { "Preset name must be 1 to 60 characters." }

      val docRef = db.collection("users").document(uid).collection("modProfiles").document(profileId)
      docPath = docRef.path
      docRef.update(
        mapOf(
          "name" to cleanName,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteModProfile(userId: String, profileId: String): Result<Unit> {
    var docPath = "users/$userId/modProfiles/$profileId"
    return try {
      val uid = requireUserId(userId)
      require(profileId.isNotBlank()) { "Profile ID must not be blank." }
      val docRef = db.collection("users").document(uid).collection("modProfiles").document(profileId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun recordBuild(
    userId: String,
    report: ApkInspectionReport,
    config: ApkModConfig,
    result: ApkBuildResult,
  ): Result<String> {
    var docPath = "users/$userId/buildRecords"
    return try {
      val uid = requireUserId(userId)
      val docRef = db.collection("users").document(uid).collection("buildRecords").document()
      docPath = docRef.path

      val cleanBuildType = config.buildType.takeIf { it in ModProfile.VALID_BUILD_TYPES } ?: "release"
      val payload = mapOf(
        "userId" to uid,
        "packageName" to report.packageName.ifBlank { "unknown.package" }.take(150),
        "displayName" to report.displayName.ifBlank { "Unknown App" }.take(80),
        "outputFileName" to result.outputFileName.ifBlank { "modified.apk" }.take(180),
        "originalBytes" to result.originalBytes.coerceAtLeast(0L),
        "modifiedBytes" to result.modifiedBytes.coerceAtLeast(0L),
        "savedBytes" to result.savedBytes,
        "removedCount" to result.removedCount.toLong().coerceAtLeast(0L),
        "addedCount" to result.addedCount.toLong().coerceAtLeast(0L),
        "modifiedCount" to result.modifiedCount.toLong().coerceAtLeast(0L),
        "keptCount" to result.keptCount.toLong().coerceAtLeast(0L),
        "buildType" to cleanBuildType,
        "compressionLevel" to config.compressionLevel.coerceIn(1, 9).toLong(),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteBuildRecord(userId: String, recordId: String): Result<Unit> {
    var docPath = "users/$userId/buildRecords/$recordId"
    return try {
      val uid = requireUserId(userId)
      require(recordId.isNotBlank()) { "Record ID must not be blank." }
      val docRef = db.collection("users").document(uid).collection("buildRecords").document(recordId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }
}
