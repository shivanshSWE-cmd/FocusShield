package com.focusshield.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import com.focusshield.app.ui.theme.FocusShieldIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.focusshield.app.ui.theme.CrimsonDim
import com.focusshield.app.ui.theme.CrimsonWarning
import com.focusshield.app.ui.theme.DarkSlate
import com.focusshield.app.ui.theme.ElectricCyan
import com.focusshield.app.ui.theme.NeonGreen
import com.focusshield.app.ui.theme.NeonGreenDim
import com.focusshield.app.ui.theme.PitchBlack
import com.focusshield.app.ui.theme.SlateBorder
import com.focusshield.app.ui.theme.TextPrimary
import com.focusshield.app.ui.theme.TextSecondary
import com.focusshield.app.ui.viewmodel.OnboardingViewModel

@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onContinueToDashboard: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val health by viewModel.healthState.collectAsState()

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshStatus()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = FocusShieldIcons.Shield,
                    contentDescription = null,
                    tint = NeonGreen,
                    modifier = Modifier.size(30.dp)
                )
                Column {
                    Text(
                        text = "Permission Health Check",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${health.readyCount} / 5 shields active for One UI 9.0",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (health.allGranted) NeonGreen else ElectricCyan
                    )
                }
            }
        }

        item {
            PermissionStatusCard(
                stepNumber = "01",
                title = "Accessibility Scroll Guard",
                description = "Detects continuous doomscrolling and blocks blacklisted apps during a 12-min lock.",
                oneUiHint = "Sideloaded APK? Open App Info > 3-dot menu > Allow restricted settings first.",
                granted = health.accessibilityEnabled,
                actionLabel = if (health.accessibilityEnabled) "Configured" else "Open Accessibility",
                secondaryLabel = if (!health.accessibilityEnabled) "App Info" else null,
                onAction = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                },
                onSecondaryAction = { openAppInfoSettings(context) }
            )
        }

        item {
            PermissionStatusCard(
                stepNumber = "02",
                title = "Display Over Other Apps",
                description = "Renders the non-dismissible pitch-black lock window over social feeds.",
                oneUiHint = null,
                granted = health.overlayGranted,
                actionLabel = if (health.overlayGranted) "Granted" else "Grant Overlay",
                onAction = {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    context.startActivity(intent)
                }
            )
        }

        item {
            PermissionStatusCard(
                stepNumber = "03",
                title = "Post Notifications",
                description = "Shows study reminder actions (Mark Done / 12-Min Lock) and live timer.",
                oneUiHint = null,
                granted = health.notificationsGranted,
                actionLabel = if (health.notificationsGranted) "Granted" else "Allow Notifications",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openAppInfoSettings(context)
                    }
                }
            )
        }

        item {
            PermissionStatusCard(
                stepNumber = "04",
                title = "Exact Study Alarms",
                description = "Fires study reminders at the exact minute via setExactAndAllowWhileIdle().",
                oneUiHint = null,
                granted = health.exactAlarmsGranted,
                actionLabel = if (health.exactAlarmsGranted) "Allowed" else "Allow Alarms",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val intent = Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    }
                }
            )
        }

        item {
            PermissionStatusCard(
                stepNumber = "05",
                title = "One UI Unrestricted Battery",
                description = "Prevents Samsung Device Care & Memory Guardian from killing the lock monitor.",
                oneUiHint = "Tap 'App Info > Battery > Unrestricted' on One UI 9.0 for maximum reliability.",
                granted = health.batteryUnrestricted,
                actionLabel = if (health.batteryUnrestricted) "Unrestricted" else "Ignore Optimization",
                secondaryLabel = "App Info",
                onAction = {
                    val intent = Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${context.packageName}")
                    )
                    context.startActivity(intent)
                },
                onSecondaryAction = { openAppInfoSettings(context) }
            )
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    viewModel.markOnboardingReviewed()
                    onContinueToDashboard()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (health.allGranted) NeonGreen else ElectricCyan,
                    contentColor = Color.Black
                )
            ) {
                Text(
                    text = if (health.allGranted) {
                        "All Shields Active — Open Dashboard"
                    } else {
                        "Continue to Dashboard"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PermissionStatusCard(
    stepNumber: String,
    title: String,
    description: String,
    oneUiHint: String?,
    granted: Boolean,
    actionLabel: String,
    secondaryLabel: String? = null,
    onAction: () -> Unit,
    onSecondaryAction: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = DarkSlate,
        border = BorderStroke(1.dp, if (granted) NeonGreenDim else SlateBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stepNumber,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (granted) NeonGreenDim else CrimsonDim
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (granted) NeonGreen else CrimsonWarning,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (granted) "READY" else "REQUIRED",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (granted) NeonGreen else CrimsonWarning
                        )
                    }
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            if (!oneUiHint.isNullOrBlank()) {
                Text(
                    text = oneUiHint,
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (granted) DarkSlate else NeonGreen,
                        contentColor = if (granted) NeonGreen else Color.Black
                    ),
                    border = if (granted) BorderStroke(1.dp, NeonGreenDim) else null
                ) {
                    Text(text = actionLabel, fontWeight = FontWeight.SemiBold)
                }

                if (secondaryLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(text = secondaryLabel, color = TextPrimary)
                    }
                }
            }
        }
    }
}

private fun openAppInfoSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}")
    )
    context.startActivity(intent)
}
