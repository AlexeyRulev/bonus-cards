package ru.alexeyrulev.bonuscards.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.alexeyrulev.bonuscards.core.BarcodeResolver
import ru.alexeyrulev.bonuscards.core.Card
import ru.alexeyrulev.bonuscards.core.ResolveResult
import ru.alexeyrulev.bonuscards.core.formatNumberDots
import kotlin.math.roundToInt

/** Полноэкранный показ карты для сканирования (белый экран, крупный штрихкод). */
@Composable
fun ViewerOverlay(
    card: Card,
    onClose: () -> Unit,
    onToggleFav: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
) {
    var confirmDelete by remember(card.id) { mutableStateOf(false) }
    var zoom by remember(card.id) { mutableFloatStateOf(1f) }
    var rotation by remember(card.id) { mutableIntStateOf(0) }
    var offset by remember(card.id) { mutableStateOf(Offset.Zero) }
    KeepScreenOn()
    KeepScreenBright()
    AllowScreenRotation()
    BackHandler(onBack = onClose)
    val resolved = remember(card.number, card.format) { BarcodeResolver.resolveForDisplay(card) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextZoom = (zoom * zoomChange).coerceIn(MIN_ZOOM, MAX_ZOOM)
        zoom = nextZoom
        offset = if (nextZoom <= 1.01f) Offset.Zero else offset + panChange
    }
    val changed = zoom != 1f || rotation != 0 || offset != Offset.Zero

    Box(modifier = Modifier.fillMaxSize().background(Color.White)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                RoundIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Закрыть",
                    onClick = onClose,
                    visualSize = 44.dp,
                    background = Color.Black.copy(alpha = 0.06f),
                    borderColor = null,
                    tint = Color(0xFF111111),
                    iconSize = 22.dp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    ViewerStarButton(fav = card.fav, onClick = onToggleFav)
                    RoundIconButton(
                        icon = Icons.Default.Share,
                        contentDescription = "Поделиться номером карты",
                        onClick = onShare,
                        visualSize = 44.dp,
                        background = Color.Black.copy(alpha = 0.06f),
                        borderColor = null,
                        tint = Color(0xFF111111),
                        iconSize = 19.dp,
                    )
                    RoundIconButton(
                        icon = Icons.Default.Edit,
                        contentDescription = "Редактировать",
                        onClick = onEdit,
                        visualSize = 44.dp,
                        background = Color.Black.copy(alpha = 0.06f),
                        borderColor = null,
                        tint = Color(0xFF111111),
                        iconSize = 20.dp,
                    )
                    RoundIconButton(
                        icon = Icons.Default.Delete,
                        contentDescription = "Удалить",
                        onClick = { confirmDelete = true },
                        visualSize = 44.dp,
                        background = Color.Black.copy(alpha = 0.06f),
                        borderColor = null,
                        tint = Color(0xFFD23C3C),
                        iconSize = 20.dp,
                    )
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val viewportHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = viewportHeight)
                        .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = card.name,
                        color = Color(0xFF0B0D12),
                        fontSize = 23.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 27.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 560.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clipToBounds()
                            .transformable(state = transformState),
                        contentAlignment = Alignment.Center,
                    ) {
                        val barcodeWidth = minOf(maxWidth, if (resolved.isQr()) 460.dp else 680.dp)
                        val zoneHeight = when {
                            resolved.isQr() -> barcodeWidth * 0.78f + 32.dp
                            rotation % 2 == 1 -> barcodeWidth + 8.dp
                            else -> 216.dp
                        }
                        Box(
                            modifier = Modifier.fillMaxWidth().height(zoneHeight),
                            contentAlignment = Alignment.Center,
                        ) {
                            ViewerBarcode(
                                resolved = resolved,
                                modifier = Modifier
                                    .width(barcodeWidth)
                                    .graphicsLayer {
                                        scaleX = zoom
                                        scaleY = zoom
                                        rotationZ = rotation * 90f
                                        translationX = offset.x
                                        translationY = offset.y
                                    },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))

                    // Поворот и масштаб штрихкода: кнопки и щипок/перетаскивание на самом штрихкоде.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ViewerControlButton(
                            label = "⟳",
                            contentDescription = "Повернуть штрихкод на 90 градусов",
                            onClick = {
                                rotation = (rotation + 1) % 4
                                offset = Offset.Zero
                            },
                        )
                        ViewerControlButton(
                            label = "−",
                            contentDescription = "Уменьшить штрихкод",
                            onClick = {
                                zoom = (zoom - 0.2f).coerceAtLeast(MIN_ZOOM)
                                if (zoom <= 1.01f) offset = Offset.Zero
                            },
                        )
                        Text(
                            text = "${(zoom * 100).roundToInt()}%",
                            color = Color(0xFF5C6373),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.widthIn(min = 44.dp),
                            textAlign = TextAlign.Center,
                        )
                        ViewerControlButton(
                            label = "+",
                            contentDescription = "Увеличить штрихкод",
                            onClick = { zoom = (zoom + 0.2f).coerceAtMost(MAX_ZOOM) },
                        )
                        if (changed) {
                            ViewerControlButton(
                                label = "1:1",
                                contentDescription = "Сбросить поворот и масштаб",
                                onClick = {
                                    zoom = 1f
                                    rotation = 0
                                    offset = Offset.Zero
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = formatNumberDots(card.number),
                        color = Color(0xFF0B0D12),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        lineHeight = 25.sp,
                        letterSpacing = 1.2.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (card.note.isNotBlank()) {
                        Text(
                            text = card.note,
                            color = Color(0xFF5C6373),
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    Text(
                        text = "Экран не гаснет, яркость повышена, поворот разрешён. Щипок на штрихкоде — масштаб, ⟳ — поворот. Поднесите штрихкод к сканеру.",
                        color = Color(0xFF8A8F9E),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 12.dp).widthIn(max = 320.dp),
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = SurfaceColor,
            titleContentColor = TextColor,
            textContentColor = MutedColor,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Удалить карту?", fontWeight = FontWeight.ExtraBold, fontSize = 19.sp) },
            text = { Text("Удалить карту «${card.name}»? Это действие нельзя отменить.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) {
                    Text("Удалить", color = DangerColor, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Отмена", color = TextColor, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }
}

private const val MIN_ZOOM = 0.6f
private const val MAX_ZOOM = 3f

private fun ResolveResult.isQr(): Boolean = this is ResolveResult.Ok && format == "QR"

@Composable
private fun ViewerControlButton(label: String, contentDescription: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(Color.Black.copy(alpha = 0.06f))
            .border(1.dp, Color.Black.copy(alpha = 0.08f), RoundedCornerShape(13.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color(0xFF111111),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 20.sp,
        )
    }
}

@Composable
private fun ViewerStarButton(fav: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(50.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (fav) "Убрать из избранного" else "В избранное" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (fav) "★" else "☆",
                color = if (fav) Color(0xFFF5A300) else Color(0xFF8A8F9E),
                fontSize = 22.sp,
                lineHeight = 22.sp,
            )
        }
    }
}
