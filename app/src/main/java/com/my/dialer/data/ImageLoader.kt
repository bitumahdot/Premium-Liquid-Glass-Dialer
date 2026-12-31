package com.my.dialer.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Bounded LruCache asynchronous bitmap decoder preventing main-thread jank and static bitmap leaks.
 */
object ImageLoader {
    private const val MAX_CACHE_BYTES = 16 * 1024 * 1024 // 16 MiB cap

    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun getCached(uri: String, maxSize: Int): Bitmap? = cache.get("$uri@$maxSize")

    fun evictAll() {
        cache.evictAll()
    }

    suspend fun loadDownsampled(context: Context, uriStr: String?, maxDimPx: Int): Bitmap? {
        if (uriStr.isNullOrBlank()) return null
        val key = "$uriStr@$maxDimPx"
        cache.get(key)?.let { if (!it.isRecycled) return it }
        return withContext(Dispatchers.IO) {
            decodeSampled(context.applicationContext, uriStr, maxDimPx)?.also { bmp ->
                cache.put(key, bmp)
            }
        }
    }

    fun loadCircularSync(context: Context, photoUri: String?, sizePx: Int = 160): Bitmap? {
        if (photoUri.isNullOrBlank()) return null
        val key = "circle:$photoUri@$sizePx"
        cache.get(key)?.let { if (!it.isRecycled) return it }
        val src = decodeSampled(context.applicationContext, photoUri, sizePx * 2) ?: return null
        return runCatching {
            val side = minOf(src.width, src.height).coerceAtLeast(1)
            val x = (src.width - side) / 2
            val y = (src.height - side) / 2
            val squared = Bitmap.createBitmap(src, x, y, side, side)
            val scaled = Bitmap.createScaledBitmap(squared, sizePx, sizePx, true)
            val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(scaled, 0f, 0f, paint)
            cache.put(key, out)
            out
        }.getOrNull()
    }

    fun loadRoundedBgSync(context: Context, uriStr: String?, reqW: Int = 720, reqH: Int = 180, radiusPx: Float = 52f): Bitmap? {
        if (uriStr.isNullOrBlank()) return null
        val key = "rbg:$uriStr@${reqW}x$reqH"
        cache.get(key)?.let { if (!it.isRecycled) return it }
        val src = decodeSampled(context.applicationContext, uriStr, maxOf(reqW, reqH)) ?: return null
        return runCatching {
            val scale = maxOf(reqW.toFloat() / src.width.coerceAtLeast(1), reqH.toFloat() / src.height.coerceAtLeast(1))
            val sw = (src.width * scale).toInt().coerceAtLeast(reqW)
            val sh = (src.height * scale).toInt().coerceAtLeast(reqH)
            val scaled = Bitmap.createScaledBitmap(src, sw, sh, true)
            val cropped = Bitmap.createBitmap(scaled, (sw - reqW) / 2, (sh - reqH) / 2, reqW, reqH)
            val out = Bitmap.createBitmap(reqW, reqH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            canvas.drawRoundRect(RectF(0f, 0f, reqW.toFloat(), reqH.toFloat()), radiusPx, radiusPx, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(cropped, 0f, 0f, paint)
            cache.put(key, out)
            out
        }.getOrNull()
    }

    private fun decodeSampled(appCtx: Context, uriStr: String, maxDimPx: Int): Bitmap? {
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appCtx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > maxDimPx * 2 || bounds.outHeight / sample > maxDimPx * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            appCtx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }
}
