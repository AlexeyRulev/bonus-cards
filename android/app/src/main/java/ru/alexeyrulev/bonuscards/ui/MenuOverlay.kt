package ru.alexeyrulev.bonuscards.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.alexeyrulev.bonuscards.core.menuStatsText

/** Меню: перенос по QR, экспорт и импорт резервной копии, сведения о приватности. */
@Composable
fun MenuOverlay(
    totalCards: Int,
    favoritesCount: Int,
    versionLabel: String,
    onClose: () -> Unit,
    onTransfer: () -> Unit,
    onReceive: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val scrimInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = scrimInteraction, indication = null, onClick = onClose),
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
                    .verticalScroll(rememberScrollState())
                    .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Меню",
                        color = TextColor,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f),
                    )
                    RoundIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Закрыть",
                        onClick = onClose,
                        visualSize = 38.dp,
                        iconSize = 18.dp,
                    )
                }

                Text(
                    text = menuStatsText(totalCards, favoritesCount),
                    color = Color(0xFFC3CADB),
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 14.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Surface2Color)
                        .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Surface2Color)
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp)),
                ) {
                    MenuAction(
                        symbol = "▦",
                        title = "Передать на другой телефон",
                        subtitle = "Показать QR-код со всеми картами",
                        onClick = onTransfer,
                    )
                    HorizontalDivider(color = BorderColor, thickness = 1.dp, modifier = Modifier.padding(horizontal = 14.dp))
                    MenuAction(
                        symbol = "◎",
                        title = "Принять карты по QR-коду",
                        subtitle = "Отсканировать QR-код с другого телефона",
                        onClick = onReceive,
                    )
                }

                Column(
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Surface2Color)
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp)),
                ) {
                    MenuAction(
                        symbol = "↓",
                        title = "Экспорт карт",
                        subtitle = "Сохранить резервную копию в файл",
                        onClick = onExport,
                    )
                    HorizontalDivider(color = BorderColor, thickness = 1.dp, modifier = Modifier.padding(horizontal = 14.dp))
                    MenuAction(
                        symbol = "↑",
                        title = "Импорт карт",
                        subtitle = "Восстановить из файла резервной копии",
                        onClick = onImport,
                    )
                }

                Text(
                    text = "Карты хранятся только на этом устройстве и не передаются через интернет. Перенос по QR идёт напрямую между телефонами.",
                    color = MutedColor,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                )
                Text(
                    text = versionLabel,
                    color = Color(0xFF6C7488),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun MenuAction(symbol: String, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AccentColor.copy(alpha = 0.16f))
                .border(1.dp, AccentColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = symbol,
                color = Accent2Color,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 20.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextColor,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                color = MutedColor,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "›",
            color = Color(0xFF6C7488),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
