package com.kryptx.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val BgDeep = Color(0xFF070A0F)
val BgDark = Color(0xFF0B0E14)
val CardTop = Color(0xFF1A2232)
val CardBottom = Color(0xFF101520)
val CardBorder = Color(0xFF2B384F)
val CyanGlow = Color(0xFF00D8FF)
val CyanBright = Color(0xFF7AF2FF)
val AmberGlow = Color(0xFFFF8C24)
val AmberHot = Color(0xFFFF551A)
val TextPrimary = Color(0xFFF3F7FF)
val TextMuted = Color(0xFF8C9AB3)

@Composable
fun KryptxMetallicLogo(
    size: Dp = 44.dp,
    liteMode: Boolean = false
) {
    val corner = size * 0.24f
    Box(
        modifier = Modifier
            .size(size)
            .drawBehind {
                if (!liteMode) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(CyanGlow.copy(alpha = 0.28f), Color.Transparent),
                            center = Offset(this.size.width * 0.35f, this.size.height * 0.45f),
                            radius = this.size.width * 0.85f
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(AmberGlow.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(this.size.width * 0.7f, this.size.height * 0.65f),
                            radius = this.size.width * 0.8f
                        )
                    )
                }
            }
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF232D40), Color(0xFF111622), Color(0xFF0B0E16))
                )
            )
            .border(
                width = (size * 0.038f).coerceAtLeast(1.3.dp),
                brush = Brush.linearGradient(listOf(CyanGlow, Color(0xFF405472), AmberGlow)),
                shape = RoundedCornerShape(corner)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.16f)) {
            val w = this.size.width
            val h = this.size.height

            // Metallic left vertical blade
            val leftBar = Path().apply {
                moveTo(w * 0.12f, h * 0.06f)
                lineTo(w * 0.36f, h * 0.06f)
                lineTo(w * 0.36f, h * 0.94f)
                lineTo(w * 0.12f, h * 0.94f)
                close()
            }
            drawPath(
                path = leftBar,
                brush = Brush.verticalGradient(listOf(CyanBright, CyanGlow, Color(0xFF1C6B8A)))
            )

            // Upper diagonal wing (metallic steel + electric cyan edge)
            val upperWing = Path().apply {
                moveTo(w * 0.34f, h * 0.46f)
                lineTo(w * 0.72f, h * 0.06f)
                lineTo(w * 0.94f, h * 0.06f)
                lineTo(w * 0.50f, h * 0.54f)
                lineTo(w * 0.34f, h * 0.64f)
                close()
            }
            drawPath(
                path = upperWing,
                brush = Brush.linearGradient(listOf(Color(0xFFE6F9FF), CyanGlow, Color(0xFF1F4B66)))
            )

            // Lower diagonal wing (glowing amber-orange core)
            val lowerWing = Path().apply {
                moveTo(w * 0.48f, h * 0.48f)
                lineTo(w * 0.94f, h * 0.94f)
                lineTo(w * 0.69f, h * 0.94f)
                lineTo(w * 0.38f, h * 0.59f)
                close()
            }
            drawPath(
                path = lowerWing,
                brush = Brush.linearGradient(listOf(Color(0xFFFFCF85), AmberGlow, AmberHot))
            )

            // Crisp metallic highlight streak
            drawLine(
                color = Color.White.copy(alpha = 0.75f),
                start = Offset(w * 0.15f, h * 0.08f),
                end = Offset(w * 0.15f, h * 0.90f),
                strokeWidth = w * 0.045f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun BeveledCard(
    modifier: Modifier = Modifier,
    borderBrush: Brush = Brush.linearGradient(listOf(Color(0xFF394B68), CardBorder, Color(0xFF1F2A3C))),
    glowColor: Color? = null,
    liteMode: Boolean = false,
    cornerRadius: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .drawBehind {
                if (!liteMode && glowColor != null) {
                    val cr = cornerRadius.toPx()
                    drawRoundRect(
                        color = glowColor.copy(alpha = 0.14f),
                        topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
                        size = Size(size.width + 6.dp.toPx(), size.height + 6.dp.toPx()),
                        cornerRadius = CornerRadius(cr + 3.dp.toPx())
                    )
                }
            }
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.verticalGradient(listOf(CardTop, CardBottom)))
            .border(1.2.dp, borderBrush, RoundedCornerShape(cornerRadius)),
        content = content
    )
}

