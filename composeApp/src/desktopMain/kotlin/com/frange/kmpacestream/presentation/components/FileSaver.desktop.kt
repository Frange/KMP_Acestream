package com.frange.kmpacestream.presentation.components

import com.frange.kmpacestream.presentation.main.t

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.swing.SwingUtilities

@Composable
actual fun rememberFileSaver(): (suggestedName: String, content: String) -> Unit = remember {
    { name, content ->
        SwingUtilities.invokeLater {
            val dialog = FileDialog(null as Frame?, t("save_dialog"), FileDialog.SAVE)
            dialog.file = name
            dialog.isVisible = true
            val file = dialog.file
            val dir = dialog.directory
            if (file != null && dir != null) {
                try {
                    File(dir, file).writeText(content)
                } catch (_: Exception) {
                }
            }
        }
    }
}
