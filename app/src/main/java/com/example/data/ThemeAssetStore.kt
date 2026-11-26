package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Local storage & compression helper for Theme Studio backgrounds and custom theme music.
 * - Compresses wallpapers to portrait JPEG <= ~280 KB base64 so Firestore theme packs stay tiny.
 * - Persists user-selected custom audio tracks in app filesDir without needing broad media permissions.
 */
object ThemeAssetStore {
  private const val MAX_DIMENSION_PX = 1080
  private const val TARGET_MAX_BYTES = 280 * 1024
  private const val DIR_NAME = "theme_studio_assets"

  private fun assetsDir(context: Context): File {
    val dir = File(context.applicationContext.filesDir, DIR_NAME)
    if (!dir.exists()) dir.mkdirs()
    return dir
  }

  private fun sanitizeKey(id: String): String =
    id.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "default" }

  fun customAudioFile(context: Context, packId: String): File =
    File(assetsDir(context), "audio_${sanitizeKey(packId)}.bin")

  fun hasCustomAudio(context: Context, packId: String): Boolean {
    val file = customAudioFile(context, packId)
    return file.exists() && file.length() > 128L
  }

  fun deletePackAssets(context: Context, packId: String) {
    runCatching { customAudioFile(context, packId).delete() }
    runCatching { File(assetsDir(context), "bg_${sanitizeKey(packId)}.jpg").delete() }
  }

  suspend fun copyCustomAudioUri(
    context: Context,
    packId: String,
    uri: Uri,
  ): Result<Pair<String, String>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resolver = context.applicationContext.contentResolver
        val displayName = resolveDisplayName(context, uri) ?: "Свой трек"
        val outFile = customAudioFile(context, packId)
        resolver.openInputStream(uri)?.use { input ->
          FileOutputStream(outFile).use { output ->
            input.copyTo(output, bufferSize = 16 * 1024)
          }
        } ?: error("Не удалось прочитать выбранный аудиофайл")
        require(outFile.length() > 128L) { "Выбранный аудиофайл пуст" }
        outFile.absolutePath to displayName.take(80)
      }
    }

  suspend fun decodeImageFromUri(context: Context, uri: Uri): Result<Bitmap> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resolver = context.applicationContext.contentResolver
        val rawBytes =
          resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Не удалось загрузить выбранное изображение")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val maxSide = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (maxSide / sampleSize > MAX_DIMENSION_PX * 2) {
          sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded =
          BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            ?: error("Неподдерживаемый формат изображения")
        scaleDownIfNeeded(decoded)
      }
    }

  suspend fun encodeWallpaperToBase64(bitmap: Bitmap): String =
    withContext(Dispatchers.Default) {
      val scaled = scaleDownIfNeeded(bitmap)
      var quality = 86
      var bytes: ByteArray
      do {
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        bytes = baos.toByteArray()
        quality -= 8
      } while (bytes.size > TARGET_MAX_BYTES && quality >= 46)
      Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

  fun decodeBase64Bitmap(base64: String): Bitmap? {
    if (base64.isBlank()) return null
    return runCatching {
      val raw = Base64.decode(base64, Base64.DEFAULT)
      BitmapFactory.decodeByteArray(raw, 0, raw.size)
    }.getOrNull()
  }

  suspend fun saveWallpaperToGallery(
    context: Context,
    bitmap: Bitmap,
    titleHint: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val safeTitle =
          titleHint.trim()
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .take(36)
            .ifBlank { "theme" }
        val fileName = "NetConnect_${safeTitle}_${System.currentTimeMillis()}.jpg"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val values =
            ContentValues().apply {
              put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
              put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
              put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NetConnect")
              put(MediaStore.Images.Media.IS_PENDING, 1)
            }
          val resolver = context.applicationContext.contentResolver
          val uri =
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
              ?: error("Не удалось создать файл в Галерее")
          resolver.openOutputStream(uri)?.use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)) { "Ошибка сжатия JPEG" }
          } ?: error("Не удалось записать изображение")
          values.clear()
          values.put(MediaStore.Images.Media.IS_PENDING, 0)
          resolver.update(uri, values, null, null)
          "Сохранено в Галерею (Pictures/NetConnect/$fileName)"
        } else {
          val picDir =
            context.applicationContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
              ?: assetsDir(context)
          if (!picDir.exists()) picDir.mkdirs()
          val outFile = File(picDir, fileName)
          FileOutputStream(outFile).use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)) { "Ошибка сжатия JPEG" }
          }
          "Сохранено в ${outFile.absolutePath}"
        }
      }
    }

  private fun scaleDownIfNeeded(src: Bitmap): Bitmap {
    val w = src.width
    val h = src.height
    val longest = max(w, h)
    if (longest <= MAX_DIMENSION_PX) return src
    val ratio = MAX_DIMENSION_PX.toFloat() / longest.toFloat()
    val newW = max(1, (w * ratio).toInt())
    val newH = max(1, (h * ratio).toInt())
    return Bitmap.createScaledBitmap(src, min(w, newW), min(h, newH), true)
  }

  private fun resolveDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) cursor.getString(idx) else null
        } else null
      }
    }.getOrNull()
  }
}
