package eg.nadeef.cleaner.data

import android.Manifest
import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import eg.nadeef.cleaner.domain.Candidate
import java.security.MessageDigest

data class MediaFile(
    val id: Long,
    val uri: Uri,
    val name: String,
    val size: Long,
    val mime: String?,
    val modified: Long,
    val mediaType: Int,
    val folder: String?
) {
    fun toCandidate() = Candidate(
        id = id, name = name, size = size, modified = modified,
        uriString = uri.toString(), mime = mime
    )
}

/** All MediaStore access lives here. No network, no other app's data. */
class MediaRepository(private val context: Context) {

    private val resolver get() = context.contentResolver

    fun hasMediaPermission(): Boolean {
        val images = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES)
        val video = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO)
        val partial = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )
        val legacy = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE)
        return images == PackageManager.PERMISSION_GRANTED ||
            video == PackageManager.PERMISSION_GRANTED ||
            partial == PackageManager.PERMISSION_GRANTED ||
            legacy == PackageManager.PERMISSION_GRANTED
    }

    fun permissionsToRequest(): Array<String> = if (Build.VERSION.SDK_INT >= 33) {
        arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO
        )
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private val projection = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.Files.FileColumns.DISPLAY_NAME,
        MediaStore.Files.FileColumns.SIZE,
        MediaStore.Files.FileColumns.MIME_TYPE,
        MediaStore.Files.FileColumns.DATE_MODIFIED,
        MediaStore.Files.FileColumns.MEDIA_TYPE,
        MediaStore.Files.FileColumns.RELATIVE_PATH
    )

    /** Every file MediaStore lets this app see. Returns empty when permission is missing. */
    fun queryAll(limit: Int? = null): List<MediaFile> {
        if (!hasMediaPermission()) return emptyList()
        val out = ArrayList<MediaFile>()
        val uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val sort = if (limit != null) "${MediaStore.Files.FileColumns.SIZE} DESC" else null
        runCatching {
            resolver.query(uri, projection, null, null, sort)?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val typeCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                val pathCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.RELATIVE_PATH)
                while (c.moveToNext()) {
                    if (limit != null && out.size >= limit) break
                    val id = c.getLong(idCol)
                    out.add(
                        MediaFile(
                            id = id,
                            uri = ContentUris.withAppendedId(uri, id),
                            name = c.getString(nameCol) ?: "",
                            size = c.getLong(sizeCol),
                            mime = c.getString(mimeCol),
                            modified = c.getLong(dateCol) * 1000L,
                            mediaType = c.getInt(typeCol),
                            folder = c.getString(pathCol)
                        )
                    )
                }
            }
        }
        return out
    }

    fun queryBySizes(limit: Int): List<MediaFile> = queryAll(limit)

    /** Files the app considers junk: zero bytes, or temp/thumbnail leftovers. */
    fun queryJunkCandidates(): List<MediaFile> {
        if (!hasMediaPermission()) return emptyList()
        val uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val selection = "(${MediaStore.Files.FileColumns.SIZE} = 0 OR " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.tmp' OR " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.temp' OR " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.part' OR " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '.thumb%')"
        val out = ArrayList<MediaFile>()
        runCatching {
            resolver.query(uri, projection, selection, null, null)?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val typeCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                val pathCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.RELATIVE_PATH)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    out.add(
                        MediaFile(
                            id = id,
                            uri = ContentUris.withAppendedId(uri, id),
                            name = c.getString(nameCol) ?: "",
                            size = c.getLong(sizeCol),
                            mime = c.getString(mimeCol),
                            modified = c.getLong(dateCol) * 1000L,
                            mediaType = c.getInt(typeCol),
                            folder = c.getString(pathCol)
                        )
                    )
                }
            }
        }
        return out
    }

    /**
     * Content hash used to prove two files are identical.
     * Files up to 64 MB are hashed whole; bigger ones are hashed by size plus the
     * first and last 256 KB, which is enough to identify a copy without reading gigabytes.
     */
    fun hash(uri: Uri, size: Long): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        resolver.openInputStream(uri)?.use { input ->
            if (size <= FULL_HASH_LIMIT) {
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            } else {
                digest.update("size:$size".toByteArray())
                val head = ByteArray(PARTIAL_CHUNK)
                var got = 0
                while (got < PARTIAL_CHUNK) {
                    val read = input.read(head, got, PARTIAL_CHUNK - got)
                    if (read <= 0) break
                    got += read
                }
                digest.update(head, 0, got)
                val tail = ByteArray(PARTIAL_CHUNK)
                val skip = size - PARTIAL_CHUNK
                var skipped = 0L
                while (skipped < skip) {
                    val s = input.skip(skip - skipped)
                    if (s <= 0) break
                    skipped += s
                }
                var tailGot = 0
                while (tailGot < PARTIAL_CHUNK) {
                    val read = input.read(tail, tailGot, PARTIAL_CHUNK - tailGot)
                    if (read <= 0) break
                    tailGot += read
                }
                digest.update(tail, 0, tailGot)
            }
        } ?: return null
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    /** True when the platform supports the system trash sheet (Android 11+). */
    fun supportsTrash(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    /** System confirmation sheet that moves media to the trash (restorable for 30 days). */
    fun trashIntent(uris: Collection<Uri>): IntentSender? {
        if (!supportsTrash() || uris.isEmpty()) return null
        return runCatching {
            MediaStore.createTrashRequest(resolver, uris.toList(), true).intentSender
        }.getOrNull()
    }

    fun deleteIntent(uris: Collection<Uri>): IntentSender? {
        if (!supportsTrash() || uris.isEmpty()) return null
        return runCatching {
            MediaStore.createDeleteRequest(resolver, uris.toList()).intentSender
        }.getOrNull()
    }

    /** Android 10 fallback: delete directly. Irreversible, so the UI asks first. */
    fun deleteDirect(uris: Collection<Uri>): Int {
        var deleted = 0
        for (uri in uris) {
            val n = runCatching { resolver.delete(uri, null, null) }.getOrDefault(0)
            if (n > 0) deleted++
        }
        return deleted
    }

    companion object {
        const val FULL_HASH_LIMIT = 64L * 1024 * 1024
        const val PARTIAL_CHUNK = 256 * 1024
        const val MIN_DUPLICATE_SIZE = 32L * 1024
        const val MAX_FILES_TO_HASH = 4000
    }
}
