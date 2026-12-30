package com.example

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.prefs.SettingsRepository
import com.example.ui.theme.ChronoLockTheme
import com.example.ui.theme.ClockNumberStyle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date

class LockShieldActivity : ComponentActivity() {

    private var blockedAppNameState by mutableStateOf("Instagram")
    private var blockedPkgState by mutableStateOf("")
    private var isPreviewState by mutableStateOf(false)

    private fun updateFromIntent(intent: Intent?) {
        if (intent == null) return
        blockedAppNameState = intent.getStringExtra(EXTRA_BLOCKED_APP_NAME) ?: "Instagram"
        blockedPkgState = intent.getStringExtra(EXTRA_BLOCKED_PKG).orEmpty()
        isPreviewState = intent.getBooleanExtra(EXTRA_IS_PREVIEW, false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        updateFromIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        updateFromIntent(intent)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isPreviewState) finish() else returnToChronoLock()
            }
        })

        val app = application as ChronoLockApp
        setContent {
            val scope = rememberCoroutineScope()
            val timerState by app.container.timerEngine.state.collectAsStateWithLifecycle()
            val settings by app.container.settingsRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.prefs.UserSettings()
            )
            val activeTemplate = com.example.ui.theme.DesignTemplate.fromId(settings.designTemplateId)
            SideEffect {
                val style = if (settings.darkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            val blockedAppName = blockedAppNameState
            val blockedPkg = blockedPkgState
            val isPreview = isPreviewState

            val hasActiveCountdown = timerState.targetEndEpochMs > 0L
            val locale = LocalLocale.current.platformLocale
            val unlockFormatter = remember(locale) { SimpleDateFormat("h:mm a", locale) }
            val friendlyUnlock = when {
                hasActiveCountdown -> remember(unlockFormatter, timerState.targetEndEpochMs) {
                    unlockFormatter.format(Date(timerState.targetEndEpochMs))
                }
                isPreview -> "2:25 PM"
                else -> "Tomorrow"
            }

            ChronoLockTheme(
                template = activeTemplate,
                darkTheme = settings.darkTheme,
            ) {
                LockShieldContent(
                    blockedAppName = blockedAppName,
                    isPreview = isPreview,
                    remainingTime = when {
                        hasActiveCountdown -> timerState.formattedRemaining
                        isPreview -> "24:12"
                        else -> "Limit Reached"
                    },
                    unlockTime = friendlyUnlock,
                    sessionLabel = if (hasActiveCountdown || isPreview) "Focus Lock" else "Daily App Cap",
                    totalFineRs = settings.totalFineRs,
                    passFineAmountRs = SettingsRepository.FINE_APP_PASS_RS,
                    rewardPassesAvailable = settings.rewardPassesAvailable,
                    blockedAttempts = if (isPreview && timerState.blockedAttemptsThisSession == 0) 2
                    else timerState.blockedAttemptsThisSession,
                    onContinueStudy = {
                        if (isPreview) finish() else returnToChronoLock()
                    },
                    onUseFreePass = {
                        if (isPreview) {
                            Toast.makeText(
                                this@LockShieldActivity,
                                "Preview only · no pass used",
                                Toast.LENGTH_SHORT,
                            ).show()
                            finish()
                            return@LockShieldContent
                        }
                        scope.launch {
                            val consumed = app.container.settingsRepository.consumeRewardPass()
                            if (!consumed) {
                                Toast.makeText(
                                    this@LockShieldActivity,
                                    "No free passes left",
                                    Toast.LENGTH_SHORT,
                                ).show()
                                return@launch
                            }
                            if (blockedPkg.isNotBlank()) {
                                app.container.bridge.grantTemporaryUnlock(
                                    blockedPkg,
                                    SettingsRepository.TEMP_UNLOCK_DURATION_MS,
                                )
                            }
                            Toast.makeText(
                                this@LockShieldActivity,
                                "Free pass used · $blockedAppName open for 5 min",
                                Toast.LENGTH_SHORT,
                            ).show()
                            launchUnlockedTarget(blockedPkg)
                            finish()
                        }
                    },
                    onPayFineToOpen = {
                        if (isPreview) {
                            Toast.makeText(
                                this@LockShieldActivity,
                                "Preview only · no fine added",
                                Toast.LENGTH_SHORT,
                            ).show()
                            finish()
                            return@LockShieldContent
                        }
                        scope.launch {
                            val added = app.container.settingsRepository.addAppPassFine()
                            if (blockedPkg.isNotBlank()) {
                                app.container.bridge.grantTemporaryUnlock(
                                    blockedPkg,
                                    SettingsRepository.TEMP_UNLOCK_DURATION_MS,
                                )
                            }
                            Toast.makeText(
                                this@LockShieldActivity,
                                "₹$added fine added · $blockedAppName open for 5 min",
                                Toast.LENGTH_SHORT,
                            ).show()
                            launchUnlockedTarget(blockedPkg)
                            finish()
                        }
                    },
                )
            }
        }
    }

    private fun launchUnlockedTarget(blockedPkg: String) {
        if (blockedPkg.isBlank()) return
        val realPkg = if (blockedPkg == com.example.data.model.YOUTUBE_SHORTS_UNLOCK_KEY) {
            com.example.data.model.YOUTUBE_PACKAGE
        } else {
            blockedPkg
        }
        val launchIntent = packageManager.getLaunchIntentForPackage(realPkg)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { startActivity(launchIntent) }
        }
    }

    private fun returnToChronoLock() {
        com.example.service.LockShieldLauncher.markReturningToChronoLock()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val launched = com.example.service.FocusAccessibilityService.startActivityFromService(intent)
        if (!launched) {
            runCatching { startActivity(intent) }
        }
        finish()
    }

    companion object {
        const val EXTRA_BLOCKED_APP_NAME = "extra_blocked_app_name"
        const val EXTRA_BLOCKED_PKG = "extra_blocked_pkg"
        const val EXTRA_IS_PREVIEW = "extra_is_preview"
    }
}