@Composable
fun NeonDoubleGauge(
    valueText: String,
    label: String,
    progress: Float,
    startColor: Color,
    endColor: Color,
    labelColor: Color,
    size: Dp = 92.dp,
    liteMode: Boolean = false
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val clamped = progress.coerceIn(0.06f, 1f)
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val outerPad = 8.dp.toPx()
                val innerPad = 15.dp.toPx()
                val arcGradient = Brush.linearGradient(
                    colors = listOf(startColor, endColor),
                    start = Offset(0f, 0f),
                    end = Offset(this.size.width, this.size.height)
                )

                // Ambient glow behind ring
                if (!liteMode) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(startColor.copy(alpha = 0.22f), Color.Transparent),
                            center = center,
                            radius = this.size.width * 0.56f
                        )
                    )
                }

                // Dark outer & inner tracks
                drawArc(
                    color = Color(0xFF232E42),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(outerPad, outerPad),
                    size = Size(this.size.width - outerPad * 2, this.size.height - outerPad * 2),
                    style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color(0xFF1A2334),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(innerPad, innerPad),
                    size = Size(this.size.width - innerPad * 2, this.size.height - innerPad * 2),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )

                // Multi-pass neon outer glow
                if (!liteMode) {
                    drawArc(
                        color = startColor.copy(alpha = 0.18f),
                        startAngle = -90f,
                        sweepAngle = 360f * clamped,
                        useCenter = false,
                        topLeft = Offset(outerPad, outerPad),
                        size = Size(this.size.width - outerPad * 2, this.size.height - outerPad * 2),
                        style = Stroke(width = 13.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = endColor.copy(alpha = 0.32f),
                        startAngle = -90f,
                        sweepAngle = 360f * clamped,
                        useCenter = false,
                        topLeft = Offset(outerPad, outerPad),
                        size = Size(this.size.width - outerPad * 2, this.size.height - outerPad * 2),
                        style = Stroke(width = 8.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Bright outer core arc
                drawArc(
                    brush = arcGradient,
                    startAngle = -90f,
                    sweepAngle = 360f * clamped,
                    useCenter = false,
                    topLeft = Offset(outerPad, outerPad),
                    size = Size(this.size.width - outerPad * 2, this.size.height - outerPad * 2),
                    style = Stroke(width = 4.8.dp.toPx(), cap = StrokeCap.Round)
                )

                // Inner concentric bright neon ring
                drawArc(
                    brush = arcGradient,
                    startAngle = -90f,
                    sweepAngle = 360f * (clamped * 0.85f).coerceAtLeast(0.18f),
                    useCenter = false,
                    topLeft = Offset(innerPad, innerPad),
                    size = Size(this.size.width - innerPad * 2, this.size.height - innerPad * 2),
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Text(
                text = valueText,
                color = TextPrimary,
                fontSize = if (size >= 88.dp) 15.sp else 13.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = labelColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun GlowPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    liteMode: Boolean = false
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
            .drawBehind {
                if (!liteMode) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(CyanGlow.copy(alpha = 0.25f), AmberGlow.copy(alpha = 0.25f))
                        ),
                        topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
                        size = Size(size.width + 6.dp.toPx(), size.height + 6.dp.toPx()),
                        cornerRadius = CornerRadius(32.dp.toPx())
                    )
                }
            }
            .clip(RoundedCornerShape(29.dp))
            .background(
                Brush.horizontalGradient(
                    if (active) listOf(Color(0xFF102B3A), Color(0xFF172738), Color(0xFF281F18))
                    else listOf(Color(0xFF132230), Color(0xFF161D2A), Color(0xFF241B17))
                )
            )
            .border(
                width = 2.dp,
                brush = Brush.horizontalGradient(listOf(CyanGlow, CyanBright, AmberGlow)),
                shape = RoundedCornerShape(29.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (active) CyanBright else TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.6.sp
        )
    }
}

@Composable
fun NotchedToggleTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    liteMode: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (checked) CyanGlow else CardBorder
    Box(
        modifier = modifier
            .drawBehind {
                if (!liteMode && checked) {
                    drawRoundRect(
                        color = CyanGlow.copy(alpha = 0.16f),
                        topLeft = Offset(-2.dp.toPx(), -2.dp.toPx()),
                        size = Size(size.width + 4.dp.toPx(), size.height + 4.dp.toPx()),
                        cornerRadius = CornerRadius(18.dp.toPx())
                    )
                }
            }
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    if (checked) listOf(Color(0xFF182C3E), Color(0xFF101926))
                    else listOf(CardTop, CardBottom)
                )
            )
            .border(if (checked) 1.6.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable { onCheckedChange(!checked) }
    ) {
        // Side amber glowing notches when active (exact match to design)
        if (checked) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                    .background(AmberGlow)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(3.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp))
                    .background(AmberGlow)
            )
        }

        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (checked) CyanGlow else TextMuted,
                    modifier = Modifier.size(26.dp)
                )
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = BgDeep,
                        checkedTrackColor = CyanGlow,
                        uncheckedThumbColor = TextMuted,
                        uncheckedTrackColor = Color(0xFF232E42)
                    )
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, color = if (checked) CyanGlow else TextMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun NotchedActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    liteMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .drawBehind {
                if (!liteMode) {
                    drawRoundRect(
                        color = accent.copy(alpha = 0.14f),
                        topLeft = Offset(-2.dp.toPx(), -2.dp.toPx()),
                        size = Size(size.width + 4.dp.toPx(), size.height + 4.dp.toPx()),
                        cornerRadius = CornerRadius(18.dp.toPx())
                    )
                }
            }
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1D2230), CardBottom)))
            .border(1.4.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(3.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                .background(accent)
        )
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(26.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(subtitle, color = accent, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Text("TAP TO RUN", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun GlowStatusBadge(
    text: String,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.5.dp, accent, RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp
        )
    }
}
