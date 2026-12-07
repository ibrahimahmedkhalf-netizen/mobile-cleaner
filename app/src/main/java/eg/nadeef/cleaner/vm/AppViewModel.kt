package eg.nadeef.cleaner.vm

import android.app.Application
import android.content.IntentSender
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import eg.nadeef.cleaner.data.BatteryRepository
import eg.nadeef.cleaner.data.JunkRepository
import eg.nadeef.cleaner.data.MediaFile
import eg.nadeef.cleaner.data.MediaRepository
import eg.nadeef.cleaner.data.Prefs
import eg.nadeef.cleaner.data.StorageRepository
import eg.nadeef.cleaner.domain.BatteryReading
import eg.nadeef.cleaner.domain.DuplicateGroup
import eg.nadeef.cleaner.domain.StorageSummary
import eg.nadeef.cleaner.domain.extraIds
import eg.nadeef.cleaner.domain.groupByHash
import eg.nadeef.cleaner.domain.sizeBuckets
import eg.nadeef.cleaner.domain.totalCopies
import eg.nadeef.cleaner.domain.totalWasted
import eg.nadeef.cleaner.text.Lang
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DupUiState(
    val scanning: Boolean = false,
    val scanned: Boolean = false,
    val hashed: Int = 0,
    val toHash: Int = 0,
    val groups: List<DuplicateGroup> = emptyList(),
    val selected: Set<Long> = emptySet(),
    val messageKey: String? = null,
    val messageArgs: List<String> = emptyList()
) {
    val wasted: Long get() = totalWasted(groups)
    val copies: Int get() = totalCopies(groups)
    val selectedBytes: Long
        get() = groups.flatMap { it.items }.filter { it.id in selected }.sumOf { it.size }
}

data class LargeUiState(
    val scanning: Boolean = false,
    val scanned: Boolean = false,
    val files: List<MediaFile> = emptyList(),
    val messageKey: String? = null,
    val messageArgs: List<String> = emptyList()
)

