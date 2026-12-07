package com.frange.kmpacestream.presentation.main

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.frange.kmpacestream.presentation.components.rememberFileSaver

/** Shows the exported JSON with copy-to-clipboard and save-as-file actions. */
@Composable
fun ExportDialog(json: String, channelCount: Int, groupCount: Int, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val saveFile = rememberFileSaver()
    var copied by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth(0.9f).heightIn(max = 700.dp).fillMaxHeight(0.85f)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(t("export_title"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        t("export_info", channelCount, groupCount),
                        fontSize = 12.sp, color = muted
                    )
                }
                Box(
                    Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.05f))
                        .padding(10.dp)
                ) {
                    SelectionContainer {
                        Text(
                            json, fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                            modifier = Modifier.verticalScroll(rememberScrollState()).fillMaxWidth()
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { saveFile("zigurat-player-lista.json", json) }) { Text(t("save_file")) }
                    OutlinedButton(onClick = { clipboard.setText(AnnotatedString(json)); copied = true }) {
                        Text(if (copied) t("copied") else t("copy"))
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(t("close")) }
                }
            }
        }
    }
}
