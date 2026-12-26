package ru.alexeyrulev.bonuscards.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.common.BitMatrix
import ru.alexeyrulev.bonuscards.core.BarcodeEncoder
import ru.alexeyrulev.bonuscards.core.EncodeResult
import ru.alexeyrulev.bonuscards.core.ResolveResult

private data class RenderedBarcode(
    val bitmap: ImageBitmap?,
    val shownFormat: String,
    val error: String?,
    val value: String?,
)

private fun BitMatrix.toImageBitmap(): ImageBitmap {
    val w = width
    val h = height
    val pixels = IntArray(w * h)
    for (y in 0 until h) {
        val offset = y * w
        for (x in 0 until w) {
            pixels[offset + x] = if (this[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
        }
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

@Composable
private fun rememberRendered(resolved: ResolveResult, large: Boolean): RenderedBarcode =
    remember(resolved, large) {
        when (resolved) {
            is ResolveResult.Error -> RenderedBarcode(null, "", resolved.message, null)
            is ResolveResult.Ok -> {
                val isQr = resolved.format == "QR"
                val width = if (isQr) (if (large) 900 else 380) else (if (large) 1600 else 1000)
                val height = if (isQr) width else (if (large) 460 else 250)
                when (val encoded = BarcodeEncoder.encode(resolved, width, height)) {
                    is EncodeResult.Ok -> RenderedBarcode(
                        bitmap = encoded.barcode.matrix.toImageBitmap(),
                        shownFormat = encoded.barcode.shownFormat,
                        error = null,
                        value = resolved.value,
                    )
                    is EncodeResult.Error -> RenderedBarcode(null, "", encoded.message, resolved.value)
                }
            }
        }
    }

/** Крупный штрихкод для полноэкранного просмотра карты. */
@Composable
fun ViewerBarcode(resolved: ResolveResult, modifier: Modifier = Modifier) {
    val rendered = rememberRendered(resolved, large = true)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .padding(horizontal = 14.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = rendered.bitmap
        if (bitmap != null) {
            if (rendered.shownFormat == "QR") {
                Image(
                    bitmap = bitmap,
                    contentDescription = "QR-код карты",
                    modifier = Modifier.fillMaxWidth(0.74f).aspectRatio(1f),
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                )
            } else {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Штрихкод карты",
                    modifier = Modifier.fillMaxWidth().height(168.dp),
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                )
            }
        } else {
            Text(
                text = rendered.error ?: "Не удалось построить штрихкод. Измените номер или формат карты.",
                color = Color(0xFFC0392B),
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
            )
        }
    }
}

/** QR-код переноса карт (кадр может быть длинным, поэтому рендерим 1000×1000). */
@Composable
fun TransferQr(frame: String, modifier: Modifier = Modifier) {
    val bitmap = remember(frame) {
        when (val encoded = BarcodeEncoder.encode(ResolveResult.Ok("QR", frame), 1000, 1000)) {
            is EncodeResult.Ok -> encoded.barcode.matrix.toImageBitmap()
            is EncodeResult.Error -> null
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "QR-код для переноса карт",
            modifier = modifier.aspectRatio(1f),
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.None,
        )
    } else {
        Text(
            text = "Не удалось построить QR-код",
            color = Color(0xFFB03A2E),
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(16.dp),
        )
    }
}

/** Компактное превью в форме: белый прямоугольник, как на сайте. */
@Composable
fun PreviewBarcode(resolved: ResolveResult, modifier: Modifier = Modifier) {
    val rendered = rememberRendered(resolved, large = false)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = rendered.bitmap
        if (bitmap != null) {
            if (rendered.shownFormat == "QR") {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Превью QR-кода",
                    modifier = Modifier.size(112.dp),
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Превью штрихкода",
                        modifier = Modifier.fillMaxWidth().height(84.dp),
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None,
                    )
                    val value = rendered.value
                    if (!value.isNullOrEmpty()) {
                        Text(
                            text = value,
                            color = Color.Black,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        } else {
            Text(
                text = rendered.error ?: "Не удалось построить штрихкод",
                color = Color(0xFFB03A2E),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
            )
        }
    }
}
