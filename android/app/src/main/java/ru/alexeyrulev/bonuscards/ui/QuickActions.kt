package ru.alexeyrulev.bonuscards.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.alexeyrulev.bonuscards.core.Card
import ru.alexeyrulev.bonuscards.core.formatNumberDots

/** Быстрые действия по долгому нажатию на карточке: избранное, редактировать, удалить. */
@Composable
fun CardQuickActionsOverlay(
    card: Card,
    onDismiss: () -> Unit,
    onToggleFav: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val scrimInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.58f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = scrimInteraction, indication = null, onClick = onDismiss),
        )
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = SurfaceColor,
            border = BorderStroke(1.dp, BorderColor),
            shadowElevation = 24.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 16.dp),
            ) {
                Text(
                    text = card.name,
                    color = TextColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = formatNumberDots(card.number),
                    color = MutedColor,
                    fontSize = 12.5.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Spacer(Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Surface2Color)
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp)),
                ) {
                    QuickAction(
                        symbol = if (card.fav) "★" else "☆",
                        title = if (card.fav) "Убрать из избранного" else "В избранное",
                        onClick = onToggleFav,
                    )
                    HorizontalDivider(color = BorderColor, thickness = 1.dp, modifier = Modifier.padding(horizontal = 14.dp))
                    QuickAction(
                        symbol = "✎",
                        title = "Редактировать",
                        onClick = onEdit,
                    )
                    HorizontalDivider(color = BorderColor, thickness = 1.dp, modifier = Modifier.padding(horizontal = 14.dp))
                    QuickAction(
                        symbol = "×",
                        title = "Удалить",
                        danger = true,
                        onClick = onDelete,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickAction(symbol: String, title: String, onClick: () -> Unit, danger: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (danger) DangerColor.copy(alpha = 0.16f) else AccentColor.copy(alpha = 0.16f))
                .border(
                    1.dp,
                    if (danger) DangerColor.copy(alpha = 0.35f) else AccentColor.copy(alpha = 0.35f),
                    RoundedCornerShape(11.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = symbol,
                color = if (danger) DangerColor else Accent2Color,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 20.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            color = if (danger) DangerColor else TextColor,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Результат сканирования чужой карты: номер можно посмотреть и скопировать, запись не создаётся. */
@Composable
fun ScanResultOverlay(value: String, onDismiss: () -> Unit, onCopy: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceColor,
        titleContentColor = TextColor,
        textContentColor = SecondaryTextColor,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Код распознан", fontWeight = FontWeight.ExtraBold, fontSize = 19.sp) },
        text = {
            Column {
                Text(
                    text = "Карта не добавлена в список. Можно скопировать номер или закрыть окно.",
                    color = MutedColor,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Surface2Color)
                        .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = value,
                        color = TextColor,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCopy) {
                Text("Скопировать", color = Accent2Color, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = TextColor, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}
