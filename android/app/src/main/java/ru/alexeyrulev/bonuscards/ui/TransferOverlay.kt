package ru.alexeyrulev.bonuscards.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.alexeyrulev.bonuscards.core.cardsCountText

/** Сколько держится один QR-кадр, прежде чем смениться следующим. */
const val TRANSFER_FRAME_DELAY_MS = 1500L

/**
 * Экран отправителя: показывает QR-код со всеми картами (резервную копию).
 * Если все карты не помещаются в один QR, кадры автоматически чередуются,
 * а приёмник на другом телефоне собирает их в любом порядке.
 */
@Composable
fun TransferOverlay(
    frames: List<String>,
    cardCount: Int,
    onClose: () -> Unit,
) {
    KeepScreenOn()
    KeepScreenBright()
    BackHandler(onBack = onClose)

    var frameIndex by remember(frames) { mutableIntStateOf(0) }
    LaunchedEffect(frames) {
        frameIndex = 0
        if (frames.size > 1) {
            while (true) {
                delay(TRANSFER_FRAME_DELAY_MS)
                frameIndex = (frameIndex + 1) % frames.size
            }
        }
    }
    val safeIndex = frameIndex.coerceIn(0, (frames.size - 1).coerceAtLeast(0))
    val currentFrame = frames.getOrNull(safeIndex)

    Box(modifier = Modifier.fillMaxSize().background(Color.White)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally,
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
                    contentDescription = "Закрыть перенос",
                    onClick = onClose,
                    visualSize = 44.dp,
                    background = Color.Black.copy(alpha = 0.06f),
                    borderColor = null,
                    tint = Color(0xFF111111),
                    iconSize = 22.dp,
                )
                Text(
                    text = "Перенос карт",
                    color = Color(0xFF0B0D12),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                // Компенсатор ширины кнопки закрытия, чтобы заголовок был по центру.
                Spacer(Modifier.width(50.dp))
            }

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val viewportHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = viewportHeight)
                        .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "На другом телефоне откройте «Меню → Принять карты по QR-коду» и наведите камеру.",
                        color = Color(0xFF3B4252),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 420.dp).padding(bottom = 14.dp),
                    )
                    Box(
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White)
                            .border(1.dp, Color(0xFFE1E5EF), RoundedCornerShape(20.dp))
                            .padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (currentFrame != null) {
                            TransferQr(frame = currentFrame, modifier = Modifier.fillMaxWidth())
                        } else {
                            Text(
                                text = "Нет карт для переноса",
                                color = Color(0xFF5C6373),
                                fontSize = 15.sp,
                                modifier = Modifier.padding(vertical = 60.dp),
                            )
                        }
                    }
                    if (currentFrame != null) {
                        if (frames.size > 1) {
                            Text(
                                text = "Кадр ${safeIndex + 1} из ${frames.size}",
                                color = Color(0xFF0B0D12),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 14.dp),
                            )
                            if (frames.size <= 12) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 8.dp),
                                ) {
                                    repeat(frames.size) { index ->
                                        Box(
                                            modifier = Modifier
                                                .size(if (index == safeIndex) 9.dp else 6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (index == safeIndex) Color(0xFF6D5EFC)
                                                    else Color(0xFFD5D9E4),
                                                ),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Кадры сменяются автоматически. Держите камеру на экране, пока перенос не завершится.",
                                color = Color(0xFF5C6373),
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 360.dp).padding(top = 8.dp),
                            )
                        } else {
                            Text(
                                text = "Один QR-код · ${cardsCountText(cardCount)}",
                                color = Color(0xFF0B0D12),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 14.dp),
                            )
                            Text(
                                text = "Наведите камеру второго телефона и держите, пока не появится сообщение о переносе.",
                                color = Color(0xFF5C6373),
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 360.dp).padding(top = 8.dp),
                            )
                        }
                        Text(
                            text = "Экран не погаснет и яркость повышена, пока открыт перенос. Данные передаются напрямую с телефона на телефон, без интернета.",
                            color = Color(0xFF8A8F9E),
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 360.dp).padding(top = 14.dp),
                        )
                    }
                }
            }
        }
    }
}
