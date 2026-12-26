package ru.alexeyrulev.bonuscards.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.alexeyrulev.bonuscards.core.Card
import ru.alexeyrulev.bonuscards.core.CardFilter
import ru.alexeyrulev.bonuscards.core.CardSort
import ru.alexeyrulev.bonuscards.core.cardSortLabel
import ru.alexeyrulev.bonuscards.core.favoritesFilterLabel
import ru.alexeyrulev.bonuscards.core.formatNumberDots
import ru.alexeyrulev.bonuscards.core.subtitleText

@Composable
fun MainScreen(
    totalCards: Int,
    visibleCards: List<Card>,
    query: String,
    onQueryChange: (String) -> Unit,
    activeFilter: CardFilter,
    favoritesCount: Int,
    onFilterChange: (CardFilter) -> Unit,
    sort: CardSort,
    onSortChange: (CardSort) -> Unit,
    onAdd: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenCard: (String) -> Unit,
    onLongPressCard: (String) -> Unit,
    onToggleFav: (String) -> Unit,
    storageNotice: String? = null,
) {
    Box(modifier = Modifier.fillMaxSize().background(BgColor)) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 150.dp),
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                TopBar(totalCards = totalCards, favoritesCount = favoritesCount, onOpenMenu = onOpenMenu)
            }
            if (!storageNotice.isNullOrBlank()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    StorageNoticeCard(storageNotice)
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                SearchField(query = query, onQueryChange = onQueryChange)
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                FilterRow(
                    activeFilter = activeFilter,
                    favoritesCount = favoritesCount,
                    onFilterChange = onFilterChange,
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                SortRow(sort = sort, onSortChange = onSortChange)
            }
            if (visibleCards.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(
                        totalCards = totalCards,
                        query = query,
                        activeFilter = activeFilter,
                        onAdd = onAdd,
                    )
                }
            } else {
                items(items = visibleCards, key = { it.id }) { card ->
                    CardTile(
                        card = card,
                        onOpen = { onOpenCard(card.id) },
                        onLongPress = { onLongPressCard(card.id) },
                        onToggleFav = { onToggleFav(card.id) },
                    )
                }
            }
        }

        // Плавающая кнопка «Добавить карту»
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(end = 18.dp, bottom = 20.dp)
                .size(60.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(GradientStart, GradientEnd)))
                .clickable(role = Role.Button, onClick = onAdd)
                .semantics { contentDescription = "Добавить карту" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun TopBar(totalCards: Int, favoritesCount: Int, onOpenMenu: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandLogo()
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Бонусные карты",
                    color = TextColor,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitleText(totalCards, favoritesCount),
                    color = MutedColor,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        RoundIconButton(
            icon = Icons.Default.MoreVert,
            contentDescription = "Меню",
            onClick = onOpenMenu,
        )
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        singleLine = true,
        textStyle = TextStyle(color = TextColor, fontSize = 15.sp, fontWeight = FontWeight.Normal),
        cursorBrush = SolidColor(AccentColor),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(SurfaceColor)
                    .border(1.dp, if (query.isNotEmpty()) AccentColor.copy(alpha = 0.55f) else BorderColor, shape)
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MutedColor,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Поиск по магазину, номеру или заметке",
                            color = FaintColor,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { onQueryChange("") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Очистить поиск",
                            tint = MutedColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        },
    )
}

/** Строка сортировки: по названию, недавние (по дате добавления), частые (по частоте открытия). */
@Composable
private fun SortRow(sort: CardSort, onSortChange: (CardSort) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "⇅",
            color = MutedColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(end = 8.dp).semantics { contentDescription = "Сортировка" },
        )
        Row(
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CardSort.values().forEach { option ->
                PillButton(
                    text = cardSortLabel(option),
                    active = sort == option,
                    onClick = { onSortChange(option) },
                )
            }
        }
    }
}

