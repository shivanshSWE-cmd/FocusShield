package com.shivansh.focusshield.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.shivansh.focusshield.data.local.ScheduledWindowEntity
import com.shivansh.focusshield.ui.theme.AlabasterText
import com.shivansh.focusshield.ui.theme.CalmSageDim
import com.shivansh.focusshield.ui.theme.CalmSageGreen
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.MatteObsidian
import com.shivansh.focusshield.ui.theme.MutedCoolGray
import com.shivansh.focusshield.ui.theme.MutedSteelBlue
import com.shivansh.focusshield.ui.theme.SubtleBorder
import com.shivansh.focusshield.ui.theme.SubtleMutedText
import com.shivansh.focusshield.ui.theme.WarmSandAmber
import com.shivansh.focusshield.ui.theme.WarmSandDim
import com.shivansh.focusshield.ui.theme.WarmSlateElevated
import com.shivansh.focusshield.ui.theme.WarmSlateSurface
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel
import com.shivansh.focusshield.ui.viewmodel.InstalledAppChoice
import kotlin.math.roundToInt

@Composable
fun ShieldSetupScreen(viewModel: FocusShieldViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val setup by viewModel.shieldSetupState.collectAsState()
    val health by viewModel.healthState.collectAsState()

    var showAllPermissions by remember { mutableStateOf(!health.allGranted) }
    var editingAppCaps by remember { mutableStateOf<InstalledAppChoice?>(null) }
    var showAddWindowDialog by remember { mutableStateOf(false) }

    var partnerUserName by remember(setup.accountabilityUserName) { mutableStateOf(setup.accountabilityUserName) }
    var partnerName by remember(setup.accountabilityPartnerName) { mutableStateOf(setup.accountabilityPartnerName) }
    var partnerPhone by remember(setup.accountabilityPartnerPhone) { mutableStateOf(setup.accountabilityPartnerPhone) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshPermissions() }

    val smsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshPermissions() }

    val pickContactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        runCatching {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0).orEmpty()
                    val num = cursor.getString(1).orEmpty()
                    if (name.isNotBlank()) partnerName = name
                    if (num.isNotBlank()) partnerPhone = num
                    viewModel.saveAccountabilityConfig(
                        enabled = setup.accountabilityEnabled,
                        userName = partnerUserName,
                        partnerName = partnerName,
                        partnerPhone = partnerPhone,
                        dailyScrollLimitMin = setup.accountabilityDailyScrollLimitMin
                    )
                }
            }
        }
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
            .background(MatteObsidian),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Shield Rules & Friction",
                style = MaterialTheme.typography.headlineMedium,
                color = AlabasterText
            )
            Text(
                text = "Detachment gates, scheduled windows, app caps, and Accountability Partner SMS alerts.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedCoolGray
            )
        }

        // Anti-Hook Detector & Mindful Pause Friction Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = WarmSlateSurface,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "ANTI-HOOK BEHAVIORAL FRICTION",
                        style = MaterialTheme.typography.labelMedium,
                        color = CalmSageGreen
                    )
                    RuleSwitchRow(
                        title = "Short-Form Video Auto-Detector",
                        subtitle = "Guards Instagram Reels, YouTube Shorts, TikTok & Spotlight (DMs & Watch stay open).",
                        checked = setup.shortFormDetectorEnabled,
                        onCheckedChange = viewModel::setShortFormDetectorEnabled
                    )
                    RuleSwitchRow(
                        title = "Mindful Pause Gate (4s Hold)",
                        subtitle = "Breathing circle gate on feed launch; rewards +15 XP on resist.",
                        checked = setup.mindfulPauseEnabled,
                        onCheckedChange = viewModel::setMindfulPauseEnabled
                    )
                    RuleSwitchRow(
                        title = "Cognitive Unlock Mode (~25s Brain Puzzle)",
                        subtitle = "Requires solving 1 non-repeating Matrix or Spatial Rotation puzzle (+25 XP) to dismiss Mindful Pause.",
                        checked = setup.cognitiveGateEnabled,
                        onCheckedChange = viewModel::setCognitiveGateEnabled
                    )
                    RuleSwitchRow(
                        title = "Require 3 Recall Questions to Unlock",
                        subtitle = "Standard sessions require answering 3 questions to abort early.",
                        checked = setup.requireQuestionsToUnlockEarly,
                        onCheckedChange = viewModel::setRequireQuestionsUnlock
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Continuous Scroll Lock Threshold: ${setup.continuousScrollThresholdSec}s",
                            style = MaterialTheme.typography.labelMedium,
                            color = WarmSandAmber
                        )
                        Slider(
                            value = setup.continuousScrollThresholdSec.toFloat(),
                            onValueChange = { viewModel.setContinuousScrollThresholdSec(it.roundToInt()) },
                            valueRange = 30f..300f,
                            steps = 8,
                            colors = SliderDefaults.colors(
                                thumbColor = CalmSageGreen,
                                activeTrackColor = CalmSageGreen,
                                inactiveTrackColor = WarmSlateElevated
                            )
                        )
                    }
                }
            }
        }

        // Scheduled Block Windows Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = WarmSlateSurface,
                border = BorderStroke(1.dp, SubtleBorder)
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
                                text = "SCHEDULED BLOCK WINDOWS",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedSteelBlue
                            )
                            Text(
                                text = "Auto-lock distraction apps during sleep or deep study hours.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedCoolGray
                            )
                        }
                        IconButton(onClick = { showAddWindowDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add Block Window", tint = CalmSageGreen)
                        }
                    }

                    setup.scheduledWindows.forEach { window ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MatteObsidian,
                            border = BorderStroke(1.dp, if (window.isEnabled) CalmSageDim else SubtleBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(window.label, style = MaterialTheme.typography.titleMedium, color = AlabasterText)
                                    Text(
                                        text = "${window.formattedRange()}${if (window.strictBeastMode) " • Beast" else ""}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (window.isEnabled) CalmSageGreen else MutedCoolGray
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteScheduledWindow(window) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = SubtleMutedText, modifier = Modifier.size(18.dp))
                                }
                                Switch(
                                    checked = window.isEnabled,
                                    onCheckedChange = { viewModel.toggleScheduledWindow(window) },
                                    colors = SwitchDefaults.colors(checkedThumbColor = MatteObsidian, checkedTrackColor = CalmSageGreen)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Accountability Partner SMS Card (Local Zero-Backend)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = WarmSlateSurface,
                border = BorderStroke(1.dp, if (setup.accountabilityEnabled) WarmSandAmber else SubtleBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RuleSwitchRow(
                        title = "Accountability Partner SMS",
                        subtitle = "Notify a trusted friend or parent locally via SMS if you breach your daily scroll limit or end early.",
                        checked = setup.accountabilityEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.saveAccountabilityConfig(
                                enabled = enabled,
                                userName = partnerUserName,
                                partnerName = partnerName,
                                partnerPhone = partnerPhone,
                                dailyScrollLimitMin = setup.accountabilityDailyScrollLimitMin
                            )
                            if (enabled && !health.smsGranted) {
                                smsLauncher.launch(Manifest.permission.SEND_SMS)
                            }
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val pick = Intent(
                                    Intent.ACTION_PICK,
                                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                                )
                                pickContactLauncher.launch(pick)
                            },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, MutedSteelBlue)
                        ) {
                            Text("Pick from Contacts", color = MutedSteelBlue)
                        }
                        if (!health.smsGranted) {
                            Button(
                                onClick = { smsLauncher.launch(Manifest.permission.SEND_SMS) },
                                colors = ButtonDefaults.buttonColors(containerColor = WarmSandAmber, contentColor = MatteObsidian)
                            ) {
                                Text("Grant SMS")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = partnerUserName,
                        onValueChange = { partnerUserName = it },
                        label = { Text("Your Name (in alert)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = AlabasterText, unfocusedTextColor = AlabasterText)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = partnerName,
                            onValueChange = { partnerName = it },
                            label = { Text("Partner Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = AlabasterText, unfocusedTextColor = AlabasterText)
                        )
                        OutlinedTextField(
                            value = partnerPhone,
                            onValueChange = { partnerPhone = it },
                            label = { Text("Phone Number") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = AlabasterText, unfocusedTextColor = AlabasterText)
                        )
                    }

                    Text(
                        text = "Daily Scroll Breach Threshold: ${setup.accountabilityDailyScrollLimitMin} min",
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmSandAmber
                    )
                    Slider(
                        value = setup.accountabilityDailyScrollLimitMin.toFloat(),
                        onValueChange = { mins ->
                            viewModel.saveAccountabilityConfig(
                                enabled = setup.accountabilityEnabled,
                                userName = partnerUserName,
                                partnerName = partnerName,
                                partnerPhone = partnerPhone,
                                dailyScrollLimitMin = mins.roundToInt()
                            )
                        },
                        valueRange = 15f..120f,
                        steps = 6,
                        colors = SliderDefaults.colors(
                            thumbColor = WarmSandAmber,
                            activeTrackColor = WarmSandAmber,
                            inactiveTrackColor = WarmSlateElevated
                        )
                    )

                    Button(
                        onClick = {
                            viewModel.saveAccountabilityConfig(
                                enabled = setup.accountabilityEnabled,
                                userName = partnerUserName,
                                partnerName = partnerName,
                                partnerPhone = partnerPhone,
                                dailyScrollLimitMin = setup.accountabilityDailyScrollLimitMin
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = CalmSageDim, contentColor = CalmSageGreen)
                    ) {
                        Text("Save Accountability Partner")
                    }
                }
            }
        }

        // One UI 9.0 / Android 17 Health Check Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = WarmSlateSurface,
                border = BorderStroke(1.dp, if (health.allGranted) CalmSageDim else WarmSandAmber)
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
                                text = "One UI 9.0 System Health (${health.readyCount}/6)",
                                style = MaterialTheme.typography.titleMedium,
                                color = AlabasterText
                            )
                            Text(
                                text = if (health.allGranted) "All enforcement permissions active." else "APK sideload? App Info > ⋮ > Allow restricted settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (health.allGranted) CalmSageGreen else WarmSandAmber
                            )
                        }
                        OutlinedButton(onClick = { showAllPermissions = !showAllPermissions }) {
                            Text(if (showAllPermissions) "Hide" else "Review", color = AlabasterText)
                        }
                    }

                    if (showAllPermissions) {
                        PermissionRow("Accessibility Anti-Hook Guard", health.accessibilityEnabled) {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                        PermissionRow("Display Over Other Apps", health.overlayGranted) {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                            )
                        }
                        PermissionRow("Usage Access (App Caps & Screen Time)", health.usageAccessGranted) {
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
                            Text("Open App Info (Battery & Restricted Settings)", color = MutedSteelBlue)
                        }
                    }
                }
            }
        }

        // Single Allowed Utility App Summary + App List Header
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = WarmSlateSurface,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "1 ALLOWED STUDY APP: ${setup.allowedSingleAppName.ifBlank { "None selected" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CalmSageGreen
                    )
                    Text(
                        text = "Phone calls always stay open. Tap any monitored app below to edit its Daily Minute & Open Caps; radio button picks your 1 non-scrolling utility app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedCoolGray
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = setup.searchQuery,
                onValueChange = viewModel::updateSetupSearch,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MutedCoolGray) },
                placeholder = { Text("Search installed apps") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CalmSageGreen,
                    unfocusedBorderColor = SubtleBorder,
                    focusedTextColor = AlabasterText,
                    unfocusedTextColor = AlabasterText,
                    focusedContainerColor = WarmSlateSurface,
                    unfocusedContainerColor = WarmSlateSurface
                )
            )
        }

        if (setup.isLoadingApps) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = CalmSageGreen)
                }
            }
        } else {
            items(items = setup.apps, key = { it.packageName }) { item ->
                InstalledAppSetupRow(
                    item = item,
                    onPickSingleAllowed = { viewModel.selectSingleAllowedApp(item) },
                    onToggleMonitor = { monitored -> viewModel.toggleMonitoredApp(item, monitored) },
                    onEditCaps = { editingAppCaps = item }
                )
            }
        }
    }

    editingAppCaps?.let { target ->
        AppCapsDialog(
            appChoice = target,
            onDismiss = { editingAppCaps = null },
            onSave = { minCap, openCap ->
                viewModel.updateAppCaps(target.packageName, target.appName, minCap, openCap)
                editingAppCaps = null
            }
        )
    }

    if (showAddWindowDialog) {
        AddScheduledWindowDialog(
            onDismiss = { showAddWindowDialog = false },
            onSave = { label, sh, sm, eh, em, strict ->
                viewModel.saveScheduledWindow(label, sh, sm, eh, em, strict)
                showAddWindowDialog = false
            }
        )
    }
}

