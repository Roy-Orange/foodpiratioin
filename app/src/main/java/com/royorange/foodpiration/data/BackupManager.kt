package com.royorange.foodpiration.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupSummary(val formatVersion: Int, val foodCount: Int, val photoCount: Int, val exportedAt: String, val catalogCount: Int = 0)
enum class RestoreMode { REPLACE, MERGE }

class BackupManager(private val context: Context, private val repository: FoodRepository) {
    suspend fun export(treeUri: Uri): String = withContext(Dispatchers.IO) {
        val foods = repository.getAll()
        val catalog = repository.getBarcodeEntries()
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: error("Cannot access selected directory")
        val file = root.createFile("application/zip", "Foodpiration-backup-$stamp.zip") ?: error("Cannot create backup")
        context.contentResolver.openOutputStream(file.uri, "w")!!.use { writeBackup(it, foods, catalog) }
        file.name ?: "Foodpiration backup"
    }

    suspend fun createShareUri(): Uri = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "shared_backups").apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - SHARE_CACHE_MAX_AGE
        directory.listFiles()?.filter { it.lastModified() < cutoff }?.forEach(File::delete)
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        val target = File(directory, "Foodpiration-backup-$stamp.zip")
        target.outputStream().use { writeBackup(it, repository.getAll(), repository.getBarcodeEntries()) }
        FileProvider.getUriForFile(context, "${context.packageName}.files", target)
    }

    private fun writeBackup(output: OutputStream, foods: List<FoodItem>, catalog: List<BarcodeCatalogEntry>) {
        ZipOutputStream(output).use { zip ->
            val photos = foods.mapNotNull { food -> food.photoPath?.let(::File)?.takeIf(File::isFile)?.let { food to it } }
            val manifest = JSONObject().apply {
                put("formatVersion", FORMAT_VERSION); put("exportedAt", LocalDateTime.now().toString())
                put("foodCount", foods.size); put("photoCount", photos.size); put("catalogCount", catalog.size)
            }
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("foods.json")); zip.write(toJson(foods).toString().toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("barcode_catalog.json")); zip.write(catalogToJson(catalog).toString().toByteArray()); zip.closeEntry()
            photos.forEach { (food, photo) ->
                zip.putNextEntry(ZipEntry("photos/${food.uuid}.${safeExtension(photo.extension)}"))
                photo.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
            }
        }
    }

    suspend fun inspect(uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val parsed = parseAndStage(uri)
        try { parsed.summary } finally { parsed.stagingDir.deleteRecursively() }
    }

    suspend fun restore(uri: Uri, mode: RestoreMode): Int = withContext(Dispatchers.IO) {
        val parsed = parseAndStage(uri)
        val promoted = mutableListOf<File>()
        var committed = false
        try {
            val localByUuid = repository.getAll().associateBy { it.uuid }
            val winners = parsed.foods.filter { incoming ->
                mode == RestoreMode.REPLACE || localByUuid[incoming.uuid]?.let { incoming.updatedAt > it.updatedAt } != false
            }
            val photoDirectory = File(context.filesDir, "food_photos").apply { mkdirs() }
            val token = UUID.randomUUID().toString()
            val restoredByUuid = winners.associate { food ->
                val staged = parsed.photos[food.uuid]
                val newPath = staged?.let {
                    val target = File(photoDirectory, "${food.uuid}-restore-$token.${safeExtension(it.extension)}")
                    promoted += target
                    it.copyTo(target, overwrite = false)
                    target.absolutePath
                }
                food.uuid to food.copy(photoPath = newPath)
            }
            val restored = parsed.foods.map { restoredByUuid[it.uuid] ?: it }
            // Finish the transaction and record its result together, even if the caller leaves.
            withContext(NonCancellable) {
                repository.restoreBackup(restored, parsed.catalog, mode)
                committed = true
            }

            val oldPaths = if (mode == RestoreMode.REPLACE) localByUuid.values.mapNotNull { it.photoPath }
            else winners.mapNotNull { localByUuid[it.uuid]?.photoPath }
            val retained = restoredByUuid.values.mapNotNullTo(mutableSetOf()) { it.photoPath }
            oldPaths.filterNot { it in retained }.forEach { runCatching { File(it).delete() } }
            parsed.foods.size
        } catch (error: Throwable) {
            if (!committed) promoted.forEach { runCatching { it.delete() } }
            throw error
        } finally {
            runCatching { parsed.stagingDir.deleteRecursively() }
        }
    }

    private data class ParsedBackup(
        val summary: BackupSummary,
        val foods: List<FoodItem>,
        val catalog: List<BarcodeCatalogEntry>,
        val photos: Map<String, File>,
        val stagingDir: File,
    )

    /** Reads metadata into bounded memory and streams photos to a disposable directory. */
    private fun parseAndStage(uri: Uri): ParsedBackup {
        val staging = File(context.cacheDir, "restore-${UUID.randomUUID()}").apply { mkdirs() }
        try {
            var manifestBytes: ByteArray? = null
            var foodsBytes: ByteArray? = null
            var catalogBytes: ByteArray? = null
            val photos = mutableMapOf<String, File>()
            val seen = mutableSetOf<String>()
            var total = 0L
            var count = 0
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        count++
                        require(count <= MAX_ENTRIES) { "Backup contains too many entries" }
                        val name = entry.name.replace('\\', '/')
                        require(!entry.isDirectory && !name.startsWith('/') && ".." !in name.split('/')) { "Unsafe backup entry" }
                        require(seen.add(name)) { "Duplicate backup entry: $name" }
                        val photoName = name.removePrefix("photos/")
                        val isPhoto = name.startsWith("photos/") && photoName.isNotBlank() && '/' !in photoName
                        require(name == "manifest.json" || name == "foods.json" || name == "barcode_catalog.json" || isPhoto) { "Unknown backup entry: $name" }
                        when (name) {
                            "manifest.json" -> manifestBytes = readMetadata(zip, MAX_METADATA_BYTES).also { total += it.size }
                            "foods.json" -> foodsBytes = readMetadata(zip, MAX_METADATA_BYTES).also { total += it.size }
                            "barcode_catalog.json" -> catalogBytes = readMetadata(zip, MAX_METADATA_BYTES).also { total += it.size }
                            else -> {
                                val uuidText = photoName.substringBeforeLast('.', "")
                                require(isCanonicalUuid(uuidText)) { "Invalid photo UUID" }
                                require(uuidText !in photos) { "Multiple photos for UUID $uuidText" }
                                val extension = safeExtension(photoName.substringAfterLast('.', "jpg"))
                                val target = File(staging, "$uuidText.$extension")
                                total += copyEntry(zip, target)
                                photos[uuidText] = target
                            }
                        }
                        require(total <= MAX_UNCOMPRESSED) { "Backup is too large when expanded" }
                        zip.closeEntry()
                    }
                }
            } ?: error("Cannot read backup")

            val manifest = JSONObject(manifestBytes?.decodeToString() ?: error("Missing manifest.json"))
            val version = manifest.getInt("formatVersion")
            require(version in 1..FORMAT_VERSION) { "Unsupported backup version $version" }
            val summary = BackupSummary(version, manifest.getInt("foodCount"), manifest.getInt("photoCount"), manifest.getString("exportedAt"), manifest.optInt("catalogCount"))
            require(summary.foodCount >= 0 && summary.photoCount >= 0) { "Invalid manifest counts" }
            val foods = fromJson(JSONArray(foodsBytes?.decodeToString() ?: error("Missing foods.json")))
            val catalog = catalogBytes?.let { catalogFromJson(JSONArray(it.decodeToString())) } ?: emptyList()
            require(foods.size == summary.foodCount) { "Manifest foodCount does not match foods.json" }
            require(photos.size == summary.photoCount) { "Manifest photoCount does not match ZIP photos" }
            require(catalog.size == summary.catalogCount) { "Manifest catalogCount does not match barcode_catalog.json" }
            val uuids = mutableSetOf<String>()
            foods.forEach { require(isCanonicalUuid(it.uuid)) { "Invalid food UUID" }; require(uuids.add(it.uuid)) { "Duplicate food UUID" } }
            require(photos.keys.all { it in uuids }) { "Backup contains a photo without a food" }
            require(catalog.map { it.barcode }.toSet().size == catalog.size) { "Duplicate catalog barcode" }
            return ParsedBackup(summary, foods, catalog, photos, staging)
        } catch (error: Throwable) {
            staging.deleteRecursively()
            throw error
        }
    }

    private fun readMetadata(zip: ZipInputStream, limit: Long): ByteArray {
        val output = ByteArrayOutputStream()
        copyBounded(zip, limit) { bytes, count -> output.write(bytes, 0, count) }
        return output.toByteArray()
    }

    private fun copyEntry(zip: ZipInputStream, target: File): Long = target.outputStream().use { output ->
        copyBounded(zip, MAX_ENTRY_UNCOMPRESSED) { bytes, count -> output.write(bytes, 0, count) }
    }

    private inline fun copyBounded(zip: ZipInputStream, limit: Long, write: (ByteArray, Int) -> Unit): Long {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var size = 0L
        while (true) {
            val count = zip.read(buffer)
            if (count < 0) break
            size += count
            require(size <= limit) { "Backup entry is too large" }
            write(buffer, count)
        }
        return size
    }

    private fun safeExtension(raw: String): String = raw.lowercase().takeIf { it.matches(Regex("[a-z0-9]{1,8}")) } ?: "jpg"
    private fun isCanonicalUuid(raw: String): Boolean = runCatching { UUID.fromString(raw).toString() == raw.lowercase() }.getOrDefault(false)

    private fun toJson(foods: List<FoodItem>) = JSONArray().apply { foods.forEach { f -> put(JSONObject().apply {
        put("uuid", f.uuid); put("name", f.name); putNullable("barcode", f.barcode); putNullable("tag", f.tag); putNullable("customLabel", f.customLabel); putNullable("productionDate", f.productionDate?.toString())
        putNullable("shelfLifeValue", f.shelfLifeValue); putNullable("shelfLifeUnit", f.shelfLifeUnit?.name); put("expiryDate", f.expiryDate.toString())
        putNullable("location", f.location); putNullable("quantity", f.quantity); putNullable("quantityUnit", f.quantityUnit)
        put("remindDay", f.remindDay); put("remindWeek", f.remindWeek); put("remindMonth", f.remindMonth); put("remindTwoMonths", f.remindTwoMonths); put("remindThreeMonths", f.remindThreeMonths)
        put("status", f.status.name); put("createdAt", f.createdAt); put("updatedAt", f.updatedAt); putNullable("consumedAt", f.consumedAt)
    }) } }

    private fun fromJson(array: JSONArray) = buildList { for (i in 0 until array.length()) add(array.getJSONObject(i).let { o -> FoodItem(
        uuid = o.getString("uuid"), name = o.getString("name"), barcode = o.stringOrNull("barcode"), tag = o.stringOrNull("tag"), customLabel = o.stringOrNull("customLabel"), productionDate = o.stringOrNull("productionDate")?.let(java.time.LocalDate::parse),
        shelfLifeValue = o.intOrNull("shelfLifeValue"), shelfLifeUnit = o.stringOrNull("shelfLifeUnit")?.let(ShelfLifeUnit::valueOf), expiryDate = java.time.LocalDate.parse(o.getString("expiryDate")),
        location = o.stringOrNull("location"), quantity = o.stringOrNull("quantity"), quantityUnit = o.stringOrNull("quantityUnit"),
        remindDay = o.optBoolean("remindDay", true), remindWeek = o.optBoolean("remindWeek", true), remindMonth = o.optBoolean("remindMonth"), remindTwoMonths = o.optBoolean("remindTwoMonths"), remindThreeMonths = o.optBoolean("remindThreeMonths"),
        status = FoodStatus.valueOf(o.optString("status", "ACTIVE")), createdAt = o.optLong("createdAt", System.currentTimeMillis()), updatedAt = o.optLong("updatedAt", System.currentTimeMillis()), consumedAt = o.longOrNull("consumedAt")
    ) }) }

    private fun catalogToJson(entries: List<BarcodeCatalogEntry>) = JSONArray().apply {
        entries.forEach { entry -> put(JSONObject().apply {
            put("barcode", entry.barcode)
            put("preferredName", entry.preferredName)
            put("source", entry.source.name)
            put("updatedAt", entry.updatedAt)
        }) }
    }

    private fun catalogFromJson(array: JSONArray) = buildList {
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val barcode = BarcodeNormalizer.normalize(item.getString("barcode"))
                ?: error("Invalid catalog barcode")
            val preferredName = item.getString("preferredName").trim()
            require(preferredName.isNotEmpty()) { "Empty catalog name" }
            add(BarcodeCatalogEntry(
                barcode = barcode,
                preferredName = preferredName,
                source = BarcodeNameSource.valueOf(item.getString("source")),
                updatedAt = item.getLong("updatedAt"),
            ))
        }
    }

    private fun JSONObject.putNullable(key: String, value: Any?) { put(key, value ?: JSONObject.NULL) }
    private fun JSONObject.stringOrNull(key: String) = if (isNull(key)) null else optString(key).takeIf(String::isNotBlank)
    private fun JSONObject.intOrNull(key: String) = if (isNull(key)) null else getInt(key)
    private fun JSONObject.longOrNull(key: String) = if (isNull(key)) null else getLong(key)

    companion object {
        const val FORMAT_VERSION = 4
        const val MAX_ENTRIES = 1_000
        const val MAX_METADATA_BYTES = 8L * 1024 * 1024
        const val MAX_ENTRY_UNCOMPRESSED = 64L * 1024 * 1024
        const val MAX_UNCOMPRESSED = 250L * 1024 * 1024
        const val SHARE_CACHE_MAX_AGE = 24L * 60 * 60 * 1_000
    }
}
