package ru.alexeyrulev.bonuscards.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.alexeyrulev.bonuscards.core.BarcodeEncoder
import ru.alexeyrulev.bonuscards.core.BarcodeResolver
import ru.alexeyrulev.bonuscards.core.CARD_COLORS
import ru.alexeyrulev.bonuscards.core.CARD_FORMATS
import ru.alexeyrulev.bonuscards.core.Card
import ru.alexeyrulev.bonuscards.core.CardDraft
import ru.alexeyrulev.bonuscards.core.DraftValidation
import ru.alexeyrulev.bonuscards.core.duplicateNumberWarning
import ru.alexeyrulev.bonuscards.core.EncodeResult
import ru.alexeyrulev.bonuscards.core.FORMAT_HINTS
import ru.alexeyrulev.bonuscards.core.FORMAT_NAMES
import ru.alexeyrulev.bonuscards.core.FormField
import ru.alexeyrulev.bonuscards.core.ResolveResult
import ru.alexeyrulev.bonuscards.core.ScannedCode
import ru.alexeyrulev.bonuscards.core.StorePreset
import ru.alexeyrulev.bonuscards.core.StorePresets
import ru.alexeyrulev.bonuscards.core.cleanNumber
import ru.alexeyrulev.bonuscards.core.formatDisplayName
import ru.alexeyrulev.bonuscards.core.formatOptionLabel
import ru.alexeyrulev.bonuscards.core.normalizeFormat
import ru.alexeyrulev.bonuscards.core.normalizeName
import ru.alexeyrulev.bonuscards.core.validateDraft

/** Начальные данные формы: новая карта или редактирование существующей. */
data class CardFormConfig(
    val editingId: String? = null,
    val fromViewer: Boolean = false,
    val name: String = "",
    val number: String = "",
    val format: String = "auto",
    val note: String = "",
    val color: String = CARD_COLORS.first().value,
    val fav: Boolean = false,
)