@Composable
private fun RuleSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = AlabasterText)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MutedCoolGray)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = MatteObsidian, checkedTrackColor = CalmSageGreen)
        )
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
                tint = if (granted) CalmSageGreen else WarmSandAmber,
                modifier = Modifier.size(16.dp)
            )
            Text(title, style = MaterialTheme.typography.bodyMedium, color = AlabasterText)
        }
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (granted) CalmSageDim else CalmSageGreen,
                contentColor = if (granted) CalmSageGreen else MatteObsidian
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
    onToggleMonitor: (Boolean) -> Unit,
    onEditCaps: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEditCaps() },
        shape = RoundedCornerShape(14.dp),
        color = WarmSlateSurface,
        border = BorderStroke(1.dp, if (item.isSelectedSingleApp) CalmSageGreen else SubtleBorder)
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
                    tint = MutedSteelBlue,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = AlabasterText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        item.isMonitoredForScrolling -> {
                            val minCap = if (item.dailyMinuteCap > 0) "${item.dailyMinuteCap}m/d" else "∞m"
                            val openCap = if (item.dailyOpenCap > 0) "${item.opensToday}/${item.dailyOpenCap} opens" else "∞ opens"
                            "Guarded • $minCap • $openCap (tap to edit)"
                        }
                        item.isScrollingApp -> "Scrolling app • cannot whitelist"
                        item.isSelectedSingleApp -> "Selected as your 1 allowed utility app"
                        else -> "Utility app • eligible for whitelist"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        item.isSelectedSingleApp -> CalmSageGreen
                        item.isMonitoredForScrolling -> WarmSandAmber
                        item.isScrollingApp -> SubtleMutedText
                        else -> MutedCoolGray
                    }
                )
            }

            RadioButton(
                selected = item.isSelectedSingleApp,
                onClick = onPickSingleAllowed,
                enabled = !item.isScrollingApp,
                colors = RadioButtonDefaults.colors(
                    selectedColor = CalmSageGreen,
                    unselectedColor = MutedCoolGray,
                    disabledUnselectedColor = WarmSlateElevated
                )
            )

            Switch(
                checked = item.isMonitoredForScrolling,
                onCheckedChange = onToggleMonitor,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MatteObsidian,
                    checkedTrackColor = WarmSandAmber
                )
            )
        }
    }
}