data class JunkUiState(
    val scanning: Boolean = false,
    val scanned: Boolean = false,
    val cacheBytes: Long = 0L,
    val emptyFiles: List<MediaFile> = emptyList(),
    val tempFiles: List<MediaFile> = emptyList(),
    val emptyDirs: List<DocumentFile> = emptyList(),
    val foldersScanned: Boolean = false,
    val messageKey: String? = null,
    val messageArgs: List<String> = emptyList()
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)
    private val media = MediaRepository(app)
    private val storageRepo = StorageRepository(app)
    private val junkRepo = JunkRepository(app)
    private val batteryRepo = BatteryRepository(app)

    val lang = MutableStateFlow(prefs.lang)
    val theme = MutableStateFlow(prefs.theme)

    val storage = MutableStateFlow<StorageSummary?>(null)
    val battery = MutableStateFlow<BatteryReading?>(null)
    val screenOnMillis = MutableStateFlow<Long?>(null)
    val usageAccess = MutableStateFlow(false)
    val hasPermission = MutableStateFlow(media.hasMediaPermission())

    val dupes = MutableStateFlow(DupUiState())
    val large = MutableStateFlow(LargeUiState())
    val junk = MutableStateFlow(JunkUiState())

    private var filesById: Map<Long, MediaFile> = emptyMap()

    init {
        refreshStorage()
        refreshBattery()
    }

    /** Runs the three scans once, so the home screen shows real numbers. */
    fun ensureScanned() {
        if (!media.hasMediaPermission()) {
            hasPermission.value = false
            return
        }
        if (!dupes.value.scanned && !dupes.value.scanning) scanDuplicates()
        if (!large.value.scanned && !large.value.scanning) scanLarge()
        if (!junk.value.scanned && !junk.value.scanning) scanJunk()
    }

    // ---------- preferences ----------

    fun setLang(value: Lang) {
        prefs.lang = value
        lang.value = value
    }

    fun setTheme(value: Int) {
        prefs.theme = value
        theme.value = value
    }

    // ---------- permissions ----------

    fun permissionsToRequest(): Array<String> = media.permissionsToRequest()

    fun onPermissionResult() {
        val granted = media.hasMediaPermission()
        hasPermission.value = granted
        if (granted) {
            refreshStorage()
            scanDuplicates()
        }
    }

    // ---------- storage ----------

    fun refreshStorage() {
        viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) { storageRepo.summary() }
            storage.value = summary
        }
    }

    // ---------- battery ----------

    fun refreshBattery() {
        viewModelScope.launch {
            val reading = withContext(Dispatchers.IO) { batteryRepo.read() }
            battery.value = reading
            val access = withContext(Dispatchers.IO) { batteryRepo.hasUsageAccess() }
            usageAccess.value = access
            screenOnMillis.value = withContext(Dispatchers.IO) { batteryRepo.screenOnMillis24h() }
        }
    }

    // ---------- duplicates ----------

    fun scanDuplicates() {
        if (dupes.value.scanning) return
        if (!media.hasMediaPermission()) {
            hasPermission.value = false
            dupes.update { it.copy(messageKey = "dupes_no_permission", messageArgs = emptyList()) }
            return
        }
        dupes.update {
            it.copy(
                scanning = true, scanned = false, groups = emptyList(), selected = emptySet(),
                hashed = 0, toHash = 0, messageKey = null, messageArgs = emptyList()
            )
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val all = media.queryAll()
                filesById = all.associateBy { it.id }
                var buckets = sizeBuckets(all.map { it.toCandidate() }, MediaRepository.MIN_DUPLICATE_SIZE)
                var total = buckets.sumOf { it.size }
                if (total > MediaRepository.MAX_FILES_TO_HASH) {
                    var running = 0
                    buckets = buckets.takeWhile { bucket ->
                        val fits = running + bucket.size <= MediaRepository.MAX_FILES_TO_HASH
                        if (fits) running += bucket.size
                        fits
                    }
                    total = buckets.sumOf { it.size }
                }
                dupes.update { it.copy(toHash = total) }
                var done = 0
                val groups = groupByHash(buckets) { candidate ->
                    done++
                    if (done % 4 == 0 || done == total) {
                        dupes.update { it.copy(hashed = done) }
                    }
                    val file = filesById[candidate.id]
                    if (file == null) null else media.hash(file.uri, file.size)
                }
                groups
            }
            dupes.update { it.copy(scanning = false, scanned = true, groups = result, hashed = result.size) }
        }
    }

    fun toggleSelected(id: Long) {
        dupes.update {
            val next = if (id in it.selected) it.selected - id else it.selected + id
            it.copy(selected = next)
        }
    }

    fun selectExtras() {
        dupes.update { it.copy(selected = extraIds(it.groups)) }
    }

    fun clearSelection() {
        dupes.update { it.copy(selected = emptySet()) }
    }

    fun selectedUris(): List<Uri> {
        val state = dupes.value
        return state.groups
            .flatMap { it.items }
            .filter { it.id in state.selected }
            .mapNotNull { filesById[it.id]?.uri }
    }

    // ---------- large files ----------

    fun scanLarge() {
        if (large.value.scanning) return
        if (!media.hasMediaPermission()) {
            hasPermission.value = false
            large.update { it.copy(messageKey = "dupes_no_permission") }
            return
        }
        large.update { it.copy(scanning = true, scanned = false, messageKey = null) }
        viewModelScope.launch {
            val files = withContext(Dispatchers.IO) {
                val list = media.queryAll(limit = LARGE_FILE_COUNT)
                filesById = filesById + list.associateBy { it.id }
                list
            }
            large.update { it.copy(scanning = false, scanned = true, files = files) }
        }
    }

    // ---------- junk ----------

    fun scanJunk() {
        if (junk.value.scanning) return
        junk.update { it.copy(scanning = true, scanned = false, messageKey = null) }
        viewModelScope.launch {
            val (cacheBytes, candidates) = withContext(Dispatchers.IO) {
                val bytes = junkRepo.cacheBytes()
                val list = if (media.hasMediaPermission()) media.queryJunkCandidates() else emptyList()
                filesById = filesById + list.associateBy { it.id }
                bytes to list
            }
            val empty = candidates.filter { it.size == 0L }
            val temp = candidates.filter { it.size > 0L }
            junk.update {
                it.copy(
                    scanning = false, scanned = true, cacheBytes = cacheBytes,
                    emptyFiles = empty, tempFiles = temp
                )
            }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) { junkRepo.clearCache() }
            junk.update {
                it.copy(
                    cacheBytes = junkRepo.cacheBytes(),
                    messageKey = "junk_cache_cleared",
                    messageArgs = listOf(freed.toString())
                )
            }
        }
    }

    fun findEmptyDirs(treeUri: Uri) {
        viewModelScope.launch {
            val dirs = withContext(Dispatchers.IO) { junkRepo.findEmptyDirs(treeUri) }
            junk.update { it.copy(emptyDirs = dirs, foldersScanned = true, messageKey = null) }
        }
    }

    fun deleteEmptyDirs() {
        viewModelScope.launch {
            val dirs = junk.value.emptyDirs
            val deleted = withContext(Dispatchers.IO) { junkRepo.deleteDirs(dirs) }
            junk.update {
                it.copy(
                    emptyDirs = emptyList(),
                    messageKey = "junk_folders_deleted",
                    messageArgs = listOf(deleted.toString())
                )
            }
        }
    }

    fun junkUris(): List<Uri> =
        (junk.value.emptyFiles + junk.value.tempFiles).map { it.uri }

    // ---------- deletion ----------

    fun trashIntent(uris: List<Uri>): IntentSender? = media.trashIntent(uris)

    fun supportsTrash(): Boolean = media.supportsTrash()

    /** Android 10 path only: immediate delete. */
    fun deleteDirect(uris: List<Uri>) {
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) { media.deleteDirect(uris) }
            dupes.update {
                it.copy(messageKey = "dupes_deleted_n", messageArgs = listOf(deleted.toString()), selected = emptySet())
            }
            refreshAfterDelete()
        }
    }

    fun onTrashResult(ok: Boolean) {
        dupes.update {
            it.copy(
                selected = emptySet(),
                messageKey = if (ok) "dupes_trash_done" else "error_generic",
                messageArgs = emptyList()
            )
        }
        if (ok) refreshAfterDelete()
    }

    fun refreshAfterDelete() {
        refreshStorage()
        if (dupes.value.scanned) scanDuplicates()
        if (large.value.scanned) scanLarge()
        if (junk.value.scanned) scanJunk()
    }

    companion object {
        const val LARGE_FILE_COUNT = 100
    }
}
