package com.frange.kmpacestream

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
        // jpackage's launcher runs the JVM in-process, so the current process IS the app's .exe
        val exe = ProcessHandle.current().info().command().orElse(null)
        if (exe == null || exe.endsWith("java.exe", true) || exe.endsWith("javaw.exe", true)) {
            println("LOG-REG: Ejecución fuera de la app empaquetada ($exe): no se registra acestream://")
            return
        }
        println("LOG-REG: Ruta detectada para el registro: $exe")
        val command = "\"$exe\" \"%1\""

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

    val launchLink = args.firstOrNull { it.startsWith("acestream:", ignoreCase = true) }

    // Only one app instance: forward a clicked link to the running one and quit.
    if (!SingleInstance.becomePrimary()) {
        if (SingleInstance.forwardToPrimary(launchLink)) {
            println("LOG-URI: Ya hay una instancia abierta; enlace reenviado.")
            kotlin.system.exitProcess(0)
        }
    }

    registerWindowsProtocol()
    startAceStreamEngine()

    var pendingUri: String? = launchLink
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


        val windowState = rememberWindowState(
            width = 1440.dp,
            height = 860.dp,
            position = androidx.compose.ui.window.WindowPosition(androidx.compose.ui.Alignment.Center)
        )

        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "KMP Acestream"
        ) {
            val focusTick by SingleInstance.focusRequests.collectAsState()
            androidx.compose.runtime.LaunchedEffect(focusTick) {
                if (focusTick > 0) {
                    window.isMinimized = false
                    window.toFront()
                    window.requestFocus()
                }
            }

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