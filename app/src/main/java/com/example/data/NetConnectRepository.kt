package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ActiveSession
import com.example.model.AdminRecord
import com.example.model.AppConfig
import com.example.model.AppIconStyle
import com.example.model.AuditLog
import com.example.model.BroadcastMessage
import com.example.model.BroadcastPriority
import com.example.model.ButtonStylePreset
import com.example.model.ClientSource
import com.example.model.CustomTheme
import com.example.model.GlowEffectStyle
import com.example.model.ProtocolFilter
import com.example.model.SavedThemePack
import com.example.model.ThemeMusicMode
import com.example.model.ThemePreset
import com.example.model.UserProfile
import com.example.model.VpnProtocol
import com.example.model.VpnServer
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

class NetConnectRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("Требуется авторизация Google.")
  }

  private fun requireUserEmail(): String {
    return auth.currentUser?.email?.takeIf { it.isNotBlank() } ?: requireUserId()
  }

  private fun <T> Flow<T>.logAndRethrow(
    uid: String,
    opType: OperationType,
    path: String,
  ): Flow<T> = catch { error ->
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val toLog = firestoreError ?: (error as? Exception)
    if (toLog != null && auth.currentUser?.uid == uid) {
      handleFirestoreError(toLog, opType, path)
    }
    throw error
  }

  fun observeIsAdmin(uid: String, email: String?): Flow<Boolean> = flow {
    if (email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) && auth.currentUser?.isEmailVerified == true) {
      emit(true)
      return@flow
    }
    val path = "admins/$uid"
    emitAll(
      db.collection("admins")
        .document(uid)
        .snapshots()
        .map { snapshot -> snapshot.exists() }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          emit(false)
        }
    )
  }

  fun observeAppConfig(): Flow<AppConfig> = flow {
    val uid = requireUserId()
    val path = "app_config/global"
    emitAll(
      db.collection("app_config")
        .document("global")
        .snapshots()
        .map { snap ->
          snap.toObject(AppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: AppConfig()
        }
        .logAndRethrow(uid, OperationType.GET, path)
    )
  }

  fun observeActiveServers(): Flow<List<VpnServer>> = flow {
    val uid = requireUserId()
    val path = "servers"
    emitAll(
      db.collection("servers")
        .whereEqualTo("active", true)
        .snapshots()
        .map { snap ->
          snap.toObjects(VpnServer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.name.lowercase() }
        }
        .logAndRethrow(uid, OperationType.LIST, path)
    )
  }

  fun observeAllServersAdmin(): Flow<List<VpnServer>> = flow {
    val uid = requireUserId()
    val path = "servers"
    emitAll(
      db.collection("servers")
        .snapshots()
        .map { snap ->
          snap.toObjects(VpnServer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.name.lowercase() }
        }
        .logAndRethrow(uid, OperationType.LIST, path)
    )
  }

  fun observeActiveBroadcasts(): Flow<List<BroadcastMessage>> = flow {
    val uid = requireUserId()
    val path = "broadcasts"
    emitAll(
      db.collection("broadcasts")
        .whereEqualTo("active", true)
        .snapshots()
        .map { snap ->
          snap.toObjects(BroadcastMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .logAndRethrow(uid, OperationType.LIST, path)
    )
  }

  fun observeAllBroadcastsAdmin(): Flow<List<BroadcastMessage>> = flow {
    val uid = requireUserId()
    val path = "broadcasts"
    emitAll(
      db.collection("broadcasts")
        .snapshots()
        .map { snap ->
          snap.toObjects(BroadcastMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .logAndRethrow(uid, OperationType.LIST, path)
    )
  }

  fun observeMyUserProfile(uid: String): Flow<UserProfile?> = flow {
    val path = "users/$uid"
    emitAll(
      db.collection("users")
        .document(uid)
        .snapshots()
        .map { snap ->
          snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .logAndRethrow(uid, OperationType.GET, path)
    )
  }

  fun observeAllUsersAdmin(): Flow<List<UserProfile>> = flow {
    val uid = requireUserId()
    val path = "users"
    emitAll(
      db.collection("users")
        .snapshots()
        .map { snap ->
          snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.totalBytesRx + it.totalBytesTx }
        }
        .logAndRethrow(uid, OperationType.LIST, path)
    )
  }

  fun observeAllSessionsAdmin(): Flow<List<ActiveSession>> = flow {
    val uid = requireUserId()
    val path = "active_sessions"
    emitAll(
      db.collection("active_sessions")
        .snapshots()
        .map { snap ->
          snap.toObjects(ActiveSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt?.seconds ?: 0L }
        }
        .logAndRethrow(uid, OperationType.LIST, path)
    )
  }

  fun observeAuditLogsAdmin(): Flow<List<AuditLog>> = flow {
    val uid = requireUserId()
    val path = "audit_logs"
    emitAll(
      db.collection("audit_logs")
        .snapshots()
        .map { snap ->
          snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .logAndRethrow(uid, OperationType.LIST, path)
    )
  }

  fun observeAdminsList(): Flow<List<AdminRecord>> = flow {
    val uid = requireUserId()
    val path = "admins"
    emitAll(
      db.collection("admins")
        .snapshots()
        .map { snap ->
          snap.toObjects(AdminRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .logAndRethrow(uid, OperationType.LIST, path)
    )
  }

  fun observeCustomThemesAdmin(): Flow<List<CustomTheme>> = flow {
    val uid = requireUserId()
    val path = "custom_themes"
    emitAll(
      db.collection("custom_themes")
        .snapshots()
        .map { snap ->
          snap.toObjects(CustomTheme::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt?.seconds ?: 0L }
        }
        .logAndRethrow(uid, OperationType.LIST, path)
    )
  }

  fun observeThemePacks(): Flow<List<SavedThemePack>> = flow {
    val uid = requireUserId()
    val path = "theme_packs"
    emitAll(
      db.collection("theme_packs")
        .snapshots()
        .map { snap ->
          snap.toObjects(SavedThemePack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt?.seconds ?: 0L }
        }
        .logAndRethrow(uid, OperationType.LIST, path)
    )
  }

  suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
    val path = "users/${user.uid}"
    return try {
      val docRef = db.collection("users").document(user.uid)
      val existing = docRef.get().await()
      val safeName = user.displayName?.take(80)?.ifBlank { null }
        ?: user.email?.substringBefore('@')?.take(80)?.ifBlank { null }
        ?: "User"
      val safeEmail = user.email.orEmpty().take(160)
      if (!existing.exists()) {
        val payload =
          mapOf(
            "userId" to user.uid,
            "email" to safeEmail,
            "displayName" to safeName,
            "totalBytesRx" to 0L,
            "totalBytesTx" to 0L,
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        docRef.set(payload).await()
      } else {
        docRef.update(
          mapOf(
            "email" to safeEmail,
            "displayName" to safeName,
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun ensureGlobalConfigExistsForAdmin(): Result<Unit> {
    val path = "app_config/global"
    return try {
      val email = requireUserEmail().take(160)
      val docRef = db.collection("app_config").document("global")
      val snap = docRef.get().await()
      if (!snap.exists()) {
        docRef.set(
          mapOf(
            "themePreset" to ThemePreset.LOGO_SLATE.name,
            "accentHex" to "#38BDF8",
            "secondaryHex" to "#4CC9FF",
            "buttonStyle" to ButtonStylePreset.ROUNDED.name,
            "cardCornerDp" to 20,
            "customBgHex" to "",
            "customSurfaceHex" to "",
            "customButtonHex" to "",
            "glowEnabled" to true,
            "glowStyle" to GlowEffectStyle.SOFT_AMBIENT.name,
            "glowIntensity" to 0.65,
            "glowColorHex" to "",
            "enableAmbientParticles" to true,
            "activeCustomThemeId" to "",
            "activeThemePackId" to "",
            "appIconStyle" to AppIconStyle.DEFAULT.name,
            "defaultProtocol" to ProtocolFilter.ALL.name,
            "maintenanceMode" to false,
            "maintenanceMessage" to "Ведутся плановые технические работы. Подключение временно недоступно.",
            "otaVersion" to 0,
            "otaMinVersion" to 0,
            "otaVersionName" to "1.0.0",
            "otaNotes" to "",
            "otaMandatory" to false,
            "otaForceRestart" to true,
            "otaDownloadUrl" to "",
            "updatedBy" to email,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun upsertServerAdmin(
    existingId: String?,
    name: String,
    region: String,
    protocol: VpnProtocol,
    clientSource: ClientSource,
    host: String,
    port: Int,
    rawUri: String,
    pingMs: Int,
    speedBps: Long = -1L,
    active: Boolean,
    notes: String?,
  ): Result<String> {
    val colRef = db.collection("servers")
    val docRef = if (existingId.isNullOrBlank()) colRef.document() else colRef.document(existingId)
    val path = docRef.path
    return try {
      val actor = requireUserEmail().take(160)
      val cleanName = name.trim().take(80)
      val cleanRegion = region.trim().take(64)
      val cleanHost = host.trim().take(253)
      val cleanUri = rawUri.trim().take(2048)
      val cleanNotes = notes?.trim()?.take(300)?.ifBlank { null }

      require(cleanName.isNotEmpty()) { "Название сервера обязательно" }
      require(cleanRegion.isNotEmpty()) { "Регион обязателен" }
      require(cleanHost.isNotEmpty()) { "Хост обязателен" }
      require(port in 1..65535) { "Порт должен быть от 1 до 65535" }
      require(cleanUri.length >= 5) { "Ключ конфигурации слишком короткий" }

      if (existingId.isNullOrBlank()) {
        val payload =
          mapOf(
            "name" to cleanName,
            "region" to cleanRegion,
            "protocol" to protocol.name,
            "clientSource" to clientSource.name,
            "host" to cleanHost,
            "port" to port,
            "rawUri" to cleanUri,
            "pingMs" to pingMs.coerceIn(-1, 10000),
            "speedBps" to speedBps.coerceAtLeast(-1L),
            "active" to active,
            "notes" to cleanNotes,
            "updatedBy" to actor,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        docRef.set(payload).await()
      } else {
        val updateMap =
          mutableMapOf<String, Any>(
            "name" to cleanName,
            "region" to cleanRegion,
            "protocol" to protocol.name,
            "clientSource" to clientSource.name,
            "host" to cleanHost,
            "port" to port,
            "rawUri" to cleanUri,
            "pingMs" to pingMs.coerceIn(-1, 10000),
            "speedBps" to speedBps.coerceAtLeast(-1L),
            "active" to active,
            "updatedBy" to actor,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (cleanNotes != null) {
          updateMap["notes"] = cleanNotes
        }
        docRef.update(updateMap).await()
      }
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun updateServerPingAdmin(serverId: String, pingMs: Int, speedBps: Long? = null): Result<Unit> {
    val path = "servers/$serverId"
    return try {
      val actor = requireUserEmail().take(160)
      val updates =
        mutableMapOf<String, Any>(
          "pingMs" to pingMs.coerceIn(-1, 10000),
          "updatedBy" to actor,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (speedBps != null) {
        updates["speedBps"] = speedBps.coerceAtLeast(-1L)
      }
      db.collection("servers")
        .document(serverId)
        .update(updates)
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteServerAdmin(serverId: String): Result<Unit> {
    val path = "servers/$serverId"
    return try {
      require(serverId.isNotBlank())
      db.collection("servers").document(serverId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun updateAppConfigAdmin(
    themePreset: ThemePreset,
    accentHex: String,
    secondaryHex: String = "#4CC9FF",
    buttonStyle: ButtonStylePreset = ButtonStylePreset.ROUNDED,
    cardCornerDp: Int = 20,
    customBgHex: String = "",
    customSurfaceHex: String = "",
    customButtonHex: String = "",
    glowEnabled: Boolean = true,
    glowStyle: GlowEffectStyle = GlowEffectStyle.SOFT_AMBIENT,
    glowIntensity: Double = 0.65,
    glowColorHex: String = "",
    enableAmbientParticles: Boolean = true,
    activeCustomThemeId: String = "",
    activeThemePackId: String = "",
    appIconStyle: AppIconStyle = AppIconStyle.DEFAULT,
    defaultProtocol: ProtocolFilter,
    maintenanceMode: Boolean,
    maintenanceMessage: String,
    dnsServer: String = "8.8.8.8",
    tunMtu: Int = 1400,
    bypassLan: Boolean = true,
    blockIpv6: Boolean = true,
    allowUserPing: Boolean = true,
  ): Result<Unit> {
    val path = "app_config/global"
    return try {
      val actor = requireUserEmail().take(160)
      val docRef = db.collection("app_config").document("global")
      val existing = docRef.get().await()
      val cleanHex = accentHex.trim().take(9).ifBlank { "#38BDF8" }
      val cleanSecondaryHex = secondaryHex.trim().take(9)
      val cleanBgHex = customBgHex.trim().take(9)
      val cleanSurfaceHex = customSurfaceHex.trim().take(9)
      val cleanButtonHex = customButtonHex.trim().take(9)
      val cleanGlowHex = glowColorHex.trim().take(9)
      val clampedGlow = glowIntensity.coerceIn(0.0, 1.0)
      val clampedCorner = cardCornerDp.coerceIn(8, 28)
      val cleanActiveThemeId = activeCustomThemeId.trim().take(128)
      val cleanActivePackId = activeThemePackId.trim().take(128)
      val cleanMsg = maintenanceMessage.trim().take(300)
      val cleanDns = dnsServer.trim().take(64).ifBlank { "8.8.8.8" }
      val clampedMtu = tunMtu.coerceIn(1280, 1500)
      if (!existing.exists()) {
        docRef.set(
          mapOf(
            "themePreset" to themePreset.name,
            "accentHex" to cleanHex,
            "secondaryHex" to cleanSecondaryHex,
            "buttonStyle" to buttonStyle.name,
            "cardCornerDp" to clampedCorner,
            "customBgHex" to cleanBgHex,
            "customSurfaceHex" to cleanSurfaceHex,
            "customButtonHex" to cleanButtonHex,
            "glowEnabled" to glowEnabled,
            "glowStyle" to glowStyle.name,
            "glowIntensity" to clampedGlow,
            "glowColorHex" to cleanGlowHex,
            "enableAmbientParticles" to enableAmbientParticles,
            "activeCustomThemeId" to cleanActiveThemeId,
            "activeThemePackId" to cleanActivePackId,
            "appIconStyle" to appIconStyle.name,
            "defaultProtocol" to defaultProtocol.name,
            "maintenanceMode" to maintenanceMode,
            "maintenanceMessage" to cleanMsg,
            "dnsServer" to cleanDns,
            "tunMtu" to clampedMtu,
            "bypassLan" to bypassLan,
            "blockIpv6" to blockIpv6,
            "allowUserPing" to allowUserPing,
            "otaVersion" to 0,
            "otaMinVersion" to 0,
            "otaVersionName" to "1.0.0",
            "otaNotes" to "",
            "otaMandatory" to false,
            "otaForceRestart" to true,
            "otaDownloadUrl" to "",
            "updatedBy" to actor,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        docRef.update(
          mapOf(
            "themePreset" to themePreset.name,
            "accentHex" to cleanHex,
            "secondaryHex" to cleanSecondaryHex,
            "buttonStyle" to buttonStyle.name,
            "cardCornerDp" to clampedCorner,
            "customBgHex" to cleanBgHex,
            "customSurfaceHex" to cleanSurfaceHex,
            "customButtonHex" to cleanButtonHex,
            "glowEnabled" to glowEnabled,
            "glowStyle" to glowStyle.name,
            "glowIntensity" to clampedGlow,
            "glowColorHex" to cleanGlowHex,
            "enableAmbientParticles" to enableAmbientParticles,
            "activeCustomThemeId" to cleanActiveThemeId,
            "activeThemePackId" to cleanActivePackId,
            "appIconStyle" to appIconStyle.name,
            "defaultProtocol" to defaultProtocol.name,
            "maintenanceMode" to maintenanceMode,
            "maintenanceMessage" to cleanMsg,
            "dnsServer" to cleanDns,
            "tunMtu" to clampedMtu,
            "bypassLan" to bypassLan,
            "blockIpv6" to blockIpv6,
            "allowUserPing" to allowUserPing,
            "updatedBy" to actor,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun upsertCustomThemeAdmin(theme: CustomTheme): Result<String> {
    val colRef = db.collection("custom_themes")
    val docRef = if (theme.id.isBlank()) colRef.document() else colRef.document(theme.id.trim())
    val path = docRef.path
    return try {
      val actor = requireUserEmail().take(160)
      val cleanName = theme.name.trim().take(60)
      require(cleanName.isNotEmpty()) { "Укажите название темы" }
      val cleanPrimary = theme.primaryHex.trim().take(9).ifBlank { "#38BDF8" }
      val cleanSecondary = theme.secondaryHex.trim().take(9)
      val cleanButton = theme.buttonHex.trim().take(9)
      val cleanBg = theme.backgroundHex.trim().take(9)
      val cleanSurface = theme.surfaceHex.trim().take(9)
      val cleanGlowHex = theme.glowColorHex.trim().take(9)
      val clampedCorner = theme.cardCornerDp.coerceIn(8, 28)
      val clampedGlow = theme.glowIntensity.coerceIn(0.0, 1.0)

      if (theme.id.isBlank()) {
        val payload =
          mapOf(
            "name" to cleanName,
            "basePreset" to theme.basePresetEnum.name,
            "buttonStyle" to theme.buttonStyleEnum.name,
            "cardCornerDp" to clampedCorner,
            "primaryHex" to cleanPrimary,
            "secondaryHex" to cleanSecondary,
            "buttonHex" to cleanButton,
            "backgroundHex" to cleanBg,
            "surfaceHex" to cleanSurface,
            "glowEnabled" to theme.glowEnabled,
            "glowStyle" to theme.glowStyleEnum.name,
            "glowIntensity" to clampedGlow,
            "glowColorHex" to cleanGlowHex,
            "enableAmbientParticles" to theme.enableAmbientParticles,
            "createdBy" to actor,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        docRef.set(payload).await()
      } else {
        val updates =
          mapOf(
            "name" to cleanName,
            "basePreset" to theme.basePresetEnum.name,
            "buttonStyle" to theme.buttonStyleEnum.name,
            "cardCornerDp" to clampedCorner,
            "primaryHex" to cleanPrimary,
            "secondaryHex" to cleanSecondary,
            "buttonHex" to cleanButton,
            "backgroundHex" to cleanBg,
            "surfaceHex" to cleanSurface,
            "glowEnabled" to theme.glowEnabled,
            "glowStyle" to theme.glowStyleEnum.name,
            "glowIntensity" to clampedGlow,
            "glowColorHex" to cleanGlowHex,
            "enableAmbientParticles" to theme.enableAmbientParticles,
            "createdBy" to theme.createdBy.take(160).ifBlank { actor },
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        docRef.update(updates).await()
      }
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteCustomThemeAdmin(themeId: String): Result<Unit> {
    val cleanId = themeId.trim()
    val path = "custom_themes/$cleanId"
    return try {
      require(cleanId.isNotBlank())
      db.collection("custom_themes").document(cleanId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun upsertThemePackAdmin(pack: SavedThemePack): Result<String> {
    val colRef = db.collection("theme_packs")
    val docRef = if (pack.id.isBlank()) colRef.document() else colRef.document(pack.id.trim())
    val path = docRef.path
    return try {
      val actor = requireUserEmail().take(160)
      val cleanTitle = pack.title.trim().take(80)
      require(cleanTitle.isNotEmpty()) { "Укажите название темы" }
      val cleanPrompt = pack.queryPrompt.trim().take(200)
      val cleanBase64 = pack.bgImageBase64.take(650000)
      val cleanAccent = pack.accentHex.trim().take(9).ifBlank { "#38BDF8" }
      val cleanSecondary = pack.secondaryHex.trim().take(9)
      val cleanMusicTitle = pack.musicTitle.trim().take(100)

      if (pack.id.isBlank()) {
        docRef.set(
          mapOf(
            "title" to cleanTitle,
            "queryPrompt" to cleanPrompt,
            "bgImageBase64" to cleanBase64,
            "accentHex" to cleanAccent,
            "secondaryHex" to cleanSecondary,
            "basePreset" to pack.basePresetEnum.name,
            "buttonStyle" to pack.buttonStyleEnum.name,
            "iconStyle" to pack.iconStyleEnum.name,
            "musicMode" to pack.musicModeEnum.name,
            "musicTitle" to cleanMusicTitle,
            "createdBy" to actor,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        docRef.update(
          mapOf(
            "title" to cleanTitle,
            "queryPrompt" to cleanPrompt,
            "bgImageBase64" to cleanBase64,
            "accentHex" to cleanAccent,
            "secondaryHex" to cleanSecondary,
            "basePreset" to pack.basePresetEnum.name,
            "buttonStyle" to pack.buttonStyleEnum.name,
            "iconStyle" to pack.iconStyleEnum.name,
            "musicMode" to pack.musicModeEnum.name,
            "musicTitle" to cleanMusicTitle,
            "createdBy" to pack.createdBy.take(160).ifBlank { actor },
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteThemePackAdmin(packId: String): Result<Unit> {
    val cleanId = packId.trim()
    val path = "theme_packs/$cleanId"
    return try {
      require(cleanId.isNotBlank())
      db.collection("theme_packs").document(cleanId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun publishOtaReleaseAdmin(
    otaVersion: Int,
    otaMinVersion: Int = 0,
    otaVersionName: String,
    otaNotes: String,
    otaMandatory: Boolean,
    otaForceRestart: Boolean,
    otaDownloadUrl: String,
  ): Result<Unit> {
    val path = "app_config/global"
    return try {
      val actor = requireUserEmail().take(160)
      val cleanVersionName = otaVersionName.trim().take(60)
      require(cleanVersionName.isNotEmpty()) { "Укажите название версии OTA" }
      val cleanNotes = otaNotes.trim().take(500)
      val cleanUrl = otaDownloadUrl.trim().take(500)
      val docRef = db.collection("app_config").document("global")
      val existing = docRef.get().await()
      if (!existing.exists()) {
        ensureGlobalConfigExistsForAdmin()
      }
      docRef.update(
        mapOf(
          "otaVersion" to otaVersion.coerceAtLeast(1),
          "otaMinVersion" to otaMinVersion.coerceIn(0, 100000),
          "otaVersionName" to cleanVersionName,
          "otaNotes" to cleanNotes,
          "otaMandatory" to otaMandatory,
          "otaForceRestart" to otaForceRestart,
          "otaDownloadUrl" to cleanUrl,
          "updatedBy" to actor,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun sendBroadcastAdmin(
    title: String,
    message: String,
    priority: BroadcastPriority,
  ): Result<String> {
    val docRef = db.collection("broadcasts").document()
    val path = docRef.path
    return try {
      val actor = requireUserEmail().take(160)
      val cleanTitle = title.trim().take(100)
      val cleanMsg = message.trim().take(500)
      require(cleanTitle.isNotEmpty()) { "Заголовок рассылки обязателен" }
      require(cleanMsg.isNotEmpty()) { "Текст рассылки обязателен" }

      docRef.set(
        mapOf(
          "title" to cleanTitle,
          "message" to cleanMsg,
          "priority" to priority.name,
          "active" to true,
          "senderEmail" to actor,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun toggleBroadcastActiveAdmin(broadcastId: String, active: Boolean): Result<Unit> {
    val path = "broadcasts/$broadcastId"
    return try {
      db.collection("broadcasts").document(broadcastId).update("active", active).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteBroadcastAdmin(broadcastId: String): Result<Unit> {
    val path = "broadcasts/$broadcastId"
    return try {
      db.collection("broadcasts").document(broadcastId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun addAdminByUid(targetUid: String, targetEmail: String): Result<Unit> {
    val cleanUid = targetUid.trim()
    val path = "admins/$cleanUid"
    return try {
      val actor = requireUserEmail().take(160)
      require(cleanUid.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "Некорректный UID" }
      val cleanEmail = targetEmail.trim().take(160)
      require(cleanEmail.length >= 3) { "Некорректный email" }
      db.collection("admins")
        .document(cleanUid)
        .set(
          mapOf(
            "uid" to cleanUid,
            "email" to cleanEmail,
            "addedBy" to actor,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun revokeAdminByUid(targetUid: String): Result<Unit> {
    val cleanUid = targetUid.trim()
    val path = "admins/$cleanUid"
    return try {
      require(cleanUid.isNotBlank())
      db.collection("admins").document(cleanUid).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun setUserBlockedAdmin(targetUserId: String, blocked: Boolean, reason: String): Result<Unit> {
    val path = "users/$targetUserId"
    return try {
      db.collection("users")
        .document(targetUserId)
        .update(
          mapOf(
            "blocked" to blocked,
            "blockReason" to if (blocked) reason.trim().take(200) else "",
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun setUserTrafficLimitAdmin(targetUserId: String, limitMb: Long): Result<Unit> {
    val path = "users/$targetUserId"
    return try {
      db.collection("users")
        .document(targetUserId)
        .update(
          mapOf(
            "trafficLimitMb" to limitMb.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun resetUserTrafficAdmin(targetUserId: String): Result<Unit> {
    val path = "users/$targetUserId"
    return try {
      db.collection("users")
        .document(targetUserId)
        .update(
          mapOf(
            "totalBytesRx" to 0L,
            "totalBytesTx" to 0L,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun terminateSessionAdmin(sessionId: String): Result<Unit> {
    val path = "active_sessions/$sessionId"
    return try {
      db.collection("active_sessions")
        .document(sessionId)
        .update(
          mapOf(
            "status" to "DISCONNECTED",
            "rxBytesPerSec" to 0L,
            "txBytesPerSec" to 0L,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteSessionAdmin(sessionId: String): Result<Unit> {
    val path = "active_sessions/$sessionId"
    return try {
      db.collection("active_sessions").document(sessionId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun recordAuditLog(action: String, target: String, details: String): Result<Unit> {
    val docRef = db.collection("audit_logs").document()
    val path = docRef.path
    return try {
      val uid = requireUserId()
      val email = requireUserEmail().take(160)
      docRef.set(
        mapOf(
          "actorUid" to uid,
          "actorEmail" to email,
          "action" to action.trim().take(64).ifBlank { "ACTION" },
          "target" to target.trim().take(128).ifBlank { "system" },
          "details" to details.trim().take(500),
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun createActiveSession(
    sessionId: String,
    server: VpnServer,
    status: String,
  ): Result<Unit> {
    val path = "active_sessions/$sessionId"
    return try {
      val uid = requireUserId()
      val email = requireUserEmail().take(160)
      db.collection("active_sessions")
        .document(sessionId)
        .set(
          mapOf(
            "userId" to uid,
            "userEmail" to email,
            "serverId" to server.id.take(128).ifBlank { "local" },
            "serverName" to server.name.take(80).ifBlank { "Server" },
            "protocol" to server.protocolEnum.name,
            "status" to status,
            "rxBytesPerSec" to 0L,
            "txBytesPerSec" to 0L,
            "sessionBytesRx" to 0L,
            "sessionBytesTx" to 0L,
            "startedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateActiveSessionTelemetry(
    sessionId: String,
    status: String,
    rxBytesPerSec: Long,
    txBytesPerSec: Long,
    sessionBytesRx: Long,
    sessionBytesTx: Long,
  ): Result<Unit> {
    val path = "active_sessions/$sessionId"
    return try {
      requireUserId()
      db.collection("active_sessions")
        .document(sessionId)
        .update(
          mapOf(
            "status" to status,
            "rxBytesPerSec" to rxBytesPerSec.coerceAtLeast(0L),
            "txBytesPerSec" to txBytesPerSec.coerceAtLeast(0L),
            "sessionBytesRx" to sessionBytesRx.coerceAtLeast(0L),
            "sessionBytesTx" to sessionBytesTx.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun incrementUserTrafficTotals(
    deltaRx: Long,
    deltaTx: Long,
    serverName: String,
  ): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val path = "users/$uid"
    return try {
      db.collection("users")
        .document(uid)
        .update(
          mapOf(
            "totalBytesRx" to FieldValue.increment(deltaRx.coerceAtLeast(0L)),
            "totalBytesTx" to FieldValue.increment(deltaTx.coerceAtLeast(0L)),
            "lastConnectedServer" to serverName.take(100),
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  companion object {
    const val BOOTSTRAP_ADMIN_EMAIL = "nuralisalimov03@gmail.com"
  }
}
