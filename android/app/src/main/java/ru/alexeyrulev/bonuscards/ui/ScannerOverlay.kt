package ru.alexeyrulev.bonuscards.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import ru.alexeyrulev.bonuscards.core.LumaRotator
import java.util.concurrent.Executors

/** Полноэкранный офлайн-сканер штрихкодов на CameraX + ZXing (без сервисов Google). */
@Composable
fun ScannerOverlay(
    onClose: () -> Unit,
    onScanned: (String) -> Unit,
    onToast: (String) -> Unit,
) {
    KeepScreenOn()
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var cameraAttempt by remember { mutableIntStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        if (!granted) {
            onToast("Нет доступа к камере — разрешите его в настройках")
        }
    }

    // Один раз при открытии сразу просим разрешение, если его ещё нет.
    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    // Если пользователь включил камеру в настройках и вернулся — сразу показываем превью.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                if (granted != hasPermission) {
                    hasPermission = granted
                    if (granted) cameraError = null
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (hasPermission) {
            if (cameraError == null) {
                key(cameraAttempt) {
                    CameraPreview(
                        modifier = Modifier.fillMaxSize(),
                        onScanned = onScanned,
                        onCameraError = { message -> cameraError = message.ifBlank { "Камера недоступна" } },
                    )
                }
                ScanFrame()
                Text(
                    text = "Наведите камеру на штрихкод карты",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        .padding(start = 24.dp, end = 24.dp, bottom = 42.dp)
                        .fillMaxWidth(),
                )
            } else {
                ScannerMessagePanel(
                    title = "Не удалось открыть камеру",
                    text = "Проверьте, что камера не занята другим приложением, и попробуйте ещё раз. Номер карты всегда можно ввести вручную.",
                    primaryText = "Повторить",
                    onPrimary = {
                        cameraError = null
                        cameraAttempt++
                    },
                    onOpenSettings = null,
                )
            }
        } else {
            ScannerMessagePanel(
                title = "Нужен доступ к камере",
                text = "Чтобы сканировать штрихкоды, разрешите приложению использовать камеру. Снимки никуда не отправляются и не сохраняются. Номер карты можно ввести и вручную.",
                primaryText = "Разрешить доступ",
                onPrimary = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenSettings = { openAppSettings(context) },
            )
        }

        // Верхняя панель со стрелкой закрытия (поверх превью камеры).
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(120.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(start = 14.dp, end = 14.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Сканирование",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            RoundIconButton(
                icon = Icons.Default.Close,
                contentDescription = "Закрыть сканер",
                onClick = onClose,
                visualSize = 44.dp,
                background = Color.Black.copy(alpha = 0.42f),
                borderColor = Color.White.copy(alpha = 0.24f),
                tint = Color.White,
                iconSize = 22.dp,
            )
        }
    }
}

private fun openAppSettings(context: Context) {
    try {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: Exception) {
        // На некоторых прошивках экран настроек приложения может быть недоступен.
    }
}

@Composable
private fun ScannerMessagePanel(
    title: String,
    text: String,
    primaryText: String,
    onPrimary: () -> Unit,
    onOpenSettings: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(
                    brush = Brush.linearGradient(
                        listOf(AccentColor.copy(alpha = 0.30f), Accent2Color.copy(alpha = 0.30f)),
                    ),
                    shape = RoundedCornerShape(24.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            BarcodeCardIcon(modifier = Modifier.size(36.dp), color = Color.White, strokeWidth = 1.8f)
        }
        Text(
            text = title,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            text = text,
            color = Color(0xFFB9C0D2),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp).widthIn(max = 340.dp),
        )
        Spacer(Modifier.height(22.dp))
        GradientButton(
            text = primaryText,
            onClick = onPrimary,
            modifier = Modifier.fillMaxWidth().widthIn(max = 340.dp),
        )
        if (onOpenSettings != null) {
            Spacer(Modifier.height(10.dp))
            GhostButton(
                text = "Открыть настройки",
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth().widthIn(max = 340.dp),
            )
        }
    }
}