@Composable
internal fun LockShieldContent(
    blockedAppName: String,
    isPreview: Boolean,
    remainingTime: String,
    unlockTime: String,
    sessionLabel: String,
    totalFineRs: Int,
    passFineAmountRs: Int,
    rewardPassesAvailable: Int,
    blockedAttempts: Int,
    onContinueStudy: () -> Unit,
    onUseFreePass: () -> Unit,
    onPayFineToOpen: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_friendly_shield)
    } else null

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        com.example.ui.components.LiveAmbientBackdrop(
            intensity = 1.25f,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .padding(horizontal = 28.dp, vertical = 24.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                ) {
                    com.example.ui.components.LivePulseDot(
                        color = MaterialTheme.colorScheme.primary,
                        isActive = true,
                        size = 6.dp,
                    )
                    Text(
                        text = if (isPreview) "Preview Mode" else stringResource(R.string.shield_badge),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            AsyncImage(
                model = R.drawable.img_friendly_shield,
                contentDescription = "Friendly focus shield illustration",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .widthIn(max = 200.dp)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(32.dp)),
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.shield_app_locked, blockedAppName),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.shield_motivation),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(vertical = 20.dp, horizontal = 20.dp),
                ) {
                    Text(
                        text = sessionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = remainingTime,
                        style = ClockNumberStyle.copy(fontSize = 46.sp),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = stringResource(R.string.shield_unlocks_at, unlockTime),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (blockedAttempts > 0) {
                        Text(
                            text = "Blocked $blockedAttempts times this session · Fine ₹$totalFineRs",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    } else {
                        Text(
                            text = "Current fine: ₹$totalFineRs",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary,
                            )
                        )
                    )
                    .clickable(onClick = onContinueStudy)
                    .testTag("shield_return_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Back to Study",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
            }

            if (rewardPassesAvailable > 0) {
                OutlinedButton(
                    onClick = onUseFreePass,
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.75f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        contentColor = MaterialTheme.colorScheme.secondary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("shield_use_free_pass_button"),
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Free Pass ($rewardPassesAvailable left) · Open 5 min",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            OutlinedButton(
                onClick = onPayFineToOpen,
                shape = CircleShape,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("shield_pay_fine_button"),
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Fine ₹$passFineAmountRs · Open for 5 min",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}