@Composable
private fun FilterRow(
    activeFilter: CardFilter,
    favoritesCount: Int,
    onFilterChange: (CardFilter) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PillButton(text = "Все", active = activeFilter == CardFilter.ALL, onClick = { onFilterChange(CardFilter.ALL) })
        PillButton(
            text = favoritesFilterLabel(favoritesCount),
            active = activeFilter == CardFilter.FAV,
            onClick = { onFilterChange(CardFilter.FAV) },
        )
        if (favoritesCount > 0) {
            PillButton(
                text = "☆ Прочие",
                active = activeFilter == CardFilter.OTHER,
                onClick = { onFilterChange(CardFilter.OTHER) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CardTile(
    card: Card,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onToggleFav: () -> Unit,
) {
    val base = hexColor(card.color)
    val shape = RoundedCornerShape(20.dp)
    val favLabel = if (card.fav) "Убрать «${card.name}» из избранного" else "Добавить «${card.name}» в избранное"
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 122.dp)
            .clip(shape)
            .combinedClickable(
                role = Role.Button,
                onClick = onOpen,
                onLongClick = onLongPress,
            )
            .semantics {
                contentDescription = "${card.name}. Открыть карту для сканирования. Долгое нажатие — быстрые действия"
            },
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(shadeColor(base, 6f), shadeColor(base, -26f)),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.26f), Color.Transparent),
                    center = Offset(size.width, 0f),
                    radius = size.width * 1.15f,
                ),
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f)),
                    startY = size.height * 0.45f,
                    endY = size.height,
                ),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 46.dp, bottom = 14.dp),
        ) {
            Text(
                text = card.name,
                color = Color.White,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 19.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 26.dp),
            )
            Text(
                text = formatNumberDots(card.number),
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 12.5.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
            if (card.note.isNotEmpty()) {
                Text(
                    text = card.note,
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onToggleFav)
                .semantics { contentDescription = favLabel },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = if (card.fav) 0.28f else 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (card.fav) "★" else "☆",
                    color = if (card.fav) Color(0xFFFFD75E) else Color.White.copy(alpha = 0.85f),
                    fontSize = 17.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }
}

@Composable
private fun StorageNoticeCard(text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DangerColor.copy(alpha = 0.14f))
            .border(1.dp, DangerColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            text = "Хранилище",
            color = DangerColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = text,
            color = TextColor,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun EmptyState(totalCards: Int, query: String, activeFilter: CardFilter, onAdd: () -> Unit) {
    val title: String
    val text: String
    val showAdd: Boolean
    when {
        totalCards == 0 -> {
            title = "Пока нет карт"
            text = "Добавьте первую бонусную карту — она будет всегда под рукой и заработает без интернета."
            showAdd = true
        }
        query.isNotBlank() -> {
            title = "Ничего не найдено"
            text = "Попробуйте изменить запрос — искать можно по названию магазина, заметке или номеру карты."
            showAdd = false
        }
        activeFilter == CardFilter.FAV -> {
            title = "В избранном пусто"
            text = "Нажмите на звёздочку на карточке — и она закрепится вверху списка."
            showAdd = false
        }
        activeFilter == CardFilter.OTHER -> {
            title = "В «Прочих» пусто"
            text = "Все ваши карты в избранном. Посмотрите раздел «Избранное» или добавьте карту без звёздочки."
            showAdd = false
        }
        else -> {
            title = "Здесь пока пусто"
            text = "Добавьте карту или измените запрос — список обновится сам."
            showAdd = totalCards == 0
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 36.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(74.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(AccentColor.copy(alpha = 0.25f), Accent2Color.copy(alpha = 0.25f)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            BarcodeCardIcon(modifier = Modifier.size(38.dp), color = Accent2Color, strokeWidth = 1.8f)
        }
        Text(
            text = title,
            color = TextColor,
            fontSize = 19.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(top = 14.dp),
        )
        Text(
            text = text,
            color = MutedColor,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp).fillMaxWidth(0.9f),
        )
        if (showAdd) {
            GradientButton(text = "Добавить карту", onClick = onAdd)
        }
    }
}
