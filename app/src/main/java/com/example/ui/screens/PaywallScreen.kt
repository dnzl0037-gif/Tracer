package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AllInclusive
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppConfig
import com.example.data.billing.BillingUiState
import com.example.ui.components.HairlineDivider
import com.example.ui.components.TracerLogoGlyph
import com.example.ui.theme.GeistFontFamily
import com.example.ui.theme.TracerTextStyles
import com.example.ui.theme.TracerThemeTokens

@Composable
fun PaywallScreen(
    trigger: String,
    currentPlanTier: String = "free",
    billingState: BillingUiState = BillingUiState(),
    onActivatePlan: (String) -> Unit,
    onUseFreeMode: () -> Unit = {},
    onRestorePurchases: () -> Unit,
    onOpenLegalDoc: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler { onDismiss() }
    val colors = TracerThemeTokens.colors
    var selectedPlan by remember(currentPlanTier) {
        mutableStateOf(
            if (currentPlanTier == AppConfig.SUB_PRODUCT_MONTHLY) AppConfig.SUB_PRODUCT_MONTHLY
            else AppConfig.SUB_PRODUCT_YEARLY,
        )
    }

    val monthlyPrice = billingState.monthlyPriceLabel
    val yearlyPrice = billingState.yearlyPriceLabel

    val plans = listOf(
        Triple(
            AppConfig.SUB_PRODUCT_YEARLY,
            "Pro Yearly  •  Save on annual billing",
            "$yearlyPrice / year ($1.00/mo)  •  ${AppConfig.TRIAL_DAYS}-day free trial",
        ),
        Triple(
            AppConfig.SUB_PRODUCT_MONTHLY,
            "Pro Monthly",
            "$monthlyPrice / month  •  ${AppConfig.TRIAL_DAYS}-day free trial",
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (currentPlanTier == "free") "FREE MODE" else "PRO ACTIVE",
                style = TracerTextStyles.mono11,
                color = colors.accent,
            )
            IconButton(onClick = onDismiss, modifier = Modifier.testTag("paywall_close_button")) {
                Icon(Icons.Outlined.Close, contentDescription = "Close", tint = colors.textSecondary)
            }
        }

        TracerLogoGlyph(size = 36.dp, color = colors.textPrimary)
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Tracer Pro",
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 28.sp,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = when (trigger) {
                "trade_limit" -> "Free mode includes ${AppConfig.FREE_MONTHLY_TRADE_LIMIT} logged trades/month. Upgrade for unlimited logging."
                "multi_account" -> "Free mode includes ${AppConfig.FREE_ACCOUNT_LIMIT} trading account. Upgrade for unlimited Live, Demo & Prop Firm accounts."
                "screenshots" -> "Free mode includes ${AppConfig.FREE_SCREENSHOT_LIMIT} screenshot per trade. Upgrade for up to 10 screenshots."
                "import_export" -> "CSV broker import/export and monthly PDF statements are included in Pro. Local JSON backup remains free."
                "cloud_sync" -> "Google cloud backup & multi-device sync is included in Pro."
                "stats_pro" -> "Unlock instrument, strategy, session, weekday, hour & mistake breakdowns."
                else -> "Just $monthlyPrice/month or $yearlyPrice/year — start with a ${AppConfig.TRIAL_DAYS}-day free trial or stay on Free mode."
            },
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = colors.textSecondary,
        )

        Spacer(Modifier.height(18.dp))
        Text("PRO UNLOCKS EVERYTHING", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
        Spacer(Modifier.height(10.dp))
        BenefitLine(Icons.Outlined.AllInclusive, "Unlimited trade logging & up to 10 chart screenshots per trade")
        Spacer(Modifier.height(10.dp))
        BenefitLine(Icons.Outlined.AccountBalanceWallet, "Unlimited Live, Demo & Prop Firm accounts")
        Spacer(Modifier.height(10.dp))
        BenefitLine(Icons.Outlined.BarChart, "Instrument, strategy, session, weekday, hour & mistake breakdowns")
        Spacer(Modifier.height(10.dp))
        BenefitLine(Icons.Outlined.CloudDone, "Encrypted Google cloud backup & cross-device sync")
        Spacer(Modifier.height(10.dp))
        BenefitLine(Icons.Outlined.Description, "Broker CSV import/export & monthly PDF statements")

        Spacer(Modifier.height(18.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = colors.profit, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("INCLUDED IN FREE MODE ($0 FOREVER)", fontSize = 11.sp, letterSpacing = 0.6.sp, fontWeight = FontWeight.SemiBold, color = colors.profit)
            }
            Text(
                text = "• ${AppConfig.FREE_MONTHLY_TRADE_LIMIT} trades/month (${AppConfig.FREE_SCREENSHOT_LIMIT} screenshot/trade) & ${AppConfig.FREE_ACCOUNT_LIMIT} trading account\n• Full Position Size, Pip, Margin & Risk-of-Ruin calculators\n• Basic stats, equity curve, daily review & local JSON backup\n• Glossary & Risk Management education guides",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.textSecondary,
            )
        }

        Spacer(Modifier.height(18.dp))
        plans.forEach { (id, title, price) ->
            val selected = selectedPlan == id
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.raisedSurface else colors.surface)
                    .border(1.5.dp, if (selected) colors.accent else colors.hairline, RoundedCornerShape(10.dp))
                    .clickable { selectedPlan = id }
                    .padding(14.dp)
                    .testTag("paywall_plan_$id"),
            ) {
                Column {
                    Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.textPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text(price, style = TracerTextStyles.mono13, color = if (selected) colors.accent else colors.textSecondary)
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = when (selectedPlan) {
                AppConfig.SUB_PRODUCT_YEARLY ->
                    "${AppConfig.TRIAL_DAYS}-day free trial for eligible new subscribers, then $yearlyPrice/year. Auto-renews annually unless cancelled at least 24 hours before renewal in Google Play."
                else ->
                    "${AppConfig.TRIAL_DAYS}-day free trial for eligible new subscribers, then $monthlyPrice/month. Auto-renews monthly unless cancelled at least 24 hours before renewal in Google Play."
            },
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = colors.textSecondary,
        )

        Spacer(Modifier.height(14.dp))
        Button(
            onClick = { onActivatePlan(selectedPlan) },
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("paywall_continue_button"),
        ) {
            Text("Start ${AppConfig.TRIAL_DAYS}-day free trial", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }

        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                onUseFreeMode()
                onDismiss()
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("paywall_free_mode_button"),
        ) {
            Text(
                text = if (currentPlanTier == "free") "Continue in Free mode" else "Switch to Free mode",
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
            )
        }

        Spacer(Modifier.height(12.dp))
        HairlineDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            TextButton(onClick = onRestorePurchases, modifier = Modifier.height(48.dp)) {
                Text("Restore purchases", fontSize = 12.sp, color = colors.textSecondary)
            }
            TextButton(onClick = { onOpenLegalDoc("subscription") }, modifier = Modifier.height(48.dp)) {
                Text("Plan terms", fontSize = 12.sp, color = colors.textSecondary)
            }
            TextButton(onClick = { onOpenLegalDoc("privacy") }, modifier = Modifier.height(48.dp)) {
                Text("Privacy", fontSize = 12.sp, color = colors.textSecondary)
            }
        }
    }
}

@Composable
private fun BenefitLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    val colors = TracerThemeTokens.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = colors.textPrimary)
    }
}
