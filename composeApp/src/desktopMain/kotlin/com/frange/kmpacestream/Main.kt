package com.frange.kmpacestream

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.frange.kmpacestream.di.appModule
import com.frange.kmpacestream.presentation.main.MainScreen
import com.frange.kmpacestream.shared.di.sharedModule
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import java.awt.Dimension
import java.awt.Desktop
import java.io.File
import com.sun.jna.Platform

fun registerWindowsProtocol() {
    val os = System.getProperty("os.name").lowercase()
    if (Platform.isMac()) {
        System.setProperty("jna.library.path", "/Applications/VLC.app/Contents/MacOS/lib")
    }
    if (!os.contains("win")) return

    try {
        val currentJarOrExe = File(
            object {}::class.java.protectionDomain.codeSource.location.toURI()
        ).absolutePath

        println("LOG-REG: Ruta detectada para el registro: $currentJarOrExe")

        val command = if (currentJarOrExe.endsWith(".exe")) {
            "\"$currentJarOrExe\" \"%1\""
        } else {
            "javaw -jar \"$currentJarOrExe\" \"%1\""
        }

        println("LOG-REG: Comando de registro asociado: $command")

        val commands = listOf(
            listOf(
                "reg",
                "add",
                "HKCU\\Software\\Classes\\acestream",
                "/ve",
                "/d",
                "URL:AceStream Protocol",
                "/f"
            ),
            listOf("reg", "add", "HKCU\\Software\\Classes\\acestream", "/v", "URL Protocol", "/f"),
            listOf(
                "reg",
                "add",
                "HKCU\\Software\\Classes\\acestream\\shell\\open\\command",
                "/ve",
                "/d",
                command,
                "/f"
            )
        )

        for (cmd in commands) {
            ProcessBuilder(cmd).start().waitFor()
        }
        println("LOG-REG: Protocolo acestream:// registrado correctamente en el Registro de Windows (HKCU).")
    } catch (e: Exception) {
        println("LOG-REG-ERROR: Error al registrar el protocolo en Windows: ${e.message}")
    }
}

private var engineProcess: Process? = null

private fun engineResourceDir(): File? {
    val os = System.getProperty("os.name").lowercase()
    val arch = System.getProperty("os.arch").lowercase()
    val isArm = arch.contains("aarch64") || arch.contains("arm64")
    val sub = when {
        os.contains("win") -> "windows-x64"
        os.contains("mac") -> if (isArm) "macos-arm64" else "macos-x64"
        else -> return null
    }
    // Packaged app: compose.application.resources.dir; dev run: source tree
    val root = System.getProperty("compose.application.resources.dir")
        ?.let { File(it) }
        ?: File("composeApp/src/desktopMain/resources")
    // Compose flattens the per-OS folder into the root; fall back to the source layout
    return listOf(root, File(root, sub)).firstOrNull {
        File(it, "outpace").exists() || File(it, "outpace.exe").exists()
    }
}

fun startAceStreamEngine() {
    try {
        val dir = engineResourceDir() ?: run {
            println("LOG-ENGINE: Plataforma sin engine Outpace empaquetado.")
            return
        }
        val exe = File(dir, if (File(dir, "outpace.exe").exists()) "outpace.exe" else "outpace")
        if (!exe.exists()) {
            println("LOG-ENGINE: No se encuentra ${exe.absolutePath}")
            return
        }
        exe.setExecutable(true)
        val logFile = File(System.getProperty("java.io.tmpdir"), "kmp-acestream-outpace.log")
        val pb = ProcessBuilder(exe.absolutePath, "serve")
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.appendTo(logFile))
        // In-memory rewind history for the seek bar (~10 min or 256 MiB per stream)
        pb.environment().apply {
            put("OUTPACE_HISTORY_SECONDS", "600")
            put("OUTPACE_HISTORY_BYTES", "268435456")
            put("OUTPACE_HISTORY_TOTAL_BYTES", "402653184")
        }
        engineProcess = pb.start()
        Runtime.getRuntime().addShutdownHook(Thread { engineProcess?.destroy() })
        println("LOG-ENGINE: Outpace iniciado (${exe.absolutePath}), log en ${logFile.absolutePath}")
        Thread.sleep(1500)
    } catch (e: Exception) {
        println("LOG-ENGINE-ERROR: No se pudo iniciar Outpace: ${e.message}")
    }
}

fun main(args: Array<String>) {
    System.setProperty("compose.swing.render.on.top", "false")
    System.setProperty("compose.interop.blending", "true")
    System.setProperty("apple.awt.graphics.EnableQ2DX", "true")

    println("=== LOG DE INICIO DE APLICACIÓN ===")
    println("Argumentos de inicio recibidos (args): ${args.contentToString()}")

    registerWindowsProtocol()
    startAceStreamEngine()

    var pendingUri: String? = args.firstOrNull { it.startsWith("acestream://", ignoreCase = true) }
    if (pendingUri != null) {
        println("LOG-URI: ¡Enlace capturado por argumentos de inicio! -> $pendingUri")
    }

    try {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop()
                .isSupported(Desktop.Action.APP_OPEN_URI)
        ) {
            Desktop.getDesktop().setOpenURIHandler { event ->
                val uriString = event.uri?.toString()
                if (!uriString.isNullOrBlank()) {
                    println("LOG-URI: ¡URI recibida en caliente por AWT OpenURIHandler! -> $uriString")
                    pendingUri = uriString
                    com.frange.kmpacestream.presentation.main.LaunchLinks.pending.value = uriString
                }
            }
            println("LOG-AWT: APP_OPEN_URI registrado correctamente.")
        } else {
            println("LOG-AWT: APP_OPEN_URI no soportado en este entorno.")
        }
    } catch (e: Exception) {
        println("LOG-AWT-ERROR: No se pudo registrar el manejador de URIs de AWT: ${e.message}")
    }

    pendingUri?.let { com.frange.kmpacestream.presentation.main.LaunchLinks.pending.value = it }

    application {
        if (GlobalContext.getOrNull() == null) {
            startKoin {
                modules(sharedModule, appModule)
            }
        }


        Window(
            onCloseRequest = ::exitApplication,
            state = rememberWindowState()
        ) {
            val windowState = rememberWindowState(
                width = 1100.dp,
                height = 700.dp
            )

            val isFullscreen = windowState.placement == WindowPlacement.Fullscreen

            MainScreen(
                isFullscreen = isFullscreen,
                onToggleFullscreen = {
                    windowState.placement =
                        if (windowState.placement == WindowPlacement.Fullscreen) {
                            WindowPlacement.Floating
                        } else {
                            WindowPlacement.Fullscreen
                        }
                }
            )
        }
    }
}