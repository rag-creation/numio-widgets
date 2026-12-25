package com.rr.numio.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Rect
import android.media.ExifInterface
import java.io.File
import java.io.InputStream
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlin.math.max

/**
 * The photos chosen for frames. The app only ever sees the ones that were picked. It keeps smaller
 * copies, without the place and camera details a photo can hold, in a folder that Android leaves
 * out of phone backups.
 */
object Photos {
    const val MOST = 12
    const val LONG_SIDE = 1400
    private const val CUT_OUT = ".cut.png"

    private fun folder(c: Context) = File(c.noBackupFilesDir, "photos").apply { mkdirs() }

    private fun file(c: Context, name: String): File? =
        if (name.isEmpty() || name.contains('/') || name.contains("..")) null else File(folder(c), name).takeIf { it.isFile }

    /** Copies a picked photo, the right way up. Returns its new name, or null if it can't be read. */
    fun add(c: Context, open: () -> InputStream?): String? = runCatching {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, size) }
        val turn = runCatching { open()?.use { rotation(ExifInterface(it)) } }.getOrNull() ?: Matrix()
        val rough = BitmapFactory.Options().apply { inSampleSize = sample(max(size.outWidth, size.outHeight), LONG_SIDE) }
        val picture = open()?.use { BitmapFactory.decodeStream(it, null, rough) } ?: return null
        val down = minOf(1f, LONG_SIDE.toFloat() / max(picture.width, picture.height))
        turn.preScale(down, down)
        val turned = Bitmap.createBitmap(picture, 0, 0, picture.width, picture.height, turn, true)
        // A cut-out keeps its see-through parts, without the empty space around it
        val cut = if (turned.hasAlpha()) subject(turned) else null
        val done = if (cut != null) Bitmap.createBitmap(turned, cut.left, cut.top, cut.width(), cut.height()) else turned
        val name = UUID.randomUUID().toString() + if (cut != null) CUT_OUT else ".jpg"
        // Written beside it first, so a half-saved photo is never used
        val part = File(folder(c), "$name.part")
        part.outputStream().use { check(done.compress(if (cut != null) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 90, it)) }
        check(part.renameTo(File(folder(c), name)))
        name
    }.getOrNull()

    /** Where the picture is, if a good part around it is see-through; otherwise null. */
    private fun subject(b: Bitmap): Rect? {
        val row = IntArray(b.width)
        val box = Rect(b.width, b.height, 0, 0); var clear = 0
        for (y in 0 until b.height) {
            b.getPixels(row, 0, b.width, 0, y, b.width, 1)
            for (x in row.indices) if (row[x] ushr 24 < 40) clear++ else {
                if (x < box.left) box.left = x
                if (x >= box.right) box.right = x + 1
                if (y < box.top) box.top = y
                box.bottom = y + 1
            }
        }
        return box.takeIf { clear > b.width * b.height / 50 && it.width() > 8 && it.height() > 8 }
    }

    /** True for a photo whose background was removed before it was picked. */
    fun isCutOut(name: String) = name.endsWith(CUT_OUT)

    /** The photos where nobody has said yet what stands in front. A cut-out says it by itself. */
    fun unpainted(look: Look) = look.photos.filter { it !in look.fronts && !isCutOut(it) }

    /** Puts a cut-out on white, for frames that need a whole picture. */
    fun onWhite(b: Bitmap): Bitmap {
        if (!b.hasAlpha()) return b
        return Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888).also { Canvas(it).apply { drawColor(-1); drawBitmap(b, 0f, 0f, null) } }
    }

    /** Saves what stands in front of a photo: a picture that is only solid there. */
    fun addFront(c: Context, mask: Bitmap): String? = runCatching {
        val name = "${UUID.randomUUID()}.front.png"
        val part = File(folder(c), "$name.part")
        part.outputStream().use { check(mask.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        check(part.renameTo(File(folder(c), name)))
        name
    }.getOrNull()

    private fun sample(long: Int, wanted: Int): Int {
        var n = 1
        while (long / (n * 2) >= wanted) n *= 2
        return n
    }

    private fun rotation(exif: ExifInterface) = Matrix().apply {
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(-90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(-90f)
        }
    }

    /** Photos stay in memory while the settings are open, so moving things is smooth. */
    private var open: android.util.LruCache<String, Bitmap>? = null

    fun editing(on: Boolean) { open = if (on) android.util.LruCache(5) else null }

    /** The photo, not much bigger than [wanted] pixels, or null if it is gone. */
    fun load(c: Context, name: String, wanted: Int): Bitmap? {
        val kept = open
        kept?.get("$name $wanted")?.let { return it }
        return read(c, name, wanted)?.also { kept?.put("$name $wanted", it) }
    }

    private fun read(c: Context, name: String, wanted: Int): Bitmap? = runCatching {
        val path = (file(c, name) ?: return null).path
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, size)
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample(minOf(size.outWidth, size.outHeight), wanted) })
    }.getOrNull()

    /** [count] photos to show now, starting with a new one every hour or every day. */
    fun now(look: Look, count: Int = 1, now: Long = Now.millis(), zone: ZoneId = ZoneId.systemDefault()): List<String> {
        if (look.photos.isEmpty()) return emptyList()
        val time = Instant.ofEpochMilli(now).atZone(zone)
        val day = time.toLocalDate().toEpochDay()
        val turn = if (look.hourly) day * 24 + time.hour else day
        return List(count) { look.photos[Math.floorMod(turn + it, look.photos.size.toLong()).toInt()] }
    }

    /** Deletes copies that no widget uses any more. Fresh ones stay: they may be in the editor right now. */
    fun tidy(c: Context, now: Long = System.currentTimeMillis()) {
        val used = LookStore.everything(c)
        folder(c).listFiles().orEmpty().forEach { f ->
            if (now - f.lastModified() > 24 * 3_600_000L && used.none { it.contains(f.name) }) f.delete()
        }
    }
}
