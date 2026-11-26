package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

object ThemeAiGenerator {
  private const val TAG = "ThemeAiGenerator"

  private val imageModel: GenerativeModel by lazy {
    val config =
      generationConfig {
        responseModalities = listOf(ResponseModality.IMAGE)
        imageConfig =
          ImageConfig.builder()
            .setAspectRatio(AspectRatio.PORTRAIT_9x16)
            .setImageSize(ImageSize.SIZE_1K)
            .build()
      }
    Firebase.ai.generativeModel(
      modelName = "gemini-nano-banana-2.1",
      generationConfig = config,
    )
  }

  suspend fun generateThemeWallpaper(query: String): Result<Bitmap> {
    val cleanQuery = query.trim().take(200)
    if (cleanQuery.isEmpty()) {
      return Result.failure(IllegalArgumentException("Введите тематику (например: Пасха, Новый год, GTA 6, Киберпанк)"))
    }

    val prompt =
      "High-craft vertical mobile app background wallpaper artwork inspired by the theme: \"$cleanQuery\". " +
        "Atmospheric cinematic lighting, rich dark-friendly depth and vignette so foreground UI cards remain legible, " +
        "no text, no words, no watermarks, no UI buttons, ultra-detailed modern digital art."

    return try {
      val bitmap =
        withTimeout(60_000L) {
          val response = imageModel.generateContent(prompt)
          val imagePart =
            response.candidates
              .firstOrNull()
              ?.content
              ?.parts
              ?.filterIsInstance<ImagePart>()
              ?.firstOrNull()
          imagePart?.image
        }
      if (bitmap != null) {
        Result.success(bitmap)
      } else {
        Result.failure(IllegalStateException("Модель не вернула изображение для темы «$cleanQuery»."))
      }
    } catch (e: TimeoutCancellationException) {
      Log.w(TAG, "Image generation timed out for query=$cleanQuery", e)
      Result.failure(IllegalStateException("Генерация фона превысила 60 секунд. Повторите запрос."))
    } catch (e: QuotaExceededException) {
      Log.w(TAG, "Quota exceeded for image generation", e)
      Result.failure(IllegalStateException("Превышена квота генерации изображений. Попробуйте позже."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Image generation failed for query=$cleanQuery", e)
      Result.failure(IllegalStateException(e.localizedMessage ?: "Ошибка генерации фоновой картинки."))
    }
  }
}
