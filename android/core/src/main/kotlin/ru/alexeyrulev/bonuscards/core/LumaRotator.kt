package ru.alexeyrulev.bonuscards.core

data class LumaFrame(val data: ByteArray, val width: Int, val height: Int)

/** Поворот Y-плоскости кадра камеры в вертикальное положение (чистая логика, покрыта тестами). */
object LumaRotator {
    /**
     * @param degrees угол по часовой стрелке, на который нужно повернуть кадр (CameraX rotationDegrees).
     */
    fun rotate(data: ByteArray, width: Int, height: Int, degrees: Int): LumaFrame {
        val needed = width * height
        if (needed <= 0 || data.size < needed) return LumaFrame(data, width, height)
        val normalized = ((degrees % 360) + 360) % 360
        if (normalized == 0) return LumaFrame(data.copyOf(needed), width, height)

        val out = ByteArray(needed)
        when (normalized) {
            90 -> {
                // по часовой: src(x,y) → dst(h-1-y, x), размеры меняются местами
                val newWidth = height
                for (dy in 0 until width) {
                    val srcX = dy
                    val rowStart = dy * newWidth
                    for (dx in 0 until height) {
                        val srcY = height - 1 - dx
                        out[rowStart + dx] = data[srcY * width + srcX]
                    }
                }
                return LumaFrame(out, height, width)
            }
            180 -> {
                for (i in 0 until needed) out[needed - 1 - i] = data[i]
                return LumaFrame(out, width, height)
            }
            270 -> {
                val newWidth = height
                for (dy in 0 until width) {
                    val srcX = width - 1 - dy
                    val rowStart = dy * newWidth
                    for (dx in 0 until height) {
                        val srcY = dx
                        out[rowStart + dx] = data[srcY * width + srcX]
                    }
                }
                return LumaFrame(out, height, width)
            }
            else -> return LumaFrame(data.copyOf(needed), width, height)
        }
    }
}