@Composable
private fun ScanFrame() {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val frameWidth: Dp = minOf(maxWidth * 0.86f, 460.dp)
        val frameHeight: Dp = 210.dp
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fw = frameWidth.toPx()
            val fh = frameHeight.toPx()
            val left = (size.width - fw) / 2f
            val top = (size.height - fh) / 2f
            val right = left + fw
            val bottom = top + fh
            val scrim = Color.Black.copy(alpha = 0.42f)

            drawRect(scrim, Offset(0f, 0f), Size(size.width, top))
            drawRect(scrim, Offset(0f, bottom), Size(size.width, size.height - bottom))
            drawRect(scrim, Offset(0f, top), Size(left, fh))
            drawRect(scrim, Offset(right, top), Size(size.width - right, fh))

            val corner = CornerRadius(24.dp.toPx(), 24.dp.toPx())
            drawRoundRect(
                color = Color.White.copy(alpha = 0.92f),
                topLeft = Offset(left, top),
                size = Size(fw, fh),
                cornerRadius = corner,
                style = Stroke(width = 2.5.dp.toPx()),
            )
        }
    }
}

@Composable
private fun CameraPreview(
    onScanned: (String) -> Unit,
    onCameraError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }

    DisposableEffect(lifecycleOwner) {
        var active = true
        var delivered = false
        var provider: ProcessCameraProvider? = null
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                if (!active) return@addListener
                try {
                    val cameraProvider = future.get()
                    provider = cameraProvider
                    val preview = Preview.Builder()
                        .build()
                        .also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .build()
                    analysis.setAnalyzer(
                        analysisExecutor,
                        BarcodeAnalyzer { raw ->
                            if (!active || delivered) return@BarcodeAnalyzer
                            delivered = true
                            mainExecutor.execute {
                                if (active && delivered) onScanned(raw)
                            }
                        },
                    )
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                } catch (e: Exception) {
                    if (active) {
                        active = false
                        onCameraError(e.message ?: "")
                    }
                }
            },
            mainExecutor,
        )

        onDispose {
            active = false
            try {
                provider?.unbindAll()
            } catch (_: Exception) {
                // уже отвязано
            }
            analysisExecutor.shutdown()
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}

private class BarcodeAnalyzer(private val onFound: (String) -> Unit) : ImageAnalysis.Analyzer {
    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.TRY_HARDER to true,
                DecodeHintType.CHARACTER_SET to "UTF-8",
                DecodeHintType.POSSIBLE_FORMATS to listOf(
                    BarcodeFormat.EAN_13,
                    BarcodeFormat.EAN_8,
                    BarcodeFormat.UPC_A,
                    BarcodeFormat.UPC_E,
                    BarcodeFormat.CODE_128,
                    BarcodeFormat.CODE_39,
                    BarcodeFormat.CODE_93,
                    BarcodeFormat.ITF,
                    BarcodeFormat.CODABAR,
                    BarcodeFormat.QR_CODE,
                ),
            ),
        )
    }
    private var found = false

    override fun analyze(image: ImageProxy) {
        try {
            if (found) return
            val plane = image.planes[0]
            val buffer = plane.buffer
            val width = image.width
            val height = image.height
            if (width <= 0 || height <= 0) return
            val rowStride = plane.rowStride
            val pixelStride = plane.pixelStride
            if (rowStride <= 0 || pixelStride <= 0) return

            val data = ByteArray(width * height)
            val row = ByteArray(rowStride)
            buffer.rewind()
            for (y in 0 until height) {
                val remaining = buffer.remaining()
                if (remaining <= 0) break
                val toRead = minOf(rowStride, remaining)
                buffer.get(row, 0, toRead)
                val offset = y * width
                if (pixelStride == 1) {
                    System.arraycopy(row, 0, data, offset, minOf(width, toRead))
                } else {
                    for (x in 0 until width) {
                        val index = x * pixelStride
                        if (index < toRead) data[offset + x] = row[index]
                    }
                }
            }

            val rotated = LumaRotator.rotate(data, width, height, image.imageInfo.rotationDegrees)
            val source = PlanarYUVLuminanceSource(
                rotated.data,
                rotated.width,
                rotated.height,
                0,
                0,
                rotated.width,
                rotated.height,
                false,
            )
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val result = reader.decodeWithState(bitmap)
            val text = result.text?.trim().orEmpty()
            if (text.isNotEmpty()) {
                found = true
                onFound(text)
            }
        } catch (_: Exception) {
            // Кадр не распознан — попробуем следующий.
        } finally {
            reader.reset()
            image.close()
        }
    }
}
