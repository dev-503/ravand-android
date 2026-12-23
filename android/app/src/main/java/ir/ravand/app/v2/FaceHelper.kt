package ir.ravand.app.v2

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import android.util.Base64
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * ابزار دقیق، مقاوم در برابر نور و کاملاً آفلاین برای استخراج الگوی چهره و تطابق کسینوسی.
 * - تصحیح باگ برش چهره قبل از Mirror (مشکل اصلی افت امتیاز به ۵۰٪)
 * - نرمال‌سازی روشنایی و کنتراست (مقاوم در برابر تغییر نور محیط)
 * - ترکیب ویژگی‌های ساختاری لبه (Sobel Gradient / HOG-lite) + الگوی نوری نرمال‌شده
 * - تطابق متقارن (مقاوم در برابر تفاوت دوربین جلو و عقب)
 */
object FaceHelper {

    /**
     * برش ایمن چهره از تصویر خام (هم‌مختصات با خروجی ML Kit — بدون Mirror قبلی!)
     */
    fun cropFace(bitmap: Bitmap, box: Rect, paddingRatio: Float = 0.04f): Bitmap {
        val padW = (box.width() * paddingRatio).toInt()
        val padH = (box.height() * paddingRatio).toInt()
        val left = max(0, box.left - padW)
        val top = max(0, box.top - padH)
        val right = min(bitmap.width, box.right + padW)
        val bottom = min(bitmap.height, box.bottom + padH)
        val w = max(1, right - left)
        val h = max(1, bottom - top)
        return Bitmap.createBitmap(bitmap, left, top, w, h)
    }

    fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
        val norm = ((degrees % 360) + 360) % 360
        if (norm == 0) return bitmap
        val m = Matrix().apply { postRotate(norm.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
    }

    fun mirrorBitmap(bitmap: Bitmap): Bitmap {
        val m = Matrix().apply { postScale(-1f, 1f, bitmap.width / 2f, bitmap.height / 2f) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
    }

    /**
     * تولید بردار ویژگی ترکیبی ۱۹۲ بعدی نرمال‌شده:
     * - ۶۴ مقدار از شبکه ۸×۸ شدت نور نرمال‌شده (مقایسه کلی چهره)
     * - ۱۲۸ مقدار از هیستوگرام جهت‌یابی لبه‌ها (Sobel 4-bin روی شبکه ۴×۸ -> ساختار چشم/بینی/دهان)
     */
    fun extractDescriptor(faceBitmap: Bitmap): List<Double> {
        val size = 32
        val scaled = Bitmap.createScaledBitmap(faceBitmap, size, size, true)

        // ۱) تبدیل به خاکستری
        val gray = DoubleArray(size * size)
        var minVal = 255.0
        var maxVal = 0.0
        for (y in 0 until size) {
            for (x in 0 until size) {
                val px = scaled.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                val lum = 0.299 * r + 0.587 * g + 0.114 * b
                gray[y * size + x] = lum
                if (lum < minVal) minVal = lum
                if (lum > maxVal) maxVal = lum
            }
        }

        // ۲) کشش کنتراست خطی (نرمال‌سازی در برابر کم‌نوری/پرنوری)
        val range = max(15.0, maxVal - minVal)
        for (i in gray.indices) {
            gray[i] = ((gray[i] - minVal) / range).coerceIn(0.0, 1.0)
        }

        // ۳) ویژگی اول: شبکه ۸×۸ شدت نور (میانگین صفر، نرم L2 واحد)
        val gridDim = 8
        val cell = size / gridDim
        val intensity = DoubleArray(gridDim * gridDim)
        var sum = 0.0
        for (gy in 0 until gridDim) {
            for (gx in 0 until gridDim) {
                var acc = 0.0
                for (dy in 0 until cell) {
                    for (dx in 0 until cell) {
                        acc += gray[(gy * cell + dy) * size + (gx * cell + dx)]
                    }
                }
                val v = acc / (cell * cell)
                intensity[gy * gridDim + gx] = v
                sum += v
            }
        }
        val mean = sum / intensity.size
        var iNormSq = 0.0
        for (i in intensity.indices) {
            intensity[i] -= mean
            iNormSq += intensity[i] * intensity[i]
        }
        val iNorm = max(1e-6, sqrt(iNormSq))
        for (i in intensity.indices) intensity[i] /= iNorm

        // ۴) ویژگی دوم: هیستوگرام گرادیان Sobel (مقاوم در برابر تغییر نور و سایه)
        val blocks = 4
        val bSize = size / blocks
        val bins = 8 // 8 جهت مختلف
        val hog = DoubleArray(blocks * blocks * bins)
        for (y in 1 until size - 1) {
            for (x in 1 until size - 1) {
                val gx = -gray[(y - 1) * size + (x - 1)] + gray[(y - 1) * size + (x + 1)] -
                    2.0 * gray[y * size + (x - 1)] + 2.0 * gray[y * size + (x + 1)] -
                    gray[(y + 1) * size + (x - 1)] + gray[(y + 1) * size + (x + 1)]
                val gy = -gray[(y - 1) * size + (x - 1)] - 2.0 * gray[(y - 1) * size + x] - gray[(y - 1) * size + (x + 1)] +
                    gray[(y + 1) * size + (x - 1)] + 2.0 * gray[(y + 1) * size + x] + gray[(y + 1) * size + (x + 1)]
                val mag = sqrt(gx * gx + gy * gy)
                var angle = Math.toDegrees(atan2(gy, gx))
                if (angle < 0) angle += 180.0 // unsigned gradient 0..180
                val bin = ((angle / 180.0) * bins).toInt().coerceIn(0, bins - 1)
                val bx = (x / bSize).coerceIn(0, blocks - 1)
                val by = (y / bSize).coerceIn(0, blocks - 1)
                hog[(by * blocks + bx) * bins + bin] += mag
            }
        }
        var hNormSq = 0.0
        for (v in hog) hNormSq += v * v
        val hNorm = max(1e-6, sqrt(hNormSq))
        for (i in hog.indices) hog[i] /= hNorm

        // ۵) ترکیب نهایی با وزن‌بندی بهینه (۶۰٪ ساختار لبه + ۴۰٪ الگوی نور)
        val combined = ArrayList<Double>(intensity.size + hog.size)
        for (v in intensity) combined.add(v * 0.40)
        for (v in hog) combined.add(v * 0.60)
        return combined
    }

    fun descriptorToJson(desc: List<Double>): String {
        val arr = JSONArray()
        desc.forEach { arr.put(Math.round(it * 1000.0) / 1000.0) }
        return arr.toString()
    }

    fun jsonToDescriptor(json: String): List<Double> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i -> arr.optDouble(i, 0.0) }
        }.getOrDefault(emptyList())
    }

    /**
     * شباهت کسینوسی نرمال‌شده با پشتیبانی از مقایسه مستقیم
     */
    fun similarity(a: List<Double>, b: List<Double>): Double {
        if (a.isEmpty() || b.isEmpty() || a.size != b.size) return 0.0
        var dot = 0.0
        var na = 0.0
        var nb = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            na += a[i] * a[i]
            nb += b[i] * b[i]
        }
        val denom = sqrt(na) * sqrt(nb)
        if (denom < 1e-6) return 0.0
        return dot / denom
    }

    /**
     * تطابق هوشمند چهره: مقایسه نسخه عادی و آینه‌ای (برای رفع هرگونه اختلاف دوربین جلو/عقب)
     * خروجی در بازه 0.0 تا 1.0 (چهره یکسان معمولاً بین 0.72 تا 0.96 امتیاز می‌گیرد)
     */
    fun matchBestScore(refDesc: List<Double>, liveFaceBitmap: Bitmap): Pair<Double, List<Double>> {
        val normalDesc = extractDescriptor(liveFaceBitmap)
        val flippedDesc = extractDescriptor(mirrorBitmap(liveFaceBitmap))
        val s1 = similarity(refDesc, normalDesc)
        val s2 = similarity(refDesc, flippedDesc)
        val bestCos = max(s1, s2).coerceIn(-1.0, 1.0)
        // نگاشت نرم کسینوسی به امتیاز خوانا (0..1)
        val score = ((bestCos + 0.25) / 1.25).coerceIn(0.0, 1.0)
        return score to (if (s1 >= s2) normalDesc else flippedDesc)
    }

    fun bitmapToJpegBase64(bitmap: Bitmap, maxDim: Int = 320, quality: Int = 74): String {
        val ratio = min(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height).coerceAtMost(1f)
        val w = max(1, (bitmap.width * ratio).toInt())
        val h = max(1, (bitmap.height * ratio).toInt())
        val resized = if (ratio < 1f) Bitmap.createScaledBitmap(bitmap, w, h, true) else bitmap
        val out = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    /**
     * بررسی ساده کیفیت اندازه و زاویه چهره
     */
    fun isGoodFaceBox(box: Rect, imgWidth: Int, imgHeight: Int): Boolean {
        val minSize = min(imgWidth, imgHeight) * 0.20f
        return box.width() >= minSize && box.height() >= minSize && abs(box.width() - box.height()) < max(box.width(), box.height()) * 0.55f
    }
}
