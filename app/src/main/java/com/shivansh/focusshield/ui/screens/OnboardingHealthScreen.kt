package com.shivansh.focusshield.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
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
import com.shivansh.focusshield.ui.theme.CrimsonDim
import com.shivansh.focusshield.ui.theme.CrimsonWarning
import com.shivansh.focusshield.ui.theme.DarkSlate
import com.shivansh.focusshield.ui.theme.ElectricCyan
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.NeonGreen
import com.shivansh.focusshield.ui.theme.NeonGreenDim
import com.shivansh.focusshield.ui.theme.PitchBlack
import com.shivansh.focusshield.ui.theme.SlateBorder
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel

@Composable
fun OnboardingHealthScreen(
    viewModel: FocusShieldViewModel,
    onContinueToFocus: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val health by viewModel.healthState.collectAsState()

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack),
        contentPadding = PaddingValues(16.dp),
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
                        text = "One UI 9.0 Health Check",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${health.readyCount} / 5 permissions verified",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (health.allGranted) NeonGreen else ElectricCyan
                    )
                }
            }
        }

        item {
            HealthPermissionCard(
                step = "01",
                title = "Accessibility Scroll Guard",
                description = "Monitors scroll velocity, blocks YouTube Shorts/Reels, and prevents mid-lock tampering.",
                hint = "Sideloaded APK: Open App Info > 3-dot menu (⋮) > Allow restricted settings first.",
                granted = health.accessibilityEnabled,
                actionLabel = if (health.accessibilityEnabled) "Configured" else "Open Accessibility",
                secondaryLabel = "App Info",
                onAction = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                onSecondary = { openAppInfo(context) }
            )
        }

        item {
            HealthPermissionCard(
                step = "02",
                title = "Display Over Other Apps",
                description = "Powers the full-screen lock overlay, 5s Intent Gate, and floating countdown pill.",
                hint = null,
                granted = health.overlayGranted,
                actionLabel = if (health.overlayGranted) "Granted" else "Grant Overlay",
                onAction = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                    )
                }
            )
        }

        item {
            HealthPermissionCard(
                step = "03",
                title = "Notifications",
                description = "Displays study task reminders, spaced-repetition alerts, and lock countdown.",
                hint = null,
                granted = health.notificationsGranted,
                actionLabel = if (health.notificationsGranted) "Granted" else "Allow Notifications",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openAppInfo(context)
                    }
                }
            )
        }

        item {
            HealthPermissionCard(
                step = "04",
                title = "Exact Study Alarms",
                description = "Schedules exact study & Ebbinghaus +1d/+3d/+7d/+21d revision reminders.",
                hint = null,
                granted = health.exactAlarmsGranted,
                actionLabel = if (health.exactAlarmsGranted) "Allowed" else "Allow Alarms",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }
                }
            )
        }

        item {
            HealthPermissionCard(
                step = "05",
                title = "One UI Unrestricted Battery",
                description = "Keeps FocusShield alive past Samsung Device Care & Memory Guardian.",
                hint = "Tap App Info > Battery > Unrestricted.",
                granted = health.batteryUnrestricted,
                actionLabel = if (health.batteryUnrestricted) "Unrestricted" else "Ignore Optimization",
                secondaryLabel = "App Info",
                onAction = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}")
                        )
                    )
                },
                onSecondary = { openAppInfo(context) }
            )
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    viewModel.markOnboardingReviewed()
                    onContinueToFocus()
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
                    text = if (health.allGranted) "All Shields Active — Enter FocusShield" else "Continue to FocusShield",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun HealthPermissionCard(
    step: String,
    title: String,
    description: String,
    hint: String?,
    granted: Boolean,
    actionLabel: String,
    secondaryLabel: String? = null,
    onAction: () -> Unit,
    onSecondary: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = DarkSlate,
        border = BorderStroke(1.dp, if (granted) NeonGreenDim else SlateBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = step, style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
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
            Text(text = description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            if (!hint.isNullOrBlank()) {
                Text(text = hint, style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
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
                    Text(actionLabel, fontWeight = FontWeight.SemiBold)
                }
                if (secondaryLabel != null && onSecondary != null) {
                    OutlinedButton(onClick = onSecondary, shape = RoundedCornerShape(10.dp)) {
                        Text(secondaryLabel, color = TextPrimary)
                    }
                }
            }
        }
    }
}

private fun openAppInfo(context: Context) {
    context.startActivity(
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
    )
}
