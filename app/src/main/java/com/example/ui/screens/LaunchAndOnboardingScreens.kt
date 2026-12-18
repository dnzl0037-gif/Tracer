package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.core.AppConfig
import com.example.data.remote.AuthManager
import com.example.domain.legal.LegalDocuments
import com.example.ui.components.HairlineDivider
import com.example.ui.components.TracerLogoGlyph
import com.example.ui.theme.AnimationPreference
import com.example.ui.theme.AppMotion
import com.example.ui.theme.GeistFontFamily
import com.example.ui.theme.TracerTextStyles
import com.example.ui.theme.TracerThemeTokens
import kotlinx.coroutines.delay

@Composable
fun SplashLogoScreen(
    isDataReady: Boolean,
    animationPreference: AnimationPreference,
    onFinished: () -> Unit,
) {
    val colors = TracerThemeTokens.colors
    var animDone by remember { mutableStateOf(false) }

    LaunchedEffect(isDataReady, animDone) {
        if (isDataReady && animDone) {
            onFinished()
        }
    }
    LaunchedEffect(Unit) {
        delay(1200)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .clickable { onFinished() },
        contentAlignment = Alignment.Center,
    ) {
        TracerLogoGlyph(
            size = 72.dp,
            color = colors.textPrimary,
            animateDraw = true,
            animationPreference = animationPreference,
            onDrawComplete = { animDone = true },
        )
    }
}

