package ru.alexeyrulev.bonuscards.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.alexeyrulev.bonuscards.CardsViewModel
import ru.alexeyrulev.bonuscards.UriReadResult
import ru.alexeyrulev.bonuscards.copyToClipboard
import ru.alexeyrulev.bonuscards.core.QrTransfer
import ru.alexeyrulev.bonuscards.core.QrTransferCollector
import ru.alexeyrulev.bonuscards.core.ScannedCode
import ru.alexeyrulev.bonuscards.core.TransferScanResult
import ru.alexeyrulev.bonuscards.core.cleanScannedCode
import ru.alexeyrulev.bonuscards.core.exportEmptyMessage
import ru.alexeyrulev.bonuscards.core.formatNumberDots
import ru.alexeyrulev.bonuscards.core.mapScannedCode
import ru.alexeyrulev.bonuscards.core.normalizeName
import ru.alexeyrulev.bonuscards.core.scannedCodeToast
import ru.alexeyrulev.bonuscards.readTextFromUri
import ru.alexeyrulev.bonuscards.shareText
import ru.alexeyrulev.bonuscards.writeTextToUri
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val MAX_IMPORT_BYTES = 2 * 1024 * 1024
private const val APP_VERSION_LABEL = "Бонусные карты · версия 1.2.1"

