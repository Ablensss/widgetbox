package app.widgetbox

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.zip.ZipInputStream

class MainActivity : ComponentActivity() {
    private val packages = mutableStateListOf<InstalledPackage>()
    private var status by mutableStateOf("Импортируй ZIP-пакет, чтобы начать.")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        packages.addAll(PackageImporter.list(filesDir))
        val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                try {
                    val installed = contentResolver.openInputStream(uri)?.use {
                        PackageImporter.install(it, filesDir)
                    } ?: throw IOException("Не удалось открыть архив")
                    packages.removeAll { it.id == installed.id }
                    packages.add(installed)
                    status = "Импортирован пакет: ${installed.name}"
                } catch (e: Exception) {
                    status = "Ошибка импорта: ${e.message ?: "неизвестная ошибка"}"
                }
            }
        }

        setContent {
            var selected by remember { mutableStateOf<InstalledPackage?>(null) }
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    if (selected == null) {
                        Column(
                            Modifier.fillMaxSize().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text("WidgetBox", style = MaterialTheme.typography.headlineLarge)
                            Text("Мини-приложения в одном месте", style = MaterialTheme.typography.bodyLarge)
                            Button(onClick = { picker.launch(arrayOf("application/zip", "application/octet-stream")) }) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    androidx.compose.material3.Icon(Icons.Default.Add, contentDescription = null)
                                    Text("Импортировать ZIP")
                                }
                            }
                            Text(status, style = MaterialTheme.typography.bodyMedium)
                            Text("Мои пакеты", style = MaterialTheme.typography.titleLarge)
                            if (packages.isEmpty()) {
                                Text("Пока пусто. ZIP-пакеты появятся здесь.")
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(packages, key = { it.id }) { item ->
                                        Card(onClick = { selected = item }, modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                Modifier.fillMaxWidth().padding(16.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(item.name, style = MaterialTheme.typography.titleMedium)
                                                    Text(item.id, style = MaterialTheme.typography.bodySmall)
                                                }
                                                TextButton(onClick = {
                                                    startActivity(Intent(this@MainActivity, PackageEditorActivity::class.java)
                                                        .putExtra(PackageEditorActivity.EXTRA_PACKAGE_ID, item.id))
                                                }) { Text("Редактировать") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            Button(onClick = { selected = null }, modifier = Modifier.padding(12.dp)) {
                                Text("← К пакетам")
                            }
                            PackageWebView(selected!!, filesDir, Modifier.weight(1f).fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

data class InstalledPackage(val id: String, val name: String, val directory: File)

private object PackageImporter {
    private const val MAX_ENTRIES = 128
    private const val MAX_TOTAL_BYTES = 32L * 1024 * 1024
    private const val MAX_FILE_BYTES = 8L * 1024 * 1024

    fun list(filesDir: File): List<InstalledPackage> {
        val root = File(filesDir, "packages")
        return root.listFiles()?.filter { it.isDirectory }?.mapNotNull { dir ->
            runCatching {
                val manifest = JSONObject(File(dir, "widgetbox.json").readText())
                InstalledPackage(dir.name, manifest.getString("name"), dir)
            }.getOrNull()
        } ?: emptyList()
    }

    fun install(input: java.io.InputStream, filesDir: File): InstalledPackage {
        val root = File(filesDir, "packages").apply { mkdirs() }
        val staging = File(root, ".import-${UUID.randomUUID()}")
        if (!staging.mkdirs()) throw IOException("Не удалось создать временную папку")
        try {
            var total = 0L
            var count = 0
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    count++
                    if (count > MAX_ENTRIES) throw IOException("Слишком много файлов в архиве")
                    val name = entry.name
                    if (entry.isDirectory) {
                        zip.closeEntry()
                        continue
                    }
                    if (name.isBlank() || name.startsWith("/") || name.startsWith("\\") ||
                        name.contains('\\') || name.contains(':') || name.contains('\u0000') ||
                        name.split('/').any { it == ".." || it == "." || it.isEmpty() }) {
                        throw IOException("Недопустимый путь в ZIP: $name")
                    }
                    val target = File(staging, name)
                    val canonicalRoot = staging.canonicalPath + File.separator
                    if (!target.canonicalPath.startsWith(canonicalRoot)) {
                        throw IOException("Выход за пределы папки пакета")
                    }
                    target.parentFile?.mkdirs()
                    var fileBytes = 0L
                    target.outputStream().buffered().use { out ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = zip.read(buffer)
                            if (read < 0) break
                            fileBytes += read
                            total += read
                            if (fileBytes > MAX_FILE_BYTES || total > MAX_TOTAL_BYTES) {
                                throw IOException("Архив превышает лимит распаковки")
                            }
                            out.write(buffer, 0, read)
                        }
                    }
                    zip.closeEntry()
                }
            }
            val manifestFile = File(staging, "widgetbox.json")
            if (!manifestFile.isFile || !File(staging, "index.html").isFile) {
                throw IOException("Нужны widgetbox.json и index.html")
            }
            val manifest = JSONObject(manifestFile.readText())
            val id = manifest.optString("id")
            val name = manifest.optString("name").trim()
            if (!id.matches(Regex("[a-zA-Z0-9_-]{1,48}")) || name.isBlank() || name.length > 80) {
                throw IOException("Некорректные id или name в манифесте")
            }
            val destination = File(root, id)
            if (destination.exists()) destination.deleteRecursively()
            if (!staging.renameTo(destination)) throw IOException("Не удалось установить пакет")
            return InstalledPackage(id, name, destination)
        } catch (e: Exception) {
            staging.deleteRecursively()
            throw e
        }
    }
}

@androidx.compose.runtime.Composable
private fun PackageWebView(item: InstalledPackage, filesDir: File, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            val packageRoot = File(filesDir, "packages")
            val loader = WebViewAssetLoader.Builder()
                .addPathHandler("/packages/", WebViewAssetLoader.InternalStoragePathHandler(context, packageRoot))
                .build()
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.allowFileAccessFromFileURLs = false
                settings.allowUniversalAccessFromFileURLs = false
                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                        val response = loader.shouldInterceptRequest(request.url)
                        return response ?: WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", emptyMap(), null)
                    }
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        return request.url.host != "appassets.androidplatform.net"
                    }
                }
                loadUrl("https://appassets.androidplatform.net/packages/${item.id}/index.html")
            }
        }
    )
}
