package com.mobileactivityvault

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.content.ClipData
import android.database.Cursor
import android.provider.OpenableColumns
import android.view.Gravity
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var status: TextView
    private lateinit var fileList: TextView
    private lateinit var folder: File

    private val picker =
        registerForActivityResult(
            ActivityResultContracts.OpenMultipleDocuments()
        ) { uris: List<Uri> ->
            saveFiles(uris)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        folder = File(filesDir, "backups")
        folder.mkdirs()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 32, 24, 24)
            setBackgroundColor(0xFF101827.toInt())
        }

        val heading = TextView(this).apply {
            text = "MOBILE ACTIVITY VAULT"
            textSize = 24f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }

        status = TextView(this).apply {
            text = "Your Personal Backup Vault"
            textSize = 16f
            setTextColor(0xFF80CBC4.toInt())
            gravity = Gravity.CENTER
            setPadding(8, 24, 8, 24)
        }

        val selectButton = Button(this).apply {
            text = "SELECT FILES FOR BACKUP"
            setOnClickListener {
                picker.launch(arrayOf("*/*"))
            }
        }

        val uploadButton = Button(this).apply {
            text = "BACKUP TO GOOGLE DRIVE"
            setOnClickListener {
                shareBackup()
            }
        }

        val refreshButton = Button(this).apply {
            text = "REFRESH BACKUP LIST"
            setOnClickListener {
                refreshList()
            }
        }

        fileList = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(8, 20, 8, 20)
        }

        val scroll = ScrollView(this)
        scroll.addView(fileList)

        layout.addView(heading)
        layout.addView(status)
        layout.addView(selectButton)
        layout.addView(uploadButton)
        layout.addView(refreshButton)
        layout.addView(scroll)

        setContentView(layout)
        refreshList()
    }

    private fun saveFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return

        var saved = 0

        for (uri in uris) {
            try {
                val name = getFileName(uri)
                val safeName = name.replace(
                    Regex("[^a-zA-Z0-9._-]"), "_"
                )

                val output = File(
                    folder,
                    "${System.currentTimeMillis()}_$safeName"
                )

                contentResolver.openInputStream(uri)?.use { input ->
                    output.outputStream().use { out ->
                        input.copyTo(out)
                    }
                    saved++
                }

            } catch (e: Exception) {
                status.text = "Some files could not be saved."
            }
        }

        status.text = "$saved files saved in your vault."
        refreshList()
    }

    private fun getFileName(uri: Uri): String {
        var name = "backup_file"

        val cursor: Cursor? = contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )

        cursor?.use {
            if (it.moveToFirst()) {
                name = it.getString(0) ?: name
            }
        }

        return name
    }

    private fun refreshList() {
        val files = folder.listFiles()?.sortedByDescending {
            it.lastModified()
        } ?: emptyList()

        val totalBytes = files.sumOf { it.length() }
        val totalMB = totalBytes / (1024.0 * 1024.0)

        status.text = "Saved: ${files.size} files | " +
                String.format("%.2f MB", totalMB)

        fileList.text = if (files.isEmpty()) {
            "No backup files yet."
        } else {
            files.joinToString("\n\n") {
                "FILE: ${it.name}\n" +
                String.format("%.2f MB", it.length() / 1048576.0)
            }
        }
    }

    private fun shareBackup() {
        val files = folder.listFiles()?.toList() ?: emptyList()

        if (files.isEmpty()) {
            status.text = "Please select files first."
            return
        }

        try {
            val uris = ArrayList<Uri>()

            files.forEach {
                uris.add(
                    FileProvider.getUriForFile(
                        this,
                        "$packageName.fileprovider",
                        it
                    )
                )
            }

            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(
                    Intent.EXTRA_STREAM, uris
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

                clipData = ClipData.newUri(
                    contentResolver,
                    "Backup files",
                    uris.first()
                )

                for (uri in uris.drop(1)) {
                    clipData?.addItem(ClipData.Item(uri))
                }
            }

            startActivity(
                Intent.createChooser(
                    intent,
                    "Choose Google Drive to upload"
                )
            )

        } catch (e: Exception) {
            status.text = "Unable to share backup."
        }
    }
}
