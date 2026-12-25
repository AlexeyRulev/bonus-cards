package ru.alexeyrulev.bonuscards.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun hexColor(hex: String, fallback: Color = AccentColor): Color {
    val s = hex.trim().removePrefix("#")
    if (s.length != 6) return fallback
    val value = s.toLongOrNull(16) ?: return fallback
    return Color(0xFF000000L or value)
}

/** Осветление/затемнение цвета, как shade() в веб-версии (процент от 255). */
fun shadeColor(color: Color, percent: Float): Color {
    val delta = percent / 100f
    return Color(
        red = (color.red + delta).coerceIn(0f, 1f),
        green = (color.green + delta).coerceIn(0f, 1f),
        blue = (color.blue + delta).coerceIn(0f, 1f),
        alpha = 1f,
    )
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visualSize: Dp = 42.dp,
    background: Color = SurfaceColor,
    tint: Color = Color(0xFFDFE4F2),
    borderColor: Color? = BorderColor,
    iconSize: Dp = 20.dp,
) {
    Box(
        modifier = modifier
            .size(visualSize + 6.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .clip(CircleShape)
                .background(background)
                .then(if (borderColor != null) Modifier.border(1.dp, borderColor, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 13.dp),
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(
                if (enabled) Brush.linearGradient(listOf(GradientStart, GradientEnd))
                else Brush.linearGradient(listOf(Color(0xFF3A3F55), Color(0xFF3A3F55))),
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, BorderColor, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = Color(0xFFDFE4F2), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

/** Круглая «пилюля» фильтра. */
@Composable
fun PillButton(text: String, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(shape)
            .background(if (active) AccentColor.copy(alpha = 0.22f) else SurfaceColor)
            .border(1.dp, if (active) AccentColor.copy(alpha = 0.7f) else BorderColor, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (active) Color.White else Color(0xFFB7BFD3),
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/** Логотип: градиентный квадрат с силуэтом карты и штрихкодом. */
@Composable
fun BrandLogo(modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(GradientStart, GradientEnd))),
        contentAlignment = Alignment.Center,
    ) {
        BarcodeCardIcon(modifier = Modifier.size(size * 0.52f), color = Color.White)
    }
}

@Composable
fun BarcodeCardIcon(modifier: Modifier = Modifier, color: Color = Color.White, strokeWidth: Float = 2f) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = strokeWidth.dp.toPx()
        val left = w * 0.08f
        val top = h * 0.20f
        val cardW = w * 0.84f
        val cardH = h * 0.60f
        drawRoundRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(cardW, cardH),
            cornerRadius = CornerRadius(w * 0.13f, w * 0.13f),
            style = Stroke(width = stroke),
        )
        val bars = listOf(0.28f, 0.40f, 0.52f, 0.68f)
        bars.forEach { fx ->
            drawLine(
                color = color,
                start = Offset(w * fx, top + cardH * 0.27f),
                end = Offset(w * fx, top + cardH * 0.73f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}
