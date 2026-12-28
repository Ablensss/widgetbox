package app.widgetbox

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.io.File

class PackageEditorActivity : ComponentActivity() {
    private val files = listOf("index.html", "style.css", "script.js")
    private var selectedFile by mutableStateOf(files.first())
    private var source by mutableStateOf("")
    private var message by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val packageId = intent.getStringExtra(EXTRA_PACKAGE_ID)
        val root = File(filesDir, "packages").canonicalFile
        val directory = packageId?.let { File(root, it).canonicalFile }
        if (directory == null || !directory.path.startsWith(root.path + File.separator) || !directory.isDirectory) {
            finish()
            return
        }

        fun loadFile(name: String) {
            selectedFile = name
            val target = File(directory, name)
            source = if (target.isFile && target.length() <= 2L * 1024 * 1024) target.readText() else ""
            message = if (target.isFile) "" else "Файл ещё не создан. Сохрани, чтобы создать его."
        }
        loadFile(selectedFile)

        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Редактор пакета", style = MaterialTheme.typography.headlineSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            files.forEach { name ->
                                if (name == selectedFile) Button(onClick = {}) { Text(name) }
                                else OutlinedButton(onClick = { loadFile(name) }) { Text(name) }
                            }
                        }
                        TextField(
                            value = source,
                            onValueChange = { source = it },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            label = { Text(selectedFile) },
                            minLines = 12
                        )
                        Text(message, style = MaterialTheme.typography.bodySmall)
                        Button(
                            onClick = {
                                try {
                                    if (source.toByteArray().size > 2 * 1024 * 1024) {
                                        throw IllegalArgumentException("Файл больше 2 МБ")
                                    }
                                    File(directory, selectedFile).writeText(source)
                                    message = "Сохранено"
                                } catch (e: Exception) {
                                    message = "Ошибка: ${e.message}"
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Сохранить") }
                        OutlinedButton(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) {
                            Text("Закрыть редактор")
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_PACKAGE_ID = "package_id"
    }
}
