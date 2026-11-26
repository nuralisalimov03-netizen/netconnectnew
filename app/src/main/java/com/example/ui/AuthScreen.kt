package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.AuthRepository
import com.example.ui.theme.LocalNetConnectPalette
import com.example.ui.theme.StatusGreen

@Composable
fun AuthScreen(
  onAuthSuccess: () -> Unit,
  incomingAuthLink: String? = null,
  onConsumeIncomingLink: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var infoMessage by remember { mutableStateOf<String?>(null) }

  var showEmailPanel by rememberSaveable { mutableStateOf(false) }
  var emailInput by rememberSaveable { mutableStateOf(AuthRepository.getSavedPendingEmail(context)) }
  var showLinkPasteField by rememberSaveable { mutableStateOf(false) }
  var pastedLinkInput by rememberSaveable { mutableStateOf("") }

  val palette = LocalNetConnectPalette.current

  LaunchedEffect(incomingAuthLink) {
    val link = incomingAuthLink ?: return@LaunchedEffect
    if (AuthRepository.isSignInEmailLink(link)) {
      showEmailPanel = true
      showLinkPasteField = true
      pastedLinkInput = link
      val saved = emailInput.ifBlank { AuthRepository.getSavedPendingEmail(context) }
      if (saved.isNotBlank()) {
        isLoading = true
        errorMessage = null
        AuthRepository.completeEmailLinkSignIn(
          context = context,
          emailLink = link,
          explicitEmail = saved,
          onAuthSuccess = {
            isLoading = false
            onConsumeIncomingLink()
            onAuthSuccess()
          },
          onAuthError = { msg ->
            isLoading = false
            errorMessage = msg
            onConsumeIncomingLink()
          },
          scope = scope,
        )
      } else {
        infoMessage = "Ссылка получена. Введите ваш email ниже и нажмите «Подтвердить и войти»."
        onConsumeIncomingLink()
      }
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(palette.background, palette.surface, palette.background)
          )
        )
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 28.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Spacer(modifier = Modifier.height(4.dp))

      Box(
        modifier =
          Modifier.size(132.dp)
            .drawBehind {
              drawCircle(
                brush =
                  Brush.radialGradient(
                    colors =
                      listOf(
                        palette.primaryAccent.copy(alpha = 0.28f),
                        palette.primaryAccent.copy(alpha = 0.0f),
                      )
                  ),
                radius = size.maxDimension * 0.72f,
              )
            },
        contentAlignment = Alignment.Center,
      ) {
        Image(
          painter = painterResource(id = R.drawable.brand_logo),
          contentDescription = stringResource(R.string.app_name),
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(108.dp)
              .clip(CircleShape)
              .border(1.5.dp, palette.border, CircleShape),
        )
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.displaySmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = stringResource(R.string.brand_tagline),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }

      Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
        border =
          BorderStroke(
            1.dp,
            Brush.linearGradient(
              colors =
                listOf(
                  Color.White.copy(alpha = 0.28f),
                  MaterialTheme.colorScheme.outlineVariant,
                )
            ),
          ),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "VLESS (Hiddify / Outline) & Shadowsocks",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "Облачная синхронизация серверов и телеметрия в реальном времени",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      AnimatedVisibility(
        visible = infoMessage != null,
        enter = fadeIn() + expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut() + shrinkVertically(),
      ) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = StatusGreen.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, StatusGreen.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("auth_info_banner"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.MarkEmailRead,
              contentDescription = null,
              tint = StatusGreen,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = infoMessage.orEmpty(),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      AnimatedVisibility(
        visible = errorMessage != null,
        enter = fadeIn() + expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut() + shrinkVertically(),
      ) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth().testTag("auth_error_banner"),
        ) {
          Text(
            text = errorMessage.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(14.dp),
          )
        }
      }

      // Google Sign-In button with official 4-color Google "G" icon & iOS spring bounce
      val googleInteraction = remember { MutableInteractionSource() }
      val googlePressed by googleInteraction.collectIsPressedAsState()
      val googleScale by
        animateFloatAsState(
          targetValue = if (googlePressed) 0.96f else 1f,
          animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
          label = "google_btn_scale",
        )

      Button(
        onClick = {
          errorMessage = null
          infoMessage = null
          isLoading = true
          AuthRepository.onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
              isLoading = false
              onAuthSuccess()
            },
            onAuthError = { msg ->
              isLoading = false
              errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = { isLoading = false },
          )
        },
        enabled = !isLoading,
        interactionSource = googleInteraction,
        shape = RoundedCornerShape(18.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        modifier =
          Modifier.fillMaxWidth()
            .height(54.dp)
            .scale(googleScale)
            .testTag("google_sign_in_button"),
      ) {
        if (isLoading) {
          CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            color = MaterialTheme.colorScheme.onPrimary,
            strokeWidth = 2.5.dp,
          )
          Spacer(modifier = Modifier.width(12.dp))
          Text("Авторизация…", style = MaterialTheme.typography.labelLarge)
        } else {
          Box(
            modifier =
              Modifier.size(28.dp)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center,
          ) {
            Image(
              painter = painterResource(id = R.drawable.ic_google),
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = stringResource(R.string.sign_in_google),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        HorizontalDivider(
          modifier = Modifier.weight(1f),
          color = MaterialTheme.colorScheme.outlineVariant,
        )
        Text(
          text = stringResource(R.string.auth_divider_or),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(
          modifier = Modifier.weight(1f),
          color = MaterialTheme.colorScheme.outlineVariant,
        )
      }

      OutlinedButton(
        onClick = { showEmailPanel = !showEmailPanel },
        enabled = !isLoading,
        shape = RoundedCornerShape(18.dp),
        border =
          BorderStroke(
            1.dp,
            Brush.linearGradient(
              colors =
                listOf(
                  MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                  MaterialTheme.colorScheme.outlineVariant,
                )
            ),
          ),
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("email_toggle_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.AlternateEmail,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.sign_in_email),
          style = MaterialTheme.typography.labelLarge,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
          imageVector = if (showEmailPanel) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
      }

      AnimatedVisibility(
        visible = showEmailPanel,
        enter = fadeIn() + expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut() + shrinkVertically(),
      ) {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
          border =
            BorderStroke(
              1.dp,
              Brush.linearGradient(
                colors =
                  listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    MaterialTheme.colorScheme.outlineVariant,
                  )
              ),
            ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            // Branded NetConnect email registration header with app logo
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Image(
                  painter = painterResource(id = R.drawable.brand_logo),
                  contentDescription = stringResource(R.string.app_name),
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier.size(40.dp)
                      .clip(CircleShape)
                      .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Регистрация и вход • NetConnect",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "Мы отправим письмо со ссылкой подтверждения на вашу почту",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            OutlinedTextField(
              value = emailInput,
              onValueChange = {
                emailInput = it
                errorMessage = null
              },
              label = { Text("Электронная почта") },
              placeholder = { Text("name@example.com") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
              modifier = Modifier.fillMaxWidth().testTag("email_auth_input"),
            )

            Button(
              onClick = {
                errorMessage = null
                infoMessage = null
                isLoading = true
                AuthRepository.sendEmailSignInLink(
                  context = context,
                  email = emailInput,
                  onLinkSent = { sentTo ->
                    isLoading = false
                    showLinkPasteField = true
                    infoMessage =
                      "Ссылка для входа отправлена на $sentTo. Откройте письмо на этом устройстве или вставьте ссылку ниже."
                  },
                  onAuthError = { msg ->
                    isLoading = false
                    errorMessage = msg
                  },
                  scope = scope,
                )
              },
              enabled = !isLoading && emailInput.isNotBlank(),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("send_email_link_button"),
            ) {
              Text("Отправить ссылку для входа")
            }

            TextButton(
              onClick = { showLinkPasteField = !showLinkPasteField },
              modifier = Modifier.align(Alignment.End).testTag("toggle_paste_link_button"),
            ) {
              Text(
                if (showLinkPasteField) "Скрыть поле ссылки" else "У меня уже есть ссылка из письма"
              )
            }

            AnimatedVisibility(
              visible = showLinkPasteField,
              enter = fadeIn() + expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)),
              exit = fadeOut() + shrinkVertically(),
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                  value = pastedLinkInput,
                  onValueChange = {
                    pastedLinkInput = it
                    errorMessage = null
                  },
                  label = { Text("Ссылка из письма") },
                  placeholder = { Text("https://...firebaseapp.com/__/auth/action?...") },
                  maxLines = 3,
                  modifier = Modifier.fillMaxWidth().testTag("email_link_paste_input"),
                )
                Button(
                  onClick = {
                    errorMessage = null
                    isLoading = true
                    AuthRepository.completeEmailLinkSignIn(
                      context = context,
                      emailLink = pastedLinkInput,
                      explicitEmail = emailInput,
                      onAuthSuccess = {
                        isLoading = false
                        onAuthSuccess()
                      },
                      onAuthError = { msg ->
                        isLoading = false
                        errorMessage = msg
                      },
                      scope = scope,
                    )
                  },
                  enabled = !isLoading && pastedLinkInput.isNotBlank(),
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("complete_email_link_button"),
                ) {
                  Text("Подтвердить и войти")
                }
              }
            }
          }
        }
      }
    }
  }
}
