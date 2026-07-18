package com.royorange.foodpiration.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupSummary(val formatVersion: Int, val foodCount: Int, val photoCount: Int, val exportedAt: String)
enum class RestoreMode { REPLACE, MERGE }

class BackupManager(private val context: Context, private val repository: FoodRepository) {
    suspend fun export(treeUri: Uri): String = withContext(Dispatchers.IO) {
        val foods = repository.getAll()
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: error("无法访问所选目录")
        val file = root.createFile("application/zip", "Foodpiration-backup-$stamp.zip") ?: error("无法创建备份文件")
        context.contentResolver.openOutputStream(file.uri, "w")!!.use { output -> writeBackup(output, foods) }
        file.name ?: "Foodpiration backup"
    }

    suspend fun createShareUri(): Uri = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "shared_backups").apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - SHARE_CACHE_MAX_AGE
        directory.listFiles()?.filter { it.lastModified() < cutoff }?.forEach(File::delete)
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        val target = File(directory, "Foodpiration-backup-$stamp.zip")
        target.outputStream().use { writeBackup(it, repository.getAll()) }
        FileProvider.getUriForFile(context, "${context.packageName}.files", target)
    }

    private fun writeBackup(output: OutputStream, foods: List<FoodItem>) {
        ZipOutputStream(output).use { zip ->
            val photos = foods.mapNotNull { it.photoPath }.map(::File).filter(File::isFile)
            val manifest = JSONObject().apply {
                put("formatVersion", FORMAT_VERSION); put("exportedAt", LocalDateTime.now().toString())
                put("foodCount", foods.size); put("photoCount", photos.size)
            }
            zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("foods.json")); zip.write(toJson(foods).toString().toByteArray()); zip.closeEntry()
            foods.forEach { food ->
                val photo = food.photoPath?.let(::File)?.takeIf(File::isFile) ?: return@forEach
                zip.putNextEntry(ZipEntry("photos/${food.uuid}.${photo.extension.ifBlank { "jpg" }}"))
                photo.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
            }
        }
    }

    suspend fun inspect(uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val entries = readZip(uri, false)
        val manifest = JSONObject(entries["manifest.json"]?.decodeToString() ?: error("缺少 manifest.json"))
        val version = manifest.getInt("formatVersion")
        require(version in 1..FORMAT_VERSION) { "不支持的备份版本 $version" }
        BackupSummary(version, manifest.getInt("foodCount"), manifest.optInt("photoCount"), manifest.getString("exportedAt"))
    }

    suspend fun restore(uri: Uri, mode: RestoreMode): Int = withContext(Dispatchers.IO) {
        val entries = readZip(uri, true)
        val manifest = JSONObject(entries["manifest.json"]?.decodeToString() ?: error("缺少 manifest.json"))
        require(manifest.getInt("formatVersion") in 1..FORMAT_VERSION) { "不支持的备份版本" }
        val foods = fromJson(JSONArray(entries["foods.json"]?.decodeToString() ?: error("缺少 foods.json"))).map { food ->
            val photoEntry = entries.keys.firstOrNull { it.startsWith("photos/${food.uuid}.") }
            if (photoEntry == null) food.copy(photoPath = null) else {
                val extension = photoEntry.substringAfterLast('.', "jpg")
                val target = File(context.filesDir, "food_photos/${food.uuid}.$extension")
                target.parentFile?.mkdirs(); target.writeBytes(entries.getValue(photoEntry)); food.copy(photoPath = target.absolutePath)
            }
        }
        if (mode == RestoreMode.REPLACE) repository.replaceAll(foods) else repository.merge(foods)
        foods.size
    }

    private fun readZip(uri: Uri, includePhotos: Boolean): Map<String, ByteArray> {
        val result = mutableMapOf<String, ByteArray>()
        val seen = mutableSetOf<String>()
        var total = 0L
        var entryCount = 0
        context.contentResolver.openInputStream(uri)!!.use { input ->
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entryCount++
                    require(entryCount <= MAX_ENTRIES) { "备份包含过多文件" }
                    val name = entry.name.replace('\\', '/')
                    require(!name.startsWith('/') && ".." !in name.split('/')) { "备份包含不安全路径" }
                    require(!entry.isDirectory) { "备份不应包含目录条目" }
                    require(seen.add(name)) { "备份包含重复文件：$name" }
                    val isPhoto = name.startsWith("photos/") && name.removePrefix("photos/").let { it.isNotBlank() && '/' !in it }
                    require(name == "manifest.json" || name == "foods.json" || isPhoto) { "备份包含未知文件：$name" }
                    if (name == "manifest.json" || name == "foods.json" || includePhotos && isPhoto) {
                        val bytes = readEntry(zip); total += bytes.size
                        require(total <= MAX_UNCOMPRESSED) { "备份解压后过大" }
                        result[name] = bytes
                    }
                    zip.closeEntry()
                }
            }
        }
        return result
    }

    private fun readEntry(zip: ZipInputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var size = 0L
        while (true) {
            val count = zip.read(buffer)
            if (count < 0) break
            size += count
            require(size <= MAX_ENTRY_UNCOMPRESSED) { "备份中的单个文件过大" }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun toJson(foods: List<FoodItem>) = JSONArray().apply { foods.forEach { f -> put(JSONObject().apply {
        put("uuid", f.uuid); put("name", f.name); putNullable("tag", f.tag); putNullable("customLabel", f.customLabel); putNullable("productionDate", f.productionDate?.toString())
        putNullable("shelfLifeValue", f.shelfLifeValue); putNullable("shelfLifeUnit", f.shelfLifeUnit?.name); put("expiryDate", f.expiryDate.toString())
        putNullable("location", f.location); putNullable("quantity", f.quantity); putNullable("quantityUnit", f.quantityUnit)
        put("remindDay", f.remindDay); put("remindWeek", f.remindWeek); put("remindMonth", f.remindMonth); put("remindTwoMonths", f.remindTwoMonths); put("remindThreeMonths", f.remindThreeMonths)
        put("status", f.status.name); put("createdAt", f.createdAt); put("updatedAt", f.updatedAt); putNullable("consumedAt", f.consumedAt)
    }) } }

    private fun fromJson(array: JSONArray) = buildList { for (i in 0 until array.length()) add(array.getJSONObject(i).let { o -> FoodItem(
        uuid = o.getString("uuid"), name = o.getString("name"), tag = o.stringOrNull("tag"), customLabel = o.stringOrNull("customLabel"), productionDate = o.stringOrNull("productionDate")?.let(java.time.LocalDate::parse),
        shelfLifeValue = o.intOrNull("shelfLifeValue"), shelfLifeUnit = o.stringOrNull("shelfLifeUnit")?.let(ShelfLifeUnit::valueOf), expiryDate = java.time.LocalDate.parse(o.getString("expiryDate")),
        location = o.stringOrNull("location"), quantity = o.stringOrNull("quantity"), quantityUnit = o.stringOrNull("quantityUnit"),
        remindDay = o.optBoolean("remindDay", true), remindWeek = o.optBoolean("remindWeek", true), remindMonth = o.optBoolean("remindMonth"), remindTwoMonths = o.optBoolean("remindTwoMonths"), remindThreeMonths = o.optBoolean("remindThreeMonths"),
        status = FoodStatus.valueOf(o.optString("status", "ACTIVE")), createdAt = o.optLong("createdAt", System.currentTimeMillis()), updatedAt = o.optLong("updatedAt", System.currentTimeMillis()), consumedAt = o.longOrNull("consumedAt")
    ) }) }

    private fun JSONObject.putNullable(key: String, value: Any?) { put(key, value ?: JSONObject.NULL) }
    private fun JSONObject.stringOrNull(key: String) = if (isNull(key)) null else optString(key).takeIf(String::isNotBlank)
    private fun JSONObject.intOrNull(key: String) = if (isNull(key)) null else getInt(key)
    private fun JSONObject.longOrNull(key: String) = if (isNull(key)) null else getLong(key)

    companion object {
        const val FORMAT_VERSION = 3
        const val MAX_ENTRIES = 1_000
        const val MAX_ENTRY_UNCOMPRESSED = 64L * 1024 * 1024
        const val MAX_UNCOMPRESSED = 250L * 1024 * 1024
        const val SHARE_CACHE_MAX_AGE = 24L * 60 * 60 * 1_000
    }
}
