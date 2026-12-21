package com.example.data.system

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.provider.OpenableColumns
import com.example.data.local.BgsDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

data class StorageDiagnostics(
    val totalBytes: Long,
    val freeBytes: Long,
    val usedBytes: Long,
    val appDatabaseBytes: Long,
    val appFilesBytes: Long
)

data class NetworkDiagnostics(
    val isConnected: Boolean,
    val hasValidatedInternet: Boolean,
    val transportLabel: String,
    val isMetered: Boolean
)

data class SecurityPosture(
    val apiLevel: Int,
    val androidRelease: String,
    val securityPatch: String,
    val abi: String,
    val allowBackupDisabled: Boolean = true
)

data class ImportedFileMeta(
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256: String,
    val textPreview: String? = null
)

class SystemInspector(private val context: Context) {

    fun inspectStorage(): StorageDiagnostics {
        val path = context.filesDir
        val stat = runCatching { StatFs(path.path) }.getOrNull()
        val total = stat?.totalBytes ?: 0L
        val free = stat?.availableBytes ?: 0L
        val used = (total - free).coerceAtLeast(0L)
        val dbFile = context.getDatabasePath(BgsDatabase.DB_NAME)
        val dbSize = if (dbFile.exists()) dbFile.length() else 0L
        val filesSize = runCatching {
            path.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }.getOrDefault(0L)
        return StorageDiagnostics(
            totalBytes = total,
            freeBytes = free,
            usedBytes = used,
            appDatabaseBytes = dbSize,
            appFilesBytes = filesSize
        )
    }

    fun inspectNetwork(): NetworkDiagnostics {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkDiagnostics(false, false, "Unavailable", false)
        val active = cm.activeNetwork
            ?: return NetworkDiagnostics(false, false, "Offline", false)
        val caps = cm.getNetworkCapabilities(active)
            ?: return NetworkDiagnostics(false, false, "Offline", false)
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val internet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val metered = cm.isActiveNetworkMetered
        return NetworkDiagnostics(
            isConnected = internet,
            hasValidatedInternet = validated,
            transportLabel = transport,
            isMetered = metered
        )
    }

    fun inspectSecurity(): SecurityPosture {
        return SecurityPosture(
            apiLevel = Build.VERSION.SDK_INT,
            androidRelease = Build.VERSION.RELEASE ?: "Unknown",
            securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Build.VERSION.SECURITY_PATCH ?: "Unknown"
            } else {
                "N/A"
            },
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown",
            allowBackupDisabled = true
        )
    }

    suspend fun inspectAndHashUri(uri: Uri, captureTextPreview: Boolean = false): Result<ImportedFileMeta> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                var displayName = "imported_file"
                var size = 0L
                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                    }
                }
                val mime = resolver.getType(uri) ?: "application/octet-stream"
                val digest = MessageDigest.getInstance("SHA-256")
                var bytesReadTotal = 0L
                val previewBytes = java.io.ByteArrayOutputStream()
                resolver.openInputStream(uri)?.use { stream ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                        bytesReadTotal += read
                        if (captureTextPreview && previewBytes.size() < 4096) {
                            val remain = (4096 - previewBytes.size()).coerceAtMost(read)
                            previewBytes.write(buffer, 0, remain)
                        }
                    }
                } ?: throw IllegalStateException("Could not open input stream for selected file.")
                val hex = digest.digest().joinToString("") { "%02x".format(it) }
                val preview = if (captureTextPreview && previewBytes.size() > 0) {
                    previewBytes.toString("UTF-8")
                } else null
                ImportedFileMeta(
                    displayName = displayName,
                    mimeType = mime,
                    sizeBytes = if (size > 0) size else bytesReadTotal,
                    sha256 = hex,
                    textPreview = preview
                )
            }
        }

    suspend fun writeTextToUri(uri: Uri, content: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = content.toByteArray(Charsets.UTF_8)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: throw IllegalStateException("Could not open output stream.")
                bytes.size
            }
        }

    suspend fun readFullText(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            } ?: throw IllegalStateException("Could not read selected file.")
        }
    }
}
