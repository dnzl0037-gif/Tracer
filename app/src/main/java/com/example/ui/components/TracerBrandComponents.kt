package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.learn.ContextualExplainer
import com.example.ui.SyncUiStatus
import com.example.ui.theme.AnimationPreference
import com.example.ui.theme.AppMotion
import com.example.ui.theme.GeistFontFamily
import com.example.ui.theme.TracerTextStyles
import com.example.ui.theme.TracerThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun TracerLogoGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = TracerThemeTokens.colors.textPrimary,
    animateDraw: Boolean = false,
    loopBusy: Boolean = false,
    driftSpeedLines: Boolean = false,
    animationPreference: AnimationPreference = AnimationPreference.FULL,
    onDrawComplete: () -> Unit = {},
) {
    val effectiveAnimate = animateDraw && animationPreference == AnimationPreference.FULL
    val zigzagProgress = remember { Animatable(if (effectiveAnimate) 0f else 1f) }
    val arrowProgress = remember { Animatable(if (effectiveAnimate) 0f else 1f) }
    val line1Progress = remember { Animatable(if (effectiveAnimate) 0f else 1f) }
    val line2Progress = remember { Animatable(if (effectiveAnimate) 0f else 1f) }

    LaunchedEffect(effectiveAnimate, loopBusy) {
        if (loopBusy && animationPreference != AnimationPreference.OFF) {
            while (true) {
                zigzagProgress.snapTo(0f)
                arrowProgress.snapTo(0f)
                line1Progress.snapTo(0f)
                line2Progress.snapTo(0f)
                zigzagProgress.animateTo(1f, tween(600, easing = AppMotion.EaseInOutCubic))
                arrowProgress.animateTo(1f, tween(180, easing = AppMotion.EaseOutCubic))
                launch { line1Progress.animateTo(1f, tween(200, easing = AppMotion.EaseOutCubic)) }
                delay(80)
                line2Progress.animateTo(1f, tween(200, easing = AppMotion.EaseOutCubic))
                delay(300)
            }
        } else if (effectiveAnimate) {
            zigzagProgress.snapTo(0f)
            arrowProgress.snapTo(0f)
            line1Progress.snapTo(0f)
            line2Progress.snapTo(0f)
            zigzagProgress.animateTo(1f, tween(AppMotion.LOGO_ZIGZAG_MS, easing = AppMotion.EaseInOutCubic))
            arrowProgress.animateTo(1f, tween(AppMotion.LOGO_ARROW_MS, easing = AppMotion.EaseOutCubic))
            launch { line1Progress.animateTo(1f, tween(AppMotion.LOGO_SPEED_LINE_MS, easing = AppMotion.EaseOutCubic)) }
            delay(AppMotion.LOGO_SPEED_GAP_MS.toLong())
            line2Progress.animateTo(1f, tween(AppMotion.LOGO_SPEED_LINE_MS, easing = AppMotion.EaseOutCubic))
            delay(AppMotion.LOGO_HOLD_MS.toLong())
            onDrawComplete()
        } else {
            zigzagProgress.snapTo(1f)
            arrowProgress.snapTo(1f)
            line1Progress.snapTo(1f)
            line2Progress.snapTo(1f)
            if (animateDraw) onDrawComplete()
        }
    }

    val driftPx = if (driftSpeedLines && animationPreference != AnimationPreference.OFF) {
        val inf = rememberInfiniteTransition(label = "drift")
        val d by inf.animateFloat(
            initialValue = 0f,
            targetValue = 4f,
            animationSpec = infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "driftVal",
        )
        d
    } else 0f

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Tracer logo" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val strokePx = w * 0.095f

        fun sx(v: Float) = ((v - 22f) / 64f) * w
        fun sy(v: Float) = ((v - 24f) / 64f) * h

        val zigzagPath = Path().apply {
            moveTo(sx(29f), sy(65f))
            lineTo(sx(45f), sy(47f))
            lineTo(sx(54f), sy(56f))
            lineTo(sx(77f), sy(32f))
        }
        val arrowPath = Path().apply {
            moveTo(sx(65f), sy(32f))
            lineTo(sx(77f), sy(32f))
            lineTo(sx(77f), sy(44f))
        }

        val pm = PathMeasure()
        val dst = Path()

        pm.setPath(zigzagPath, false)
        dst.reset()
        pm.getSegment(0f, pm.length * zigzagProgress.value, dst, true)
        drawPath(
            path = dst,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        if (arrowProgress.value > 0.01f) {
            pm.setPath(arrowPath, false)
            dst.reset()
            pm.getSegment(0f, pm.length * arrowProgress.value, dst, true)
            drawPath(
                path = dst,
                color = color,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        val driftOffset = (driftPx / 24f) * (w * 0.16f)
        if (line1Progress.value > 0.01f) {
            val p = line1Progress.value
            val start = Offset(sx(37f) - (1f - p) * w * 0.1f + driftOffset, sy(74f) + (1f - p) * h * 0.1f - driftOffset)
            val end = Offset(
                start.x + (sx(48f) - sx(37f)) * p,
                start.y + (sy(63f) - sy(74f)) * p,
            )
            drawLine(color, start, end, strokeWidth = strokePx * 0.92f, cap = StrokeCap.Round)
        }

        if (line2Progress.value > 0.01f) {
            val p = line2Progress.value
            val start = Offset(sx(53f) - (1f - p) * w * 0.1f + driftOffset, sy(75f) + (1f - p) * h * 0.1f - driftOffset)
            val end = Offset(
                start.x + (sx(65f) - sx(53f)) * p,
                start.y + (sy(63f) - sy(75f)) * p,
            )
            drawLine(color, start, end, strokeWidth = strokePx * 0.92f, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun TracerSyncIcon(
    status: SyncUiStatus,
    onRetry: () -> Unit,
) {
    val colors = TracerThemeTokens.colors
    val icon = when (status) {
        SyncUiStatus.IDLE -> Icons.Outlined.CloudQueue
        SyncUiStatus.SYNCING -> Icons.Outlined.CloudSync
        SyncUiStatus.DONE -> Icons.Outlined.CloudDone
        SyncUiStatus.ERROR -> Icons.Outlined.CloudOff
    }
    val tint = when (status) {
        SyncUiStatus.ERROR -> colors.warning
        SyncUiStatus.DONE -> colors.profit
        else -> colors.textSecondary
    }
    IconButton(onClick = onRetry) {
        Icon(
            imageVector = icon,
            contentDescription = "Sync status: ${status.name.lowercase()}",
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun InfoExplainerButton(
    explainerKey: String,
    onOpenExplainer: (String) -> Unit,
) {
    val colors = TracerThemeTokens.colors
    IconButton(
        onClick = { onOpenExplainer(explainerKey) },
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = "Explain $explainerKey",
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TracerExplainerSheet(
    explainer: ContextualExplainer,
    onDismiss: () -> Unit,
    onLearnMore: (String) -> Unit,
) {
    val colors = TracerThemeTokens.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(
                text = explainer.title,
                fontFamily = GeistFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = explainer.definition,
                fontFamily = GeistFontFamily,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.raisedSurface)
                    .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            ) {
                Column {
                    Text(
                        text = "FORMULA",
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = explainer.formula,
                        style = TracerTextStyles.mono13,
                        color = colors.accent,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "WORKED EXAMPLE",
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = explainer.workedExample,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "WHAT IT DOES NOT TELL YOU",
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.warning,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = explainer.whatItDoesNotTellYou,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = colors.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = {
                    onDismiss()
                    onLearnMore(explainer.lessonId)
                }) {
                    Text("Learn more", color = colors.accent, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun TracerCustomNumericKeypad(
    currentValue: String,
    tickSize: Double = 0.0001,
    lastValue: String? = null,
    hapticsEnabled: Boolean = true,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    val colors = TracerThemeTokens.colors
    val view = LocalView.current

    fun tick() {
        if (hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.raisedSurface, RoundedCornerShape(10.dp))
            .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
            .padding(8.dp),
    ) {
        // Quick adjustment row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "-tick" to {
                    val v = (currentValue.toDoubleOrNull() ?: 0.0) - tickSize
                    if (v > 0) String.format(Locale.US, "%.5f", v).trimEnd('0').trimEnd('.') else currentValue
                },
                "+tick" to {
                    val v = (currentValue.toDoubleOrNull() ?: 0.0) + tickSize
                    String.format(Locale.US, "%.5f", v).trimEnd('0').trimEnd('.')
                },
                "x2" to {
                    val v = (currentValue.toDoubleOrNull() ?: 0.0) * 2.0
                    if (v > 0) String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.') else currentValue
                },
                "1/2" to {
                    val v = (currentValue.toDoubleOrNull() ?: 0.0) / 2.0
                    if (v > 0) String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.') else currentValue
                },
                "Last" to { lastValue?.takeIf { it.isNotBlank() } ?: currentValue },
            ).forEach { (label, transform) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.hairline, RoundedCornerShape(8.dp))
                        .clickable {
                            tick()
                            onValueChange(transform())
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = TracerTextStyles.mono13, color = colors.accent)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf(".", "0", "DEL"),
        )
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                row.forEach { key ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surface)
                            .clickable {
                                tick()
                                when (key) {
                                    "DEL" -> onValueChange(if (currentValue.isNotEmpty()) currentValue.dropLast(1) else "")
                                    "." -> if (!currentValue.contains(".")) {
                                        onValueChange(if (currentValue.isEmpty()) "0." else "$currentValue.")
                                    }
                                    else -> onValueChange(currentValue + key)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = key,
                            style = TracerTextStyles.mono17,
                            color = if (key == "DEL") colors.textSecondary else colors.textPrimary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.accent)
                .clickable {
                    tick()
                    onDone()
                },
            contentAlignment = Alignment.Center,
        ) {
            Text("Done", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.onAccent)
        }
    }
}

object TracerFormatters {
    fun formatR(r: Double?): String {
        if (r == null) return "N/A"
        return String.format(Locale.US, "%+.2fR", r)
    }

    fun formatSignedCurrency(amount: Double?, symbol: String, hideBalances: Boolean): String {
        if (hideBalances) return "$symbol••••"
        if (amount == null) return "$symbol--"
        val sign = if (amount >= 0) "+" else "-"
        return String.format(Locale.US, "%s%s%.2f", sign, symbol, kotlin.math.abs(amount))
    }

    fun formatBalance(amount: Double, symbol: String, hideBalances: Boolean): String {
        if (hideBalances) return "$symbol••••"
        return String.format(Locale.US, "%s%,.2f", symbol, amount)
    }
}

@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = TracerThemeTokens.colors.hairline,
    )
}
