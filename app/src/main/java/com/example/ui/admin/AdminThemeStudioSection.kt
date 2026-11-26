package com.example.ui.admin

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.Ps5SoundEngine
import com.example.data.ThemeAssetStore
import com.example.model.AppIconStyle
import com.example.model.ButtonStylePreset
import com.example.model.SavedThemePack
import com.example.model.ThemeMusicMode
import com.example.model.ThemePreset
import com.example.model.UiState
import com.example.ui.ThemeWallpaperGenState
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val quickThemeQueries =
  listOf(
    "Пасха",
    "Новый год",
    "GTA 6",
    "Игры Киберпанк",
    "Minecraft",
    "Космос",
    "Хэллоуин",
  )

private fun iconDrawableFor(style: AppIconStyle): Int =
  when (style) {
    AppIconStyle.DEFAULT -> R.drawable.brand_logo
    AppIconStyle.GTA_6 -> R.drawable.ic_style_gta6
    AppIconStyle.NEW_YEAR -> R.drawable.ic_style_newyear
    AppIconStyle.EASTER -> R.drawable.ic_style_easter
    AppIconStyle.GAMING -> R.drawable.ic_style_gaming
  }

@Composable
fun AdminThemeStudioSection(
  selectedIconStyle: AppIconStyle,
  activeThemePackId: String,
  selectedBasePreset: ThemePreset,
  selectedButtonStyle: ButtonStylePreset,
  accentHex: String,
  secondaryHex: String,
  themePacksState: UiState<List<SavedThemePack>>,
  wallpaperGenState: ThemeWallpaperGenState,
  isBusy: Boolean,
  onSelectIconStyle: (AppIconStyle) -> Unit,
  onApplyIconStyleNow: (AppIconStyle) -> Unit,
  onGenerateAiWallpaper: (String) -> Unit,
  onPickCustomWallpaper: (Uri, String) -> Unit,
  onClearWallpaperDraft: () -> Unit,
  onSaveDraftPack: (
    title: String,
    iconStyle: AppIconStyle,
    musicMode: ThemeMusicMode,
    pendingAudioUri: Uri?,
    pendingAudioTitle: String,
    applyImmediately: Boolean,
  ) -> Unit,
  onApplyThemePack: (SavedThemePack) -> Unit,
  onClearActiveThemePack: () -> Unit,
  onAttachCustomMusicToPack: (SavedThemePack, Uri) -> Unit,
  onChangePackMusicMode: (SavedThemePack, ThemeMusicMode) -> Unit,
  onDeleteThemePack: (SavedThemePack) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var themeQuery by remember { mutableStateOf("Новый год") }
  var draftTitle by remember(wallpaperGenState) {
    mutableStateOf(
      when (wallpaperGenState) {
        is ThemeWallpaperGenState.Ready -> wallpaperGenState.query
        else -> ""
      }
    )
  }
  var draftMusicMode by remember { mutableStateOf(ThemeMusicMode.NONE) }
  var pendingAudioUri by remember { mutableStateOf<Uri?>(null) }
  var pendingAudioTitle by remember { mutableStateOf("") }
  var packWaitingForAudio by remember { mutableStateOf<SavedThemePack?>(null) }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onPickCustomWallpaper(uri, themeQuery)
      }
    }

  val draftAudioPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        runCatching {
          context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val title = resolveAudioDisplayName(context, uri)
        pendingAudioUri = uri
        pendingAudioTitle = title
        draftMusicMode = ThemeMusicMode.CUSTOM_FILE
      }
    }

  val existingPackAudioLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      val targetPack = packWaitingForAudio
      packWaitingForAudio = null
      if (uri != null && targetPack != null) {
        runCatching {
          context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        onAttachCustomMusicToPack(targetPack, uri)
      }
    }

  Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    // 1. Dynamic App Launcher Icon Switcher
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surfaceVariant,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth().testTag("admin_app_icon_section"),
    ) {
      Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column {
              Text("Иконка приложения", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Смена ярлыка на рабочем столе (GTA 6, Новый год, Пасха…)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          AppIconStyle.entries.forEach { iconStyle ->
            val selected = selectedIconStyle == iconStyle
            Surface(
              onClick = {
                Ps5SoundEngine.playFocusTick()
                onSelectIconStyle(iconStyle)
              },
              shape = RoundedCornerShape(16.dp),
              color =
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surface,
              border =
                BorderStroke(
                  width = if (selected) 2.dp else 1.dp,
                  color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
              modifier = Modifier.width(106.dp).testTag("app_icon_card_${iconStyle.name.lowercase()}"),
            ) {
              Column(
                modifier = Modifier.padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Image(
                  painter = painterResource(id = iconDrawableFor(iconStyle)),
                  contentDescription = iconStyle.label,
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier.size(56.dp)
                      .clip(RoundedCornerShape(14.dp))
                      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                )
                Text(
                  text = iconStyle.label,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        OutlinedButton(
          enabled = !isBusy,
          onClick = {
            Ps5SoundEngine.playConfirm()
            onApplyIconStyleNow(selectedIconStyle)
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("apply_icon_now_button"),
        ) {
          Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Установить иконку «${selectedIconStyle.label}» сейчас")
        }
      }
    }

    // 2. AI Wallpaper Search / Generation + Custom Upload + Music Attachment
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surfaceVariant,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
      modifier = Modifier.fillMaxWidth().testTag("admin_theme_studio_generator"),
    ) {
      Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Column {
            Text("Студия тем: подбор фона и музыка", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "AI подберёт фон под любой запрос (Пасха, Новый год, игры) или загрузите своё фото",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          quickThemeQueries.forEach { presetQuery ->
            FilterChip(
              selected = themeQuery.equals(presetQuery, ignoreCase = true),
              onClick = {
                Ps5SoundEngine.playFocusTick()
                themeQuery = presetQuery
              },
              label = { Text(presetQuery) },
              modifier = Modifier.testTag("theme_query_chip_${presetQuery.lowercase()}"),
            )
          }
        }

        OutlinedTextField(
          value = themeQuery,
          onValueChange = { themeQuery = it },
          label = { Text("Запрос темы (напр. Пасха, Новый год, GTA 6, Киберпанк)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("theme_query_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            enabled = !isBusy && wallpaperGenState !is ThemeWallpaperGenState.Loading && themeQuery.isNotBlank(),
            onClick = {
              Ps5SoundEngine.playConfirm()
              onGenerateAiWallpaper(themeQuery)
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("generate_ai_wallpaper_button"),
          ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Подобрать AI", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          OutlinedButton(
            enabled = !isBusy && wallpaperGenState !is ThemeWallpaperGenState.Loading,
            onClick = {
              Ps5SoundEngine.playFocusTick()
              photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("pick_custom_wallpaper_button"),
          ) {
            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Своя картинка", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }

        when (wallpaperGenState) {
          ThemeWallpaperGenState.Idle -> Unit
          is ThemeWallpaperGenState.Loading -> {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth().testTag("theme_gen_loading_card"),
            ) {
              Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                Column {
                  Text(
                    text = "Создаём фон «${wallpaperGenState.query}»…",
                    style = MaterialTheme.typography.titleSmall,
                  )
                  Text(
                    text = "Генерация Gemini обычно занимает 15–45 секунд",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
          is ThemeWallpaperGenState.Error -> {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = StatusCoral.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, StatusCoral.copy(alpha = 0.55f)),
              modifier = Modifier.fillMaxWidth().testTag("theme_gen_error_card"),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusCoral)
                Text(
                  text = wallpaperGenState.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = StatusCoral,
                  modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClearWallpaperDraft, modifier = Modifier.size(48.dp)) {
                  Icon(Icons.Rounded.Close, contentDescription = "Закрыть ошибку")
                }
              }
            }
          }
          is ThemeWallpaperGenState.Ready -> {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
              modifier = Modifier.fillMaxWidth().testTag("theme_gen_ready_card"),
            ) {
              Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text =
                      if (wallpaperGenState.isCustomUpload) "Загруженная картинка"
                      else "Готовый AI-фон: ${wallpaperGenState.query}",
                    style = MaterialTheme.typography.titleSmall,
                    color = StatusGreen,
                    modifier = Modifier.weight(1f),
                  )
                  IconButton(onClick = onClearWallpaperDraft, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Отменить черновик")
                  }
                }

                Image(
                  bitmap = wallpaperGenState.bitmap.asImageBitmap(),
                  contentDescription = "Предпросмотр фона темы",
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(210.dp)
                      .clip(RoundedCornerShape(14.dp))
                      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                )

                OutlinedTextField(
                  value = draftTitle,
                  onValueChange = { draftTitle = it },
                  label = { Text("Название темы в системе") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("draft_theme_title_input"),
                )

                OutlinedButton(
                  enabled = !isBusy,
                  onClick = {
                    Ps5SoundEngine.playConfirm()
                    scope.launch {
                      val msg =
                        ThemeAssetStore.saveWallpaperToGallery(
                          context = context,
                          bitmap = wallpaperGenState.bitmap,
                          titleHint = draftTitle.ifBlank { wallpaperGenState.query },
                        ).fold(
                          onSuccess = { it },
                          onFailure = { it.localizedMessage ?: "Не удалось сохранить фото" },
                        )
                      android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                    }
                  },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("download_theme_wallpaper_button"),
                ) {
                  Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(8.dp))
                  Text("Скачать картинку на устройство")
                }

                Text("Музыка к теме при подключении VPN", style = MaterialTheme.typography.labelLarge)
                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  FilterChip(
                    selected = draftMusicMode == ThemeMusicMode.NONE,
                    onClick = {
                      draftMusicMode = ThemeMusicMode.NONE
                      pendingAudioUri = null
                      pendingAudioTitle = ""
                    },
                    leadingIcon = { Icon(Icons.Rounded.MusicOff, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Без музыки") },
                  )
                  FilterChip(
                    selected = draftMusicMode == ThemeMusicMode.GTA6_DEFAULT,
                    onClick = {
                      draftMusicMode = ThemeMusicMode.GTA6_DEFAULT
                      pendingAudioUri = null
                      pendingAudioTitle = ""
                    },
                    leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Трек GTA VI") },
                  )
                  FilterChip(
                    selected = draftMusicMode == ThemeMusicMode.CUSTOM_FILE,
                    onClick = { draftAudioPickerLauncher.launch(arrayOf("audio/*")) },
                    leadingIcon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (pendingAudioTitle.isNotBlank()) pendingAudioTitle else "Выбрать свой трек") },
                  )
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedButton(
                    enabled = !isBusy,
                    onClick = {
                      Ps5SoundEngine.playConfirm()
                      onSaveDraftPack(
                        draftTitle,
                        selectedIconStyle,
                        draftMusicMode,
                        pendingAudioUri,
                        pendingAudioTitle,
                        false,
                      )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("save_theme_pack_only_button"),
                  ) {
                    Text("Сохранить")
                  }
                  Button(
                    enabled = !isBusy,
                    onClick = {
                      Ps5SoundEngine.playConfirm()
                      onSaveDraftPack(
                        draftTitle,
                        selectedIconStyle,
                        draftMusicMode,
                        pendingAudioUri,
                        pendingAudioTitle,
                        true,
                      )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("save_and_apply_theme_pack_button"),
                  ) {
                    Text("Сохранить и применить")
                  }
                }
              }
            }
          }
        }
      }
    }

    // 3. Saved Theme Packs Gallery in Firestore + Music Editor
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surfaceVariant,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth().testTag("admin_saved_theme_packs_section"),
    ) {
      Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Collections, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Сохранённые темы системы", style = MaterialTheme.typography.titleMedium)
          }
          if (activeThemePackId.isNotBlank()) {
            TextButton(onClick = onClearActiveThemePack) {
              Text("Сбросить фон")
            }
          }
        }

        when (themePacksState) {
          UiState.Loading -> {
            Row(
              modifier = Modifier.padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              Text("Загрузка галереи тем…", style = MaterialTheme.typography.bodySmall)
            }
          }
          is UiState.Error -> {
            Text(themePacksState.message, color = StatusCoral, style = MaterialTheme.typography.bodySmall)
          }
          is UiState.Success -> {
            val packs = themePacksState.data
            if (packs.isEmpty()) {
              Text(
                text = "Пока нет сохранённых тем. Сгенерируйте фон по запросу или загрузите своё фото выше.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                packs.forEach { pack ->
                  SavedThemePackCard(
                    pack = pack,
                    isActive = activeThemePackId == pack.id,
                    isBusy = isBusy,
                    onApply = { onApplyThemePack(pack) },
                    onPickCustomAudio = {
                      packWaitingForAudio = pack
                      existingPackAudioLauncher.launch(arrayOf("audio/*"))
                    },
                    onToggleDefaultOrMuteMusic = { nextMode ->
                      onChangePackMusicMode(pack, nextMode)
                    },
                    onDelete = { onDeleteThemePack(pack) },
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SavedThemePackCard(
  pack: SavedThemePack,
  isActive: Boolean,
  isBusy: Boolean,
  onApply: () -> Unit,
  onPickCustomAudio: () -> Unit,
  onToggleDefaultOrMuteMusic: (ThemeMusicMode) -> Unit,
  onDelete: () -> Unit,
) {
  val thumbnail by
    produceState<ImageBitmap?>(initialValue = null, key1 = pack.id, key2 = pack.bgImageBase64) {
      value =
        if (pack.bgImageBase64.isBlank()) null
        else withContext(Dispatchers.Default) { ThemeAssetStore.decodeBase64Bitmap(pack.bgImageBase64)?.asImageBitmap() }
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = if (isActive) 1.8.dp else 1.dp,
        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier = Modifier.fillMaxWidth().testTag("saved_theme_pack_${pack.id}"),
  ) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (thumbnail != null) {
          Image(
            bitmap = thumbnail!!,
            contentDescription = pack.title,
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
          )
        } else {
          Box(
            modifier =
              Modifier.size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = pack.title.ifBlank { pack.basePresetEnum.label },
              style = MaterialTheme.typography.titleSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (isActive) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = "Активна", tint = StatusGreen, modifier = Modifier.size(16.dp))
            }
          }
          Text(
            text = "Иконка: ${pack.iconStyleEnum.label}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text =
              when (pack.musicModeEnum) {
                ThemeMusicMode.NONE -> "Музыка: выкл"
                ThemeMusicMode.GTA6_DEFAULT -> "Музыка: Blood In Your Eyes — Tove Lo"
                ThemeMusicMode.CUSTOM_FILE -> "Музыка: ${pack.musicTitle.ifBlank { "Свой трек" }}"
              },
            style = MaterialTheme.typography.labelSmall,
            color = if (pack.musicModeEnum == ThemeMusicMode.NONE) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        IconButton(
          enabled = !isBusy,
          onClick = onDelete,
          modifier = Modifier.size(48.dp),
        ) {
          Icon(Icons.Rounded.Delete, contentDescription = "Удалить тему ${pack.title}", tint = StatusCoral)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Button(
          enabled = !isBusy,
          onClick = {
            Ps5SoundEngine.playConfirm()
            onApply()
          },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.height(48.dp),
        ) {
          Text(if (isActive) "Активна" else "Применить")
        }
        OutlinedButton(
          enabled = !isBusy,
          onClick = onPickCustomAudio,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.height(48.dp),
        ) {
          Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Свой трек")
        }
        FilterChip(
          selected = pack.musicModeEnum == ThemeMusicMode.GTA6_DEFAULT,
          onClick = {
            val next =
              if (pack.musicModeEnum == ThemeMusicMode.GTA6_DEFAULT) ThemeMusicMode.NONE
              else ThemeMusicMode.GTA6_DEFAULT
            onToggleDefaultOrMuteMusic(next)
          },
          label = { Text(if (pack.musicModeEnum == ThemeMusicMode.GTA6_DEFAULT) "Убрать трек" else "Трек GTA VI") },
        )
      }
    }
  }
}

private fun resolveAudioDisplayName(context: android.content.Context, uri: Uri): String {
  return runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
      if (c.moveToFirst()) {
        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0) c.getString(idx) else null
      } else null
    }
  }.getOrNull()?.take(60) ?: "Свой трек"
}