@Composable
private fun AppCapsDialog(
    appChoice: InstalledAppChoice,
    onDismiss: () -> Unit,
    onSave: (minuteCap: Int, openCap: Int) -> Unit
) {
    var minuteCap by remember { mutableIntStateOf(appChoice.dailyMinuteCap) }
    var openCap by remember { mutableIntStateOf(appChoice.dailyOpenCap) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WarmSlateSurface,
        title = { Text("Caps for ${appChoice.appName}", color = AlabasterText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (minuteCap == 0) "Daily Minute Cap: Unlimited" else "Daily Minute Cap: ${minuteCap}m/day",
                    style = MaterialTheme.typography.labelMedium,
                    color = WarmSandAmber
                )
                Slider(
                    value = minuteCap.toFloat(),
                    onValueChange = { minuteCap = it.roundToInt() },
                    valueRange = 0f..120f,
                    colors = SliderDefaults.colors(thumbColor = WarmSandAmber, activeTrackColor = WarmSandAmber)
                )

                Text(
                    text = if (openCap == 0) "Daily Open Cap: Unlimited" else "Daily Open Cap: $openCap opens/day",
                    style = MaterialTheme.typography.labelMedium,
                    color = CalmSageGreen
                )
                Slider(
                    value = openCap.toFloat(),
                    onValueChange = { openCap = it.roundToInt() },
                    valueRange = 0f..20f,
                    colors = SliderDefaults.colors(thumbColor = CalmSageGreen, activeTrackColor = CalmSageGreen)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(minuteCap, openCap) },
                colors = ButtonDefaults.buttonColors(containerColor = CalmSageGreen, contentColor = MatteObsidian)
            ) {
                Text("Save Caps", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedCoolGray) }
        }
    )
}