@Composable
fun CardFormOverlay(
    config: CardFormConfig,
    scanned: ScannedCode?,
    onScanConsumed: () -> Unit,
    onRequestScanner: () -> Unit,
    onClose: () -> Unit,
    onToast: (String) -> Unit,
    onSave: (CardDraft) -> Boolean,
    findDuplicate: (number: String) -> Card? = { null },
    saveErrorMessage: String? = null,
) {
    val isEditing = config.editingId != null

    var name by remember(config) { mutableStateOf(config.name) }
    var number by remember(config) { mutableStateOf(config.number) }
    var note by remember(config) { mutableStateOf(config.note) }
    var format by remember(config) { mutableStateOf(config.format) }
    var currentColor by remember(config) { mutableStateOf(config.color) }
    var fav by remember(config) { mutableStateOf(config.fav) }
    var nameError by remember(config) { mutableStateOf(false) }
    var numberError by remember(config) { mutableStateOf(false) }
    var currentPresetName by remember(config) {
        mutableStateOf(StorePresets.findByName(config.name)?.name)
    }

    var storeListOpen by remember(config) { mutableStateOf(false) }
    var storeShowAll by remember(config) { mutableStateOf(false) }
    var storeActive by remember(config) { mutableIntStateOf(-1) }
    var formatOpen by remember(config) { mutableStateOf(false) }

    val focusRequesterName = remember { FocusRequester() }
    val focusRequesterNumber = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    val sheetScroll = rememberScrollState()

    // Превью с небольшой задержкой, чтобы не тормозить набор номера на слабых телефонах
    var previewNumber by remember { mutableStateOf(number) }
    var previewFormat by remember { mutableStateOf(format) }
    LaunchedEffect(number, format) {
        delay(120)
        previewNumber = number
        previewFormat = format
    }

    // Результат сканирования, пришедший из оверлея камеры: номер и формат кода
    LaunchedEffect(scanned) {
        if (scanned != null) {
            number = cleanNumber(scanned.value).take(64)
            format = normalizeFormat(scanned.format)
            numberError = false
            currentPresetName = null
            storeListOpen = false
            storeShowAll = false
            formatOpen = false
            onScanConsumed()
        }
    }

    val closeLists: () -> Unit = {
        storeListOpen = false
        storeShowAll = false
        storeActive = -1
    }

    // Назад: сначала закрываем выпадающий список, потом форму.
    BackHandler {
        if (formatOpen) {
            formatOpen = false
        } else if (storeListOpen) {
            closeLists()
        } else {
            onClose()
        }
    }

    val onNameChange: (String) -> Unit = { raw ->
        val next = raw.take(40)
        name = next
        nameError = false
        formatOpen = false
        if (next.isEmpty()) {
            currentPresetName = null
            closeLists()
        } else {
            val matched = StorePresets.findByName(next)
            if (matched != null) {
                if (currentPresetName != matched.name) {
                    currentPresetName = matched.name
                    // При редактировании формат, выбранный пользователем, не меняем.
                    if (!isEditing) {
                        format = matched.format
                        currentColor = matched.color
                    }
                }
            } else if (currentPresetName != null) {
                currentPresetName = null
            }
            storeActive = -1
            storeShowAll = false
            storeListOpen = true
        }
    }

    val chooseStore: (StorePreset) -> Unit = { preset ->
        currentPresetName = preset.name
        name = preset.name
        nameError = false
        // При редактировании не меняем ни цвет, ни выбранный формат карты.
        if (!isEditing) {
            currentColor = preset.color
            format = preset.format
        }
        closeLists()
        formatOpen = false
        focusRequesterNumber.requestFocus()
    }

    val moveStoreActive: (Int) -> Unit = { delta ->
        storeShowAll = false
        storeListOpen = true
        formatOpen = false
        val list = StorePresets.filter(name)
        if (list.isEmpty()) {
            storeActive = -1
        } else {
            val current = storeActive
            storeActive = if (current < 0) {
                if (delta > 0) 0 else list.lastIndex
            } else {
                ((current + delta) % list.size + list.size) % list.size
            }
        }
    }

    val onNameKeyEvent: (KeyEvent) -> Boolean = { event ->
        if (event.type != KeyEventType.KeyDown) {
            false
        } else {
            when (event.key) {
                Key.DirectionDown -> {
                    moveStoreActive(1)
                    true
                }
                Key.DirectionUp -> {
                    moveStoreActive(-1)
                    true
                }
                Key.Enter -> {
                    if (storeListOpen && storeActive >= 0) {
                        val list = if (storeShowAll) StorePresets.all else StorePresets.filter(name)
                        list.getOrNull(storeActive)?.let { chooseStore(it) }
                        if (storeListOpen) false else true
                    } else {
                        false
                    }
                }
                Key.Escape -> {
                    if (storeListOpen) {
                        closeLists()
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }
    }

    val doSave: () -> Unit = save@{
        when (val validation = validateDraft(name, number, format)) {
            is DraftValidation.Error -> {
                if (validation.field == FormField.NAME) {
                    nameError = true
                    numberError = validation.resolved != null
                    focusRequesterName.requestFocus()
                } else {
                    numberError = true
                    focusRequesterNumber.requestFocus()
                }
                onToast(validation.message)
            }
            is DraftValidation.Ok -> {
                val resolved = validation.resolved
                if (resolved != null) {
                    val encoded = BarcodeEncoder.encode(resolved, 420, 200)
                    if (encoded is EncodeResult.Error) {
                        numberError = true
                        focusRequesterNumber.requestFocus()
                        onToast("Не удалось построить штрихкод: проверьте номер и формат")
                        return@save
                    }
                }
                val draft = CardDraft(
                    name = name,
                    number = number,
                    format = format,
                    note = note,
                    color = currentColor,
                    fav = fav,
                )
                val duplicate = findDuplicate(number)
                val editedId = config.editingId
                val saved = onSave(draft)
                if (!saved) {
                    onToast(saveErrorMessage ?: "Не удалось сохранить карту: проверьте свободное место")
                } else if (duplicate != null && duplicate.id != editedId) {
                    // Не блокируем сохранение — просто предупреждаем после успешного сохранения.
                    onToast(duplicateNumberWarning(duplicate))
                }
            }
        }
    }

    val typedStoreQuery = if (storeShowAll) "" else name.replace(Regex("\\s+"), " ").trim()
    val filteredStores = if (storeShowAll) StorePresets.all else StorePresets.filter(typedStoreQuery)

    // При открытии полного списка прокручиваем к выбранному магазину; при фильтрации — к началу
    LaunchedEffect(storeListOpen, storeShowAll, name) {
        if (!storeListOpen) return@LaunchedEffect
        if (storeShowAll) {
            val idx = StorePresets.all.indexOfFirst { it.name == currentPresetName }
            if (idx >= 0) listState.scrollToItem((idx - 2).coerceAtLeast(0)) else listState.scrollToItem(0)
        } else {
            listState.scrollToItem(0)
        }
    }
    LaunchedEffect(storeActive) {
        if (storeListOpen && storeActive >= 0 && storeActive < filteredStores.size) {
            listState.animateScrollToItem(storeActive)
        }
    }

    val previewResolved: ResolveResult? = remember(previewNumber, previewFormat) {
        if (cleanNumber(previewNumber).isEmpty()) null else BarcodeResolver.resolve(previewNumber, previewFormat)
    }

    val scrimInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .imePadding(),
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
                .fillMaxHeight(0.93f),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = SurfaceColor,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderColor),
            shadowElevation = 24.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isEditing) "Редактировать карту" else "Новая карта",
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

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(sheetScroll)
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                ) {
                    // 1. Магазин (список открывается только по стрелке или при вводе)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("Магазин", color = MutedColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(8.dp))
                        Text("выберите из списка или введите свой", color = FaintColor, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(7.dp))
                    FormTextField(
                        value = name,
                        onValueChange = onNameChange,
                        placeholder = "Начните вводить название магазина",
                        error = nameError,
                        focusRequester = focusRequesterName,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(onNext = { focusRequesterNumber.requestFocus() }),
                        onPreviewKeyEvent = onNameKeyEvent,
                        trailing = {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .clickable(role = Role.Button) {
                                        formatOpen = false
                                        if (storeListOpen && storeShowAll) {
                                            closeLists()
                                        } else {
                                            storeShowAll = true
                                            storeActive = -1
                                            storeListOpen = true
                                        }
                                    }
                                    .semantics {
                                        contentDescription = if (storeListOpen && storeShowAll) "Скрыть список магазинов" else "Открыть список магазинов"
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = MutedColor,
                                    modifier = Modifier.size(24.dp).rotate(if (storeListOpen) 180f else 0f),
                                )
                            }
                        },
                    )
                    if (storeListOpen) {
                        Spacer(Modifier.height(7.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Surface2Color)
                                .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                                .padding(5.dp),
                        ) {
                            if (filteredStores.isEmpty()) {
                                Text(
                                    text = if (typedStoreQuery.isNotEmpty()) {
                                        "Такого магазина нет в списке — карта сохранится с вашим названием."
                                    } else {
                                        "Список магазинов пуст"
                                    },
                                    color = MutedColor,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp),
                                )
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 248.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    itemsIndexed(filteredStores, key = { _, preset -> preset.name }) { index, preset ->
                                        val selected = currentPresetName == preset.name
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (index == storeActive) AccentColor.copy(alpha = 0.16f) else Color.Transparent)
                                                .clickable(role = Role.Button) { chooseStore(preset) }
                                                .padding(horizontal = 11.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(11.dp)
                                                    .clip(CircleShape)
                                                    .background(hexColor(preset.color))
                                                    .border(2.dp, BorderColor, CircleShape),
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            StoreOptionName(
                                                name = preset.name,
                                                query = typedStoreQuery,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (selected) {
                                                Text(
                                                    text = "✓",
                                                    color = Accent2Color,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 14.sp,
                                                    modifier = Modifier.padding(start = 6.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    // 2. Номер карты или штрихкод
                    Text(
                        text = "Номер карты или штрихкод",
                        color = MutedColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(7.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        FormTextField(
                            value = number,
                            onValueChange = { number = it.take(64); numberError = false },
                            placeholder = "Цифры или код со штрихкода",
                            error = numberError,
                            modifier = Modifier.weight(1f),
                            focusRequester = focusRequesterNumber,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Ascii,
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { doSave() }),
                            onFocusChanged = { focused ->
                                if (focused) {
                                    closeLists()
                                    formatOpen = false
                                }
                            },
                        )
                        Spacer(Modifier.width(8.dp))
                        GhostButton(
                            text = "Сканировать",
                            onClick = {
                                closeLists()
                                formatOpen = false
                                onRequestScanner()
                            },
                            modifier = Modifier.height(48.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))

                    // 3. Заметка
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("Заметка", color = MutedColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(8.dp))
                        Text("необязательно", color = FaintColor, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(7.dp))
                    FormTextField(
                        value = note,
                        onValueChange = { note = it.take(80) },
                        placeholder = "Например, семейная карта",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { doSave() }),
                        onFocusChanged = { focused ->
                            if (focused) {
                                closeLists()
                                formatOpen = false
                            }
                        },
                    )
                    Spacer(Modifier.height(14.dp))

                    // 4. Цвет карты (только для новой карты)
                    if (!isEditing) {
                        Text("Цвет карты", color = MutedColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            CARD_COLORS.chunked(6).forEach { rowColors ->
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    rowColors.forEach { colorOption ->
                                        val selected = colorOption.value.equals(currentColor, ignoreCase = true)
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .clickable(role = Role.Button) { currentColor = colorOption.value }
                                                .semantics { contentDescription = colorOption.name },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(hexColor(colorOption.value))
                                                    .border(
                                                        width = if (selected) 3.dp else 1.dp,
                                                        color = if (selected) AccentColor else BorderStrongColor,
                                                        shape = CircleShape,
                                                    ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))

                        // 5. Избранное (только для новой карты)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Checkbox) { fav = !fav }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (fav) AccentColor else Surface2Color)
                                    .border(1.dp, if (fav) AccentColor else BorderStrongColor, RoundedCornerShape(5.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (fav) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Показывать в избранном",
                                color = GhostTextColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    // 6. Формат штрихкода — в самом низу формы
                    Text(
                        text = "Формат штрихкода",
                        color = MutedColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Surface2Color)
                            .border(
                                width = 1.dp,
                                color = if (formatOpen) AccentColor.copy(alpha = 0.75f) else BorderColor,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable(role = Role.Button) {
                                formatOpen = !formatOpen
                                if (formatOpen) closeLists()
                            },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = formatOptionLabel(format),
                                color = TextColor,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = MutedColor,
                                modifier = Modifier.size(24.dp).rotate(if (formatOpen) 180f else 0f),
                            )
                        }
                    }
                    if (formatOpen) {
                        Spacer(Modifier.height(7.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Surface2Color)
                                .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                                .padding(5.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            CARD_FORMATS.forEach { fmt ->
                                val selected = fmt == format
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) AccentColor.copy(alpha = 0.16f) else Color.Transparent)
                                        .clickable(role = Role.Button) {
                                            format = fmt
                                            formatOpen = false
                                            numberError = false
                                        }
                                        .padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = formatOptionLabel(fmt),
                                        color = if (selected) PillActiveTextColor else GhostTextColor,
                                        fontSize = 15.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (selected) {
                                        Text("✓", color = Accent2Color, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    // Превью и подпись
                    val preview = previewResolved
                    if (preview is ResolveResult.Ok) {
                        PreviewBarcode(resolved = preview, modifier = Modifier.padding(bottom = 7.dp))
                        Text(
                            text = previewCaption(preview, previewFormat),
                            color = MutedColor,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                        )
                    } else if (preview is ResolveResult.Error) {
                        Text(
                            text = preview.message,
                            color = DangerColor,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                        )
                    } else {
                        Text(
                            text = "Введите номер — здесь появится штрихкод",
                            color = MutedColor,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GhostButton(text = "Отмена", onClick = onClose)
                    Spacer(Modifier.width(10.dp))
                    GradientButton(text = "Сохранить", onClick = doSave, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun previewCaption(resolved: ResolveResult.Ok, selectedFormat: String): AnnotatedString {
    val shownName = formatDisplayName(resolved.format, resolved.value)
    val hintKey = if (resolved.format == "UPC" && resolved.value.length == 6) "UPC-E" else resolved.format
    val hint = FORMAT_HINTS[hintKey] ?: FORMAT_HINTS[resolved.format] ?: ""
    val strongColor = SecondaryTextColor
    return buildAnnotatedString {
        withStyle(SpanStyle(color = strongColor, fontWeight = FontWeight.Bold)) { append(shownName) }
        when {
            selectedFormat == "auto" -> append(" — формат выбран автоматически.")
            resolved.format != selectedFormat -> append(" — использован вместо ${FORMAT_NAMES[selectedFormat] ?: selectedFormat}.")
            else -> append(". $hint")
        }
        if (!resolved.warning.isNullOrEmpty()) append(" ${resolved.warning}.")
    }
}

@Composable
private fun StoreOptionName(name: String, query: String, modifier: Modifier = Modifier) {
    val span = StorePresets.matchSpan(name, query)
    val highlightBg = AccentColor.copy(alpha = 0.22f)
    val highlightText = PillActiveTextColor
    val text = remember(name, query, span, highlightBg, highlightText) {
        buildAnnotatedString {
            if (span == null) {
                append(name)
            } else {
                val start = span.start.coerceIn(0, name.length)
                val end = (start + span.length).coerceAtMost(name.length)
                append(name.substring(0, start))
                withStyle(SpanStyle(background = highlightBg, color = highlightText)) {
                    append(name.substring(start, end))
                }
                append(name.substring(end))
            }
        }
    }
    Text(
        text = text,
        color = GhostTextColor,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun FormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    error: Boolean = false,
    focusRequester: FocusRequester? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    onPreviewKeyEvent: ((KeyEvent) -> Boolean)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)

    Box(modifier = modifier) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged {
                    focused = it.isFocused
                    onFocusChanged?.invoke(it.isFocused)
                }
                .then(if (onPreviewKeyEvent != null) Modifier.onPreviewKeyEvent(onPreviewKeyEvent) else Modifier),
            singleLine = true,
            textStyle = TextStyle(color = TextColor, fontSize = 16.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(AccentColor),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(shape)
                        .background(Surface2Color)
                        .border(
                            width = 1.dp,
                            color = when {
                                error -> DangerColor
                                focused -> AccentColor.copy(alpha = 0.75f)
                                else -> BorderColor
                            },
                            shape = shape,
                        )
                        .padding(start = 14.dp, end = if (trailing != null) 46.dp else 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = PlaceholderColor,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                }
            },
        )
        if (trailing != null) {
            Box(
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                trailing()
            }
        }
    }
}