@Composable
fun FirstLaunchScreen(
    onGoogleSignInSuccess: () -> Unit,
    onContinueWithoutAccount: () -> Unit,
    onOpenLegalDoc: (String) -> Unit,
) {
    val colors = TracerThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { visible = true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(Modifier.height(24.dp))

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(400, easing = AppMotion.EaseOutCubic)),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TracerLogoGlyph(size = 96.dp, color = colors.textPrimary)
                Spacer(Modifier.height(24.dp))
                Text(
                    text = AppConfig.APP_NAME,
                    fontFamily = GeistFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 24.sp,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Journal your trades. Know your risk.",
                    fontFamily = GeistFontFamily,
                    fontSize = 15.sp,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (authError != null) {
                Text(
                    text = authError!!,
                    color = colors.loss,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }
            Button(
                onClick = {
                    isLoading = true
                    authError = null
                    AuthManager.onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            onGoogleSignInSuccess()
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            authError = msg
                        },
                        scope = scope,
                        onAuthCancelled = { isLoading = false },
                    )
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("first_launch_get_started"),
            ) {
                Text(
                    text = if (isLoading) "Signing in..." else "Get started with Google",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onContinueWithoutAccount,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("continue_without_account_button"),
            ) {
                Text(
                    text = "Continue without account",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("By continuing you agree to the ", fontSize = 12.sp, color = colors.textSecondary)
                Text(
                    text = "Terms",
                    fontSize = 12.sp,
                    color = colors.accent,
                    modifier = Modifier.clickable { onOpenLegalDoc("terms") },
                )
                Text(" and ", fontSize = 12.sp, color = colors.textSecondary)
                Text(
                    text = "Privacy Policy",
                    fontSize = 12.sp,
                    color = colors.accent,
                    modifier = Modifier.clickable { onOpenLegalDoc("privacy") },
                )
            }
        }
    }
}

@Composable
fun ConsentAndRiskScreen(
    localOnlyMode: Boolean,
    onAccepted: (isAdult: Boolean, acceptedTerms: Boolean, analyticsOptIn: Boolean, crashOptIn: Boolean) -> Unit,
    onOpenLegalDoc: (String) -> Unit,
) {
    val colors = TracerThemeTokens.colors
    var step by remember { mutableIntStateOf(0) }
    var isAdult by remember { mutableStateOf(false) }
    var acceptedTerms by remember { mutableStateOf(false) }
    var analyticsOptIn by remember { mutableStateOf(false) } // Off by default
    var crashOptIn by remember { mutableStateOf(false) } // Off by default

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        if (step == 0) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "Before you start",
                    fontFamily = GeistFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 24.sp,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (localOnlyMode) {
                        "Local-only mode keeps all trade logs and screenshots strictly on your device."
                    } else {
                        "Confirm eligibility and review optional diagnostics preferences."
                    },
                    fontSize = 15.sp,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(20.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isAdult = !isAdult }
                        .padding(vertical = 8.dp)
                        .testTag("consent_adult_row"),
                ) {
                    Checkbox(
                        checked = isAdult,
                        onCheckedChange = { isAdult = it },
                        colors = CheckboxDefaults.colors(checkedColor = colors.accent),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("I am 18 years or older", fontSize = 15.sp, color = colors.textPrimary)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { acceptedTerms = !acceptedTerms }
                        .padding(vertical = 8.dp)
                        .testTag("consent_terms_row"),
                ) {
                    Checkbox(
                        checked = acceptedTerms,
                        onCheckedChange = { acceptedTerms = it },
                        colors = CheckboxDefaults.colors(checkedColor = colors.accent),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("I agree to the Terms and Privacy Policy", fontSize = 15.sp, color = colors.textPrimary)
                    Row {
                        Text(
                            "Read Terms",
                            fontSize = 13.sp,
                            color = colors.accent,
                            modifier = Modifier.clickable { onOpenLegalDoc("terms") },
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(
                            "Read Privacy Policy",
                            fontSize = 13.sp,
                            color = colors.accent,
                            modifier = Modifier.clickable { onOpenLegalDoc("privacy") },
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            HairlineDivider()
            Spacer(Modifier.height(16.dp))

            Text(
                text = "OPTIONAL DIAGNOSTICS (OFF BY DEFAULT)",
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Usage events", fontSize = 15.sp, color = colors.textPrimary)
                    Text("Event names only. Zero trade contents, notes, or balances.", fontSize = 13.sp, color = colors.textSecondary)
                }
                Switch(checked = analyticsOptIn, onCheckedChange = { analyticsOptIn = it })
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Crash reports", fontSize = 15.sp, color = colors.textPrimary)
                    Text("Helps fix stability bugs without attaching personal records.", fontSize = 13.sp, color = colors.textSecondary)
                }
                Switch(checked = crashOptIn, onCheckedChange = { crashOptIn = it })
            }
            Spacer(Modifier.height(16.dp))
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { step = 1 },
                enabled = isAdult && acceptedTerms,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("consent_continue_button"),
            ) {
                Text("Continue", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        } else {
            Text(
                text = LegalDocuments.riskDisclosure.title,
                fontFamily = GeistFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 22.sp,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = LegalDocuments.riskDisclosure.body,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = colors.textPrimary,
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onAccepted(isAdult, acceptedTerms, analyticsOptIn, crashOptIn) },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("risk_disclosure_understand_button"),
            ) {
                Text("I understand", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
fun OnboardingScreen(
    onComplete: (currency: String, startingBalance: Double, defaultInstrument: String, defaultRiskPct: Double) -> Unit,
    onLoadSampleData: () -> Unit,
) {
    val colors = TracerThemeTokens.colors
    var step by remember { mutableIntStateOf(0) }
    var currency by remember { mutableStateOf("USD") }
    var balanceText by remember { mutableStateOf("10000") }
    var defaultInstrument by remember { mutableStateOf("EURUSD") }
    var riskPct by remember { mutableDoubleStateOf(1.0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Text(
            text = "STEP ${step + 1} OF 3",
            fontSize = 11.sp,
            letterSpacing = 0.8.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(8.dp))

        when (step) {
            0 -> {
                Text(
                    text = "Account currency & balance",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Text("Used as the default starting point for position sizing.", fontSize = 15.sp, color = colors.textSecondary)
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("USD", "EUR", "GBP", "ZAR").forEach { cur ->
                        val selected = currency == cur
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.accent else colors.surface)
                                .border(1.dp, if (selected) colors.accent else colors.hairline, RoundedCornerShape(10.dp))
                                .clickable { currency = cur },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cur,
                                style = TracerTextStyles.mono15,
                                color = if (selected) colors.onAccent else colors.textPrimary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Starting balance") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            1 -> {
                Text(
                    text = "Primary instrument",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Text("Remembered for quick trade entry and sizing.", fontSize = 15.sp, color = colors.textSecondary)
                Spacer(Modifier.height(20.dp))
                val choices = listOf("EURUSD", "GBPUSD", "USDJPY", "XAUUSD", "US30", "BTCUSDT", "AAPL")
                choices.chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { sym ->
                            val selected = defaultInstrument == sym
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.accent else colors.surface)
                                    .border(1.dp, if (selected) colors.accent else colors.hairline, RoundedCornerShape(10.dp))
                                    .clickable { defaultInstrument = sym },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = sym,
                                    style = TracerTextStyles.mono15,
                                    color = if (selected) colors.onAccent else colors.textPrimary,
                                )
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            else -> {
                Text(
                    text = "Default risk per trade",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Text("You can override this on any trade or switch to fixed currency risk.", fontSize = 15.sp, color = colors.textSecondary)
                Spacer(Modifier.height(24.dp))
                Text(
                    text = String.format(java.util.Locale.US, "%.1f%%", riskPct),
                    style = TracerTextStyles.mono40,
                    color = colors.accent,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.5, 1.0, 1.5, 2.0).forEach { pct ->
                        val selected = kotlin.math.abs(riskPct - pct) < 0.05
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.accent else colors.surface)
                                .border(1.dp, if (selected) colors.accent else colors.hairline, RoundedCornerShape(10.dp))
                                .clickable { riskPct = pct },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "$pct%",
                                style = TracerTextStyles.mono15,
                                color = if (selected) colors.onAccent else colors.textPrimary,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        TextButton(
            onClick = onLoadSampleData,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("onboarding_sample_data_button"),
        ) {
            Text("Try with sample data (60 demo trades)", color = colors.textSecondary)
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                if (step < 2) step++
                else onComplete(currency, balanceText.toDoubleOrNull() ?: 10_000.0, defaultInstrument, riskPct)
            },
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("onboarding_next_button"),
        ) {
            Text(
                text = if (step < 2) "Next" else "Open Tracer",
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
            )
        }
    }
}

@Composable
fun AppLockScreen(
    onVerifyPin: (String) -> Boolean,
) {
    val colors = TracerThemeTokens.colors
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        TracerLogoGlyph(size = 40.dp, color = colors.textPrimary)
        Spacer(Modifier.height(20.dp))
        Text("Enter PIN", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
        Spacer(Modifier.height(12.dp))
        Text(
            text = "•".repeat(pin.length).padEnd(4, '○'),
            style = TracerTextStyles.mono24,
            color = if (error) colors.loss else colors.textPrimary,
        )
        if (error) {
            Spacer(Modifier.height(8.dp))
            Text("Incorrect PIN", fontSize = 13.sp, color = colors.loss)
        }
        Spacer(Modifier.height(24.dp))
        listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("CLR", "0", "DEL"),
        ).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(0.75f).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { key ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                            .clickable {
                                error = false
                                when (key) {
                                    "CLR" -> pin = ""
                                    "DEL" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                    else -> {
                                        if (pin.length < 4) {
                                            pin += key
                                            if (pin.length == 4) {
                                                if (!onVerifyPin(pin)) {
                                                    error = true
                                                    pin = ""
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(key, style = TracerTextStyles.mono17, color = colors.textPrimary)
                    }
                }
            }
        }
    }
}