@Composable
private fun AddScheduledWindowDialog(
    onDismiss: () -> Unit,
    onSave: (label: String, sh: Int, sm: Int, eh: Int, em: Int, strictBeastMode: Boolean) -> Unit
) {
    var label by remember { mutableStateOf("Deep Study Block") }
    var startHour by remember { mutableIntStateOf(23) }
    var startMin by remember { mutableIntStateOf(0) }
    var endHour by remember { mutableIntStateOf(6) }
    var endMin by remember { mutableIntStateOf(30) }
    var strictBeast by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WarmSlateSurface,
        title = { Text("Add Scheduled Lock Window", color = AlabasterText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Window Name") },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = AlabasterText, unfocusedTextColor = AlabasterText)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Start: ${ScheduledWindowEntity.formatMin(startHour * 60 + startMin)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CalmSageGreen
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { startHour = (startHour + 1) % 24 }) { Text("+1h") }
                        OutlinedButton(onClick = { startMin = (startMin + 15) % 60 }) { Text("+15m") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "End: ${ScheduledWindowEntity.formatMin(endHour * 60 + endMin)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmSandAmber
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { endHour = (endHour + 1) % 24 }) { Text("+1h") }
                        OutlinedButton(onClick = { endMin = (endMin + 15) % 60 }) { Text("+15m") }
                    }
                }
                FilterChip(
                    selected = strictBeast,
                    onClick = { strictBeast = !strictBeast },
                    label = { Text("Enforce Beast Mode during window") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = WarmSandDim,
                        selectedLabelColor = WarmSandAmber
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(label, startHour, startMin, endHour, endMin, strictBeast) },
                enabled = label.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CalmSageGreen, contentColor = MatteObsidian)
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedCoolGray) }
        }
    )
}

private fun openAppInfo(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    )
}
