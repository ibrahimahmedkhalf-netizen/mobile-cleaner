package eg.nadeef.cleaner.data

import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import eg.nadeef.cleaner.domain.StorageSummary

class StorageRepository(private val context: Context) {

    fun summary(): StorageSummary {
        val stat = runCatching { StatFs(Environment.getDataDirectory().absolutePath) }.getOrNull()
        val total = stat?.totalBytes ?: 0L
        val free = stat?.availableBytes ?: 0L

        val uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.MEDIA_TYPE
        )
        var images = 0L
        var video = 0L
        var audio = 0L
        var docs = 0L
        runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val typeCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                while (c.moveToNext()) {
                    val size = c.getLong(sizeCol)
                    when (c.getInt(typeCol)) {
                        MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> images += size
                        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> video += size
                        MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO -> audio += size
                        else -> docs += size
                    }
                }
            }
        }
        return StorageSummary(
            totalBytes = total,
            freeBytes = free,
            imagesBytes = images,
            videoBytes = video,
            audioBytes = audio,
            docsBytes = docs
        )
    }
}
