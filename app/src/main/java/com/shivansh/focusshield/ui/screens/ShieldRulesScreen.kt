package com.shivansh.focusshield.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shivansh.focusshield.data.local.AppRuleEntity
import com.shivansh.focusshield.data.local.FocusShieldPreferences
import com.shivansh.focusshield.ui.theme.AmberAlert
import com.shivansh.focusshield.ui.theme.AmberDim
import com.shivansh.focusshield.ui.theme.CrimsonDim
import com.shivansh.focusshield.ui.theme.CrimsonWarning
import com.shivansh.focusshield.ui.theme.DarkSlate
import com.shivansh.focusshield.ui.theme.ElectricCyan
import com.shivansh.focusshield.ui.theme.ElectricCyanDim
import com.shivansh.focusshield.ui.theme.FocusShieldIcons
import com.shivansh.focusshield.ui.theme.NeonGreen
import com.shivansh.focusshield.ui.theme.NeonGreenDim
import com.shivansh.focusshield.ui.theme.PitchBlack
import com.shivansh.focusshield.ui.theme.SlateBorder
import com.shivansh.focusshield.ui.theme.TextPrimary
import com.shivansh.focusshield.ui.theme.TextSecondary
import com.shivansh.focusshield.ui.viewmodel.FocusShieldViewModel
import com.shivansh.focusshield.ui.viewmodel.InstalledRuleUiItem
import kotlin.math.roundToInt

@Composable
fun ShieldRulesScreen(viewModel: FocusShieldViewModel) {
    val context = LocalContext.current
    val state by viewModel.shieldRulesState.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Shield Rules & Sensitivity",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Phone calls + 1 non-scrolling custom app allowed during locks.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                if (state.penaltyMultiplier > 1) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = CrimsonDim,
                        border = BorderStroke(1.dp, CrimsonWarning)
                    ) {
                        Text(
                            text = "${state.penaltyMultiplier}x LOCK",
                            style = MaterialTheme.typography.labelMedium,
                            color = CrimsonWarning,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Always Allowed Card: All Phone Calls + 1 Custom Non-Scrolling App
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSlate,
                border = BorderStroke(1.dp, NeonGreenDim)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "LOCK EXCEPTIONS (ALWAYS PERMITTED)",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonGreen
                    )
                    Text(
                        text = "• All Phone Calls (Incoming, Ongoing & Dialer)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    val allowed = state.customAllowedApp
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "• 1 Custom App (No Scrolling Apps):",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Text(
                                text = allowed?.let { "${it.appName} (${it.packageName})" }
                                    ?: "None selected — pick 1 non-scrolling app below",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (allowed != null) NeonGreen else AmberAlert,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (allowed != null) {
                            TextButton(onClick = { viewModel.clearCustomAllowedApp(allowed.packageName) }) {
                                Text("Clear", color = CrimsonWarning)
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSlate,
                border = BorderStroke(1.dp, SlateBorder)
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
                        Text(
                            text = "Doomscroll Auto-Lock Threshold",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${state.globalScrollThresholdSeconds}s",
                            style = MaterialTheme.typography.titleLarge,
                            color = ElectricCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = state.globalScrollThresholdSeconds.toFloat(),
                        onValueChange = { raw ->
                            val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(
                                FocusShieldPreferences.MIN_SCROLL_THRESHOLD_SECONDS,
                                FocusShieldPreferences.MAX_SCROLL_THRESHOLD_SECONDS
                            )
                            viewModel.setGlobalScrollThreshold(snapped)
                        },
                        valueRange = FocusShieldPreferences.MIN_SCROLL_THRESHOLD_SECONDS.toFloat()..
                            FocusShieldPreferences.MAX_SCROLL_THRESHOLD_SECONDS.toFloat(),
                        steps = ((FocusShieldPreferences.MAX_SCROLL_THRESHOLD_SECONDS -
                            FocusShieldPreferences.MIN_SCROLL_THRESHOLD_SECONDS) / 5) - 1,
                        colors = SliderDefaults.colors(
                            thumbColor = NeonGreen,
                            activeTrackColor = ElectricCyan,
                            inactiveTrackColor = SlateBorder
                        )
                    )
                    Text(
                        text = "Triggers ${12 * state.penaltyMultiplier}m lock after ${state.globalScrollThresholdSeconds}s continuous scrolling or >18 rapid flicks/min.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::updateRuleSearch,
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary)
                },
                placeholder = { Text("Search apps or package ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCyan,
                    unfocusedBorderColor = SlateBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = DarkSlate,
                    unfocusedContainerColor = DarkSlate
                )
            )
        }

        if (state.isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = ElectricCyan)
                }
            }
        } else {
            items(items = state.items, key = { it.packageName }) { item ->
                AppRuleRowCard(
                    item = item,
                    onSelectRule = { newRule ->
                        val ok = viewModel.setAppRule(
                            packageName = item.packageName,
                            appName = item.appName,
                            ruleType = newRule,
                            scrollThresholdSec = state.globalScrollThresholdSeconds
                        )
                        if (!ok && newRule == AppRuleEntity.RULE_WHITELIST_STUDY_TOOL) {
                            Toast.makeText(
                                context,
                                "${item.appName} is a scrolling/browser app and cannot be the 1 allowed app.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppRuleRowCard(
    item: InstalledRuleUiItem,
    onSelectRule: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = DarkSlate,
        border = BorderStroke(1.dp, if (item.ruleType != AppRuleEntity.RULE_ALLOW) ElectricCyanDim else SlateBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                        tint = ElectricCyan,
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
                        text = item.packageName,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    AppRuleEntity.RULE_ALLOW to "Allow",
                    AppRuleEntity.RULE_SHORTS_REELS_ONLY to "Shorts Only",
                    AppRuleEntity.RULE_INTENT_GATE_5S to "5s Gate",
                    AppRuleEntity.RULE_FULL_BLOCK to "Full Block",
                    AppRuleEntity.RULE_WHITELIST_STUDY_TOOL to "1 Allowed App"
                ).forEach { (ruleKey, label) ->
                    val isBlockedScrollingChoice =
                        ruleKey == AppRuleEntity.RULE_WHITELIST_STUDY_TOOL && item.isScrollingApp
                    val selected = item.ruleType == ruleKey
                    val selectedBg = when (ruleKey) {
                        AppRuleEntity.RULE_FULL_BLOCK -> CrimsonDim
                        AppRuleEntity.RULE_INTENT_GATE_5S -> AmberDim
                        AppRuleEntity.RULE_SHORTS_REELS_ONLY -> ElectricCyanDim
                        AppRuleEntity.RULE_WHITELIST_STUDY_TOOL -> NeonGreenDim
                        else -> SlateBorder
                    }
                    val selectedFg = when (ruleKey) {
                        AppRuleEntity.RULE_FULL_BLOCK -> CrimsonWarning
                        AppRuleEntity.RULE_INTENT_GATE_5S -> AmberAlert
                        AppRuleEntity.RULE_SHORTS_REELS_ONLY -> ElectricCyan
                        AppRuleEntity.RULE_WHITELIST_STUDY_TOOL -> NeonGreen
                        else -> TextPrimary
                    }

                    FilterChip(
                        selected = selected,
                        enabled = !isBlockedScrollingChoice,
                        onClick = { onSelectRule(ruleKey) },
                        label = {
                            Text(if (isBlockedScrollingChoice) "No Scroll" else label)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = selectedBg,
                            selectedLabelColor = selectedFg,
                            labelColor = TextSecondary
                        )
                    )
                }
            }
        }
    }
}
