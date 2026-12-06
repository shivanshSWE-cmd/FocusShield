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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shivansh.focusshield.ui.theme.DeepCharcoal
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.MutedSkyBlue
import com.shivansh.focusshield.ui.theme.SoftSageDim
import com.shivansh.focusshield.ui.theme.SoftSageGreen
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.TextMuted
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.theme.WarmCoral
import com.shivansh.focusshield.ui.theme.WarmCoralDim
import com.shivansh.focusshield.ui.theme.WarmSlate
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel
import com.shivansh.focusshield.ui.viewmodel.InstalledAppChoice

@Composable
fun ShieldSetupScreen(viewModel: FocusShieldViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val setup by viewModel.shieldSetupState.collectAsState()
    val health by viewModel.healthState.collectAsState()
    var showAllPermissions by remember { mutableStateOf(!health.allGranted) }

    val notifLauncher = rememberLauncherForActivityResult(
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
            .background(DeepCharcoal),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Shield Setup",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Text(
                text = "Phone calls are always allowed. Pick 1 non-scrolling utility app + monitored Reels/Shorts apps.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        // One UI 9.0 Permission Health Check Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = WarmSlate,
                border = BorderStroke(1.dp, if (health.allGranted) SoftSageDim else WarmCoral)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "One UI 9.0 Health Check (${health.readyCount}/6)",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (health.allGranted) "All shields ready." else "Sideloaded APK? App Info > ⋮ > Allow restricted settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (health.allGranted) SoftSageGreen else MutedSkyBlue
                            )
                        }
                        OutlinedButton(onClick = { showAllPermissions = !showAllPermissions }) {
                            Text(if (showAllPermissions) "Hide" else "Review", color = TextPrimary)
                        }
                    }

                    if (showAllPermissions) {
                        PermissionRow("Accessibility Guard", health.accessibilityEnabled) {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                        PermissionRow("Display Over Other Apps", health.overlayGranted) {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                            )
                        }
                        PermissionRow("Usage Access (Screen Time)", health.usageAccessGranted) {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        }
                        PermissionRow("Notifications", health.notificationsGranted) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else openAppInfo(context)
                        }
                        PermissionRow("Exact Study Alarms", health.exactAlarmsGranted) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                                )
                            }
                        }
                        PermissionRow("Unrestricted Battery", health.batteryUnrestricted) {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                            )
                        }
                        OutlinedButton(
                            onClick = { openAppInfo(context) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open App Info (Restricted Settings & Battery)", color = MutedSkyBlue)
                        }
                    }
                }
            }
        }

        // Single Allowed Utility Summary + Early Unlock Toggle
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = WarmSlate,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "1 ALLOWED UTILITY APP: ${setup.allowedSingleAppName.ifBlank { "None selected" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftSageGreen
                    )
                    Text(
                        text = "Social, video, and browser apps are automatically disabled from selection so scrolling feeds can never be whitelisted.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Require 3 Questions to Exit Lock", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Uses starred Important Questions from Recall.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Switch(
                            checked = setup.requireQuestionsToUnlockEarly,
                            onCheckedChange = viewModel::setRequireQuestionsUnlock,
                            colors = SwitchDefaults.colors(checkedThumbColor = DeepCharcoal, checkedTrackColor = SoftSageGreen)
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = setup.searchQuery,
                onValueChange = viewModel::updateSetupSearch,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
                placeholder = { Text("Search installed apps") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MutedSkyBlue,
                    unfocusedBorderColor = SubtleBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = WarmSlate,
                    unfocusedContainerColor = WarmSlate
                )
            )
        }

        if (setup.isLoadingApps) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = SoftSageGreen)
                }
            }
        } else {
            items(items = setup.apps, key = { it.packageName }) { item ->
                InstalledAppSetupRow(
                    item = item,
                    onPickSingleAllowed = { viewModel.selectSingleAllowedApp(item) },
                    onToggleMonitor = { monitored -> viewModel.toggleMonitoredApp(item, monitored) }
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (granted) SoftSageGreen else WarmCoral,
                modifier = Modifier.size(16.dp)
            )
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        }
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (granted) SoftSageDim else SoftSageGreen,
                contentColor = if (granted) SoftSageGreen else DeepCharcoal
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text(if (granted) "Ready" else "Grant")
        }
    }
}

@Composable
private fun InstalledAppSetupRow(
    item: InstalledAppChoice,
    onPickSingleAllowed: () -> Unit,
    onToggleMonitor: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = WarmSlate,
        border = BorderStroke(1.dp, if (item.isSelectedSingleApp) SoftSageGreen else SubtleBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.iconBitmap != null) {
                Image(
                    bitmap = item.iconBitmap.asImageBitmap(),
                    contentDescription = item.appName,
                    modifier = Modifier.size(34.dp)
                )
            } else {
                Icon(
                    imageVector = FocusShieldIcons.AndroidApp,
                    contentDescription = null,
                    tint = MutedSkyBlue,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.isScrollingApp) {
                        "Scrolling app • cannot whitelist"
                    } else if (item.isSelectedSingleApp) {
                        "Selected as your 1 allowed app"
                    } else {
                        "Utility app • eligible for whitelist"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        item.isSelectedSingleApp -> SoftSageGreen
                        item.isScrollingApp -> TextMuted
                        else -> TextSecondary
                    }
                )
            }

            // Radio button for 1 Allowed Utility App (disabled for scrolling apps)
            RadioButton(
                selected = item.isSelectedSingleApp,
                onClick = onPickSingleAllowed,
                enabled = !item.isScrollingApp,
                colors = RadioButtonDefaults.colors(
                    selectedColor = SoftSageGreen,
                    unselectedColor = TextSecondary,
                    disabledUnselectedColor = WarmCoralDim
                )
            )

            // Switch to monitor Reels/Shorts/Doomscrolling
            Switch(
                checked = item.isMonitoredForScrolling,
                onCheckedChange = onToggleMonitor,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = DeepCharcoal,
                    checkedTrackColor = WarmCoral
                )
            )
        }
    }
}

private fun openAppInfo(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    )
}
