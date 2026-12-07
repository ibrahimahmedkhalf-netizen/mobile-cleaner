package eg.nadeef.cleaner.data

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File

/**
 * The junk this app can honestly reach: its own cache (fully clearable) and,
 * with the user's permission, empty folders inside a folder they pick.
 */
class JunkRepository(private val context: Context) {

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return runCatching {
            dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }.getOrDefault(0L)
    }

    fun cacheBytes(): Long = dirSize(context.cacheDir) + dirSize(context.externalCacheDir)

    /** Empties the app's own cache directories. Returns the bytes actually freed. */
    fun clearCache(): Long {
        val before = cacheBytes()
        listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { dir ->
            runCatching {
                dir.listFiles()?.forEach { child -> child.deleteRecursively() }
            }
        }
        val after = cacheBytes()
        return (before - after).coerceAtLeast(0L)
    }

    /**
     * Walks a folder the user picked through the system picker and returns the
     * empty folders inside it. Depth and node counts are capped so a huge tree
     * cannot hang the app.
     */
    fun findEmptyDirs(treeUri: Uri): List<DocumentFile> {
        val root = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
            ?: return emptyList()
        val empty = ArrayList<DocumentFile>()
        var visited = 0

        fun walk(dir: DocumentFile, depth: Int) {
            if (depth > MAX_DEPTH || visited > MAX_NODES) return
            val children = runCatching { dir.listFiles() }.getOrNull() ?: return
            for (child in children) {
                visited++
                if (visited > MAX_NODES) return
                if (child.isDirectory) {
                    val inner = runCatching { child.listFiles() }.getOrNull()
                    if (inner != null && inner.isEmpty()) {
                        empty.add(child)
                    } else if (inner != null) {
                        walk(child, depth + 1)
                    }
                }
            }
        }
        walk(root, 0)
        return empty
    }

    fun deleteDirs(dirs: List<DocumentFile>): Int {
        var deleted = 0
        // Deepest first, so a parent does not disappear before its child is counted.
        dirs.sortedByDescending { it.name?.length ?: 0 }.forEach { dir ->
            if (runCatching { dir.delete() }.getOrDefault(false)) deleted++
        }
        return deleted
    }

    companion object {
        const val MAX_DEPTH = 6
        const val MAX_NODES = 4000
    }
}
