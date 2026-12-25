package ru.alexeyrulev.bonuscards.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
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

/** Полноэкранный показ карты для сканирования (белый экран, крупный штрихкод). */
@Composable
fun ViewerOverlay(
    card: Card,
    onClose: () -> Unit,
    onToggleFav: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember(card.id) { mutableStateOf(false) }
    KeepScreenOn()
    KeepScreenBright()
    BackHandler(onBack = onClose)
    val resolved = remember(card.number, card.format) { BarcodeResolver.resolveForDisplay(card) }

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
                    Spacer(Modifier.height(12.dp))
                    ViewerBarcode(
                        resolved = resolved,
                        modifier = Modifier
                            .widthIn(max = if (resolved.isQr()) 460.dp else 680.dp)
                            .fillMaxWidth(),
                    )
                    Spacer(Modifier.height(14.dp))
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
                        text = "Экран станет ярче и не погаснет, пока карта открыта. Поднесите штрихкод к сканеру.",
                        color = Color(0xFF8A8F9E),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 14.dp).widthIn(max = 300.dp),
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

private fun ResolveResult.isQr(): Boolean = this is ResolveResult.Ok && format == "QR"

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