private data class ToastMessage(
    val id: Int,
    val text: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

private const val TOAST_DURATION_MS = 2800L
private const val UNDO_TOAST_DURATION_MS = 5000L
private const val RECEIVE_HINT_DEFAULT = "Наведите камеру на QR-код на другом телефоне"
private const val RECEIVE_HINT_NOT_TRANSFER =
    "Это не QR-код переноса. На другом телефоне откройте «Передать на другой телефон»."

@Composable
fun BonusCardsApp(vm: CardsViewModel) {
    val context = LocalContext.current

    var viewerId by remember { mutableStateOf<String?>(null) }
    var formConfig by remember { mutableStateOf<CardFormConfig?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var quickActionsCardId by remember { mutableStateOf<String?>(null) }
    var scannerOpen by remember { mutableStateOf(false) }
    var scannedCode by remember { mutableStateOf<ScannedCode?>(null) }
    var scanCardOpen by remember { mutableStateOf(false) }
    var scannedCardValue by remember { mutableStateOf<String?>(null) }
    var transferOpen by remember { mutableStateOf(false) }
    var receiveOpen by remember { mutableStateOf(false) }
    var receiveHint by remember { mutableStateOf(RECEIVE_HINT_DEFAULT) }
    val qrCollector = remember { QrTransferCollector() }
    var toastMessage by remember { mutableStateOf<ToastMessage?>(null) }
    var toastSeq by remember { mutableIntStateOf(0) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }

    val showToast: (String) -> Unit = { message ->
        toastSeq += 1
        toastMessage = ToastMessage(toastSeq, message)
    }

    // Тост с кнопкой действия (например, «Вернуть» после удаления) живёт дольше.
    val showUndoToast: (String, String, () -> Unit) -> Unit = { message, actionLabel, onAction ->
        toastSeq += 1
        toastMessage = ToastMessage(toastSeq, message, actionLabel = actionLabel, onAction = onAction)
    }

    val currentToast = toastMessage
    LaunchedEffect(currentToast?.id) {
        if (currentToast != null) {
            val duration = if (currentToast.onAction != null) UNDO_TOAST_DURATION_MS else TOAST_DURATION_MS
            delay(duration)
            if (toastMessage?.id == currentToast.id) toastMessage = null
        }
    }

    // ---------- «Поделиться» из другого приложения: импорт присланной копии ----------
    LaunchedEffect(vm.shareNotice) {
        val notice = vm.shareNotice
        if (notice != null) {
            vm.shareNotice = null
            showToast(notice)
        }
    }

    // ---------- Экспорт и импорт через системный выбор файлов (SAF), без интернета ----------
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val json = pendingExportJson
        pendingExportJson = null
        if (uri != null && json != null) {
            val ok = writeTextToUri(context, uri, json)
            showToast(if (ok) "Резервная копия сохранена в файл" else "Не удалось сохранить файл")
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            when (val result = readTextFromUri(context, uri, MAX_IMPORT_BYTES)) {
                is UriReadResult.Ok -> showToast(vm.importBackup(result.text).message)
                UriReadResult.TooLarge -> showToast("Файл слишком большой — это не резервная копия")
                UriReadResult.Error -> showToast("Не удалось прочитать файл")
            }
        }
    }
    // ---------- Автобэкап: выбор папки через SAF ----------
    val backupFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            vm.setBackupFolder(uri)
            val folder = vm.backupFolderName ?: "выбранная папка"
            if (vm.cards.isNotEmpty()) {
                vm.saveBackupNow { message -> showToast(message) }
            } else {
                showToast("Автобэкап включён: папка «$folder»")
            }
        }
    }

    val viewerCard = viewerId?.let { id -> vm.cards.firstOrNull { it.id == id } }
    val quickCard = quickActionsCardId?.let { id -> vm.cards.firstOrNull { it.id == id } }
    val activeForm = formConfig
    val overlayOpen = viewerCard != null || activeForm != null || menuOpen || quickCard != null ||
        scannerOpen || scanCardOpen || scannedCardValue != null || transferOpen || receiveOpen

    // Иконки системных панелей: на белых экранах просмотра/переноса и в светлой теме — тёмные,
    // на чёрном фоне сканера — светлые.
    val darkOverlay = scannerOpen || receiveOpen || scanCardOpen
    val whiteOverlay = transferOpen || (viewerCard != null && activeForm == null)
    val lightSystemBars = when {
        darkOverlay -> false
        whiteOverlay -> true
        else -> !LocalPalette.current.dark
    }
    SetSystemBars(lightIcons = lightSystemBars)

    // Кадры QR-переноса пересобираются только при открытии экрана или изменении списка карт.
    val transferFrames = remember(transferOpen, vm.cards) {
        if (transferOpen) QrTransfer.encodeFrames(vm.cards) else emptyList()
    }

    val saveBlockedMessage = "Хранилище повреждено — сохранение остановлено, чтобы не потерять данные"
    val saveFailureMessage = if (vm.storageBlocked) saveBlockedMessage else "Не удалось сохранить изменения"

    // Общая функция удаления с тостом «Вернуть».
    val deleteWithUndo: (ru.alexeyrulev.bonuscards.core.Card) -> Unit = { card ->
        val removed = vm.deleteCardReturning(card.id)
        if (removed != null) {
            showUndoToast("Карта «${card.name}» удалена", "Вернуть") {
                toastMessage = null
                if (vm.restoreCard(removed)) {
                    showToast("Карта «${card.name}» возвращена")
                } else {
                    showToast(saveFailureMessage)
                }
            }
        } else {
            showToast(saveFailureMessage)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(BgColor)) {
        MainScreen(
            totalCards = vm.cards.size,
            visibleCards = vm.visibleCards(),
            query = vm.query,
            onQueryChange = { vm.query = it },
            activeFilter = vm.effectiveFilter,
            favoritesCount = vm.favoritesCount,
            onFilterChange = { vm.filter = it },
            sort = vm.sort,
            onSortChange = { vm.updateSort(it) },
            storageNotice = vm.storageNotice,
            onAdd = {
                if (vm.storageBlocked) {
                    showToast(saveBlockedMessage)
                } else {
                    menuOpen = false
                    quickActionsCardId = null
                    formConfig = CardFormConfig()
                }
            },
            onOpenMenu = { menuOpen = true },
            onOpenCard = { id ->
                quickActionsCardId = null
                viewerId = id
                vm.recordCardOpened(id)
            },
            onLongPressCard = { id ->
                quickActionsCardId = id
            },
            onToggleFav = { id ->
                val card = vm.cards.firstOrNull { it.id == id }
                if (vm.toggleFav(id) && card != null) {
                    showToast(
                        if (card.fav) "«${card.name}» убрана из избранного" else "«${card.name}» в избранном",
                    )
                } else {
                    showToast(saveFailureMessage)
                }
            },
        )

        // ---------- Быстрые действия по долгому нажатию на карточке ----------
        if (quickCard != null && viewerCard == null && activeForm == null) {
            CardQuickActionsOverlay(
                card = quickCard,
                onDismiss = { quickActionsCardId = null },
                onToggleFav = {
                    quickActionsCardId = null
                    val wasFav = quickCard.fav
                    if (vm.toggleFav(quickCard.id)) {
                        showToast(
                            if (wasFav) "«${quickCard.name}» убрана из избранного"
                            else "«${quickCard.name}» в избранном",
                        )
                    } else {
                        showToast(saveFailureMessage)
                    }
                },
                onEdit = {
                    quickActionsCardId = null
                    formConfig = CardFormConfig(
                        editingId = quickCard.id,
                        name = quickCard.name,
                        number = quickCard.number,
                        format = quickCard.format,
                        note = quickCard.note,
                        color = quickCard.color,
                        fav = quickCard.fav,
                    )
                },
                onDelete = {
                    quickActionsCardId = null
                    deleteWithUndo(quickCard)
                },
            )
        }

        // ---------- Полноэкранный просмотр карты ----------
        if (viewerCard != null && activeForm == null) {
            ViewerOverlay(
                card = viewerCard,
                onClose = { viewerId = null },
                onToggleFav = {
                    if (vm.toggleFav(viewerCard.id)) {
                        showToast(
                            if (viewerCard.fav) "«${viewerCard.name}» убрана из избранного"
                            else "«${viewerCard.name}» в избранном",
                        )
                    } else {
                        showToast(saveFailureMessage)
                    }
                },
                onEdit = {
                    viewerId = null
                    formConfig = CardFormConfig(
                        editingId = viewerCard.id,
                        fromViewer = true,
                        name = viewerCard.name,
                        number = viewerCard.number,
                        format = viewerCard.format,
                        note = viewerCard.note,
                        color = viewerCard.color,
                        fav = viewerCard.fav,
                    )
                },
                onDelete = {
                    viewerId = null
                    deleteWithUndo(viewerCard)
                },
                onShare = {
                    if (!shareText(context, viewerCard.name, formatNumberDots(viewerCard.number))) {
                        showToast("Не удалось открыть меню «Поделиться»")
                    }
                },
            )
        }

        // ---------- Форма добавления/редактирования ----------
        if (activeForm != null) {
            CardFormOverlay(
                config = activeForm,
                scanned = scannedCode,
                onScanConsumed = { scannedCode = null },
                onRequestScanner = { scannerOpen = true },
                onClose = { formConfig = null },
                onToast = showToast,
                findDuplicate = { number -> vm.findDuplicateByNumber(number, activeForm.editingId) },
                saveErrorMessage = if (vm.storageBlocked) saveBlockedMessage else null,
                onSave = { draft ->
                    val editingId = activeForm.editingId
                    if (editingId != null) {
                        val ok = vm.updateCard(editingId, draft)
                        if (ok) {
                            formConfig = null
                            if (activeForm.fromViewer) viewerId = editingId
                            showToast("Изменения сохранены")
                        }
                        ok
                    } else {
                        val ok = vm.addCard(draft)
                        if (ok) {
                            formConfig = null
                            showToast("Карта «${normalizeName(draft.name)}» добавлена")
                        }
                        ok
                    }
                },
            )
        }

        // ---------- Меню: оформление, перенос по QR, автобэкап, приватность ----------
        if (menuOpen) {
            MenuOverlay(
                totalCards = vm.cards.size,
                favoritesCount = vm.favoritesCount,
                versionLabel = APP_VERSION_LABEL,
                themeMode = vm.themeMode,
                backupFolderName = vm.backupFolderName,
                backupLastSaved = vm.backupLastSaved,
                onClose = { menuOpen = false },
                onThemeModeChange = { vm.updateThemeMode(it) },
                onTransfer = {
                    menuOpen = false
                    if (vm.cards.isEmpty()) {
                        showToast("Список карт пуст — передавать нечего")
                    } else {
                        transferOpen = true
                    }
                },
                onReceive = {
                    menuOpen = false
                    qrCollector.reset()
                    receiveHint = RECEIVE_HINT_DEFAULT
                    receiveOpen = true
                },
                onScanCard = {
                    menuOpen = false
                    scanCardOpen = true
                },
                onExport = {
                    val json = vm.exportJson()
                    if (json == null) {
                        showToast(exportEmptyMessage())
                    } else {
                        pendingExportJson = json
                        val stamp = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
                        try {
                            exportLauncher.launch("bonus-cards-$stamp.json")
                        } catch (_: Exception) {
                            pendingExportJson = null
                            showToast("Не удалось сохранить файл")
                        }
                    }
                },
                onImport = {
                    try {
                        importLauncher.launch(arrayOf("*/*"))
                    } catch (_: Exception) {
                        showToast("Не удалось прочитать файл")
                    }
                },
                onShareBackup = {
                    val json = vm.exportJson()
                    if (json == null) {
                        showToast(exportEmptyMessage())
                    } else if (!shareText(context, "Резервная копия бонусных карт", json)) {
                        showToast("Не удалось открыть меню «Поделиться»")
                    }
                },
                onChooseBackupFolder = {
                    try {
                        backupFolderLauncher.launch(null)
                    } catch (_: Exception) {
                        showToast("Не удалось выбрать папку")
                    }
                },
                onSaveBackupNow = {
                    vm.saveBackupNow { message -> showToast(message) }
                },
                onDisableBackup = {
                    vm.clearBackupFolder()
                    showToast("Автобэкап отключён")
                },
            )
        }

        // ---------- Экран отправителя: QR-код со всеми картами ----------
        if (transferOpen) {
            TransferOverlay(
                frames = transferFrames,
                cardCount = vm.cards.size,
                onClose = { transferOpen = false },
            )
        }

        // ---------- Сканер: приём карт по QR-кодам с другого телефона ----------
        if (receiveOpen) {
            ScannerOverlay(
                onClose = { receiveOpen = false },
                title = "Приём карт",
                hint = receiveHint,
                continuous = true,

                onScanned = { raw, _ ->
                    when (val result = qrCollector.accept(raw)) {
                        TransferScanResult.NotTransfer -> {
                            if (qrCollector.receivedCount == 0) {
                                receiveHint = RECEIVE_HINT_NOT_TRANSFER
                            }
                        }
                        is TransferScanResult.Invalid -> {
                            receiveHint = result.message
                        }
                        is TransferScanResult.Progress -> {
                            receiveHint = "Получено ${result.received} из ${result.total} фрагментов — не убирайте камеру"
                        }
                        is TransferScanResult.Complete -> {
                            vibrateOnScan(context)
                            val outcome = vm.importBackup(result.json)
                            receiveOpen = false
                            showToast(outcome.message)
                        }
                    }
                },
                onToast = showToast,
            )
        }

        // ---------- Сканер камеры поверх формы ----------
        if (scannerOpen) {
            ScannerOverlay(
                onClose = { scannerOpen = false },
                onScanned = { raw, rawFormat ->
                    val mapped = mapScannedCode(rawFormat, raw)
                    if (mapped.value.isNotEmpty()) {
                        vibrateOnScan(context)
                        scannedCode = mapped
                        scannerOpen = false
                        showToast(scannedCodeToast(mapped))
                    }
                },
                onToast = showToast,
            )
        }

        // ---------- Сканер чужой карты из меню: только посмотреть/скопировать номер ----------
        if (scanCardOpen) {
            ScannerOverlay(
                onClose = { scanCardOpen = false },
                title = "Сканировать карту",
                hint = "Наведите камеру на штрихкод карты",
                onScanned = { raw, _ ->
                    val value = cleanScannedCode(raw)
                    if (value.isNotEmpty()) {
                        vibrateOnScan(context)
                        scanCardOpen = false
                        scannedCardValue = value
                    }
                },
                onToast = showToast,
            )
        }
        scannedCardValue?.let { value ->
            ScanResultOverlay(
                value = value,
                onDismiss = { scannedCardValue = null },
                onCopy = {
                    if (copyToClipboard(context, "Номер карты", value)) {
                        scannedCardValue = null
                        showToast("Номер скопирован в буфер обмена")
                    } else {
                        showToast("Не удалось скопировать номер")
                    }
                },
            )
        }

        // ---------- Всплывающее сообщение (последним слоем, поверх всех экранов) ----------
        currentToast?.let { toast ->
            ToastHost(
                toast = toast,
                overlayOpen = overlayOpen,
                onAction = {
                    val callback = toast.onAction
                    toastMessage = null
                    callback?.invoke()
                },
            )
        }
    }
}

@Composable
private fun ToastHost(toast: ToastMessage, overlayOpen: Boolean, onAction: () -> Unit) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = if (overlayOpen) insets.calculateTopPadding() + 12.dp else 0.dp,
                bottom = if (overlayOpen) 0.dp else insets.calculateBottomPadding() + 24.dp,
            ),
        contentAlignment = if (overlayOpen) Alignment.TopCenter else Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF1C2233).copy(alpha = 0.97f),
            contentColor = Color.White,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            shadowElevation = 12.dp,
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 16.dp,
                    end = if (toast.actionLabel != null) 6.dp else 16.dp,
                    top = 12.dp,
                    bottom = 12.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = toast.text,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (toast.actionLabel != null) {
                    TextButton(
                        onClick = onAction,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = toast.actionLabel,
                            color = Color(0xFFC4B5FD),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
