package com.frange.zigurat

import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.delay
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.frange.zigurat.di.appModule
import com.frange.zigurat.presentation.main.MainScreen
import com.frange.zigurat.shared.di.sharedModule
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
private var shutdownHookAdded = false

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

/**
 * If the app was killed abruptly (Task Manager, crash, force quit) the shutdown hook never ran and the
 * engine can be left running and downloading. Kill any leftover copy of our own engine binary at startup.
 */
fun killStaleEngines(exe: File) {
    try {
        val path = exe.absolutePath
        ProcessHandle.allProcesses()
            .filter { it.pid() != ProcessHandle.current().pid() }
            .filter { it.info().command().orElse("") == path }
            .forEach { it.destroyForcibly() }
        Thread.sleep(300)
    } catch (_: Exception) {
    }
}

fun launchEngine() {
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
        killStaleEngines(exe)
        val logFile = File(System.getProperty("java.io.tmpdir"), "zigurat-player-outpace.log")
        val pb = ProcessBuilder(exe.absolutePath, "serve")
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.appendTo(logFile))
        // In-memory rewind history for the seek bar (~10 min or 256 MiB per stream)
        pb.environment().apply {
            put("OUTPACE_HISTORY_SECONDS", "600")
            put("OUTPACE_HISTORY_BYTES", "268435456")
            put("OUTPACE_HISTORY_TOTAL_BYTES", "402653184")
            // Casting to a TV: the engine must accept connections from the home network
            if (com.frange.zigurat.presentation.main.StreamFavoritesManager.loadUi().castEnabled) {
                put("OUTPACE_ENABLE_CAST", "1")
                put("OUTPACE_BIND", "0.0.0.0:6878")
            }
        }
        engineProcess = pb.start()
        if (!shutdownHookAdded) {
            shutdownHookAdded = true
            Runtime.getRuntime().addShutdownHook(Thread {
                engineProcess?.let { p ->
                    p.destroy()
                    if (!p.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)) p.destroyForcibly()
                }
            })
        }
        println("LOG-ENGINE: Outpace iniciado (${exe.absolutePath}), log en ${logFile.absolutePath}")
        Thread.sleep(1500)
    } catch (e: Exception) {
        println("LOG-ENGINE-ERROR: No se pudo iniciar Outpace: ${e.message}")
    }
}

@OptIn(FlowPreview::class)
fun main(args: Array<String>) {
    com.frange.zigurat.presentation.main.StreamFavoritesManager.migrateLegacyDir()
    com.frange.zigurat.presentation.main.TvRelay.backend = com.frange.zigurat.relay.DesktopTvRelay()
    com.frange.zigurat.presentation.main.SelfUpdate.backend = com.frange.zigurat.update.DesktopSelfUpdate()
    HangWatch.start()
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
        } else {
            // Another copy holds the lock but does not answer: it is probably stuck. Say so instead of exiting silently.
            javax.swing.JOptionPane.showMessageDialog(
                null,
                com.frange.zigurat.presentation.main.t("already_running"),
                "Zigurat Player",
                javax.swing.JOptionPane.WARNING_MESSAGE
            )
        }
        kotlin.system.exitProcess(0)
    }

    registerWindowsProtocol()
    com.frange.zigurat.presentation.main.EngineControl.restart = { engineProcess?.destroy() }
    launchEngine()
    // Keep the engine alive: if it exits for any reason (crash, killed), start it again
    Thread({
        while (true) {
            try {
                Thread.sleep(3000)
                val p = engineProcess
                if (p != null && !p.isAlive) {
                    println("LOG-ENGINE: el motor terminó (código ${p.exitValue()}); reiniciando")
                    launchEngine()
                }
            } catch (_: InterruptedException) {
                return@Thread
            } catch (_: Exception) {
            }
        }
    }, "engine-watchdog").apply { isDaemon = true }.start()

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
                    com.frange.zigurat.presentation.main.LaunchLinks.pending.value = uriString
                }
            }
            println("LOG-AWT: APP_OPEN_URI registrado correctamente.")
        } else {
            println("LOG-AWT: APP_OPEN_URI no soportado en este entorno.")
        }
    } catch (e: Exception) {
        println("LOG-AWT-ERROR: No se pudo registrar el manejador de URIs de AWT: ${e.message}")
    }

    pendingUri?.let { com.frange.zigurat.presentation.main.LaunchLinks.pending.value = it }

    application {
        if (GlobalContext.getOrNull() == null) {
            startKoin {
                modules(sharedModule, appModule)
            }
        }


        val (initialSize, initialPos, startMaximized) = remember { WindowStore.initial() }
        val windowState = rememberWindowState(
            placement = if (startMaximized) WindowPlacement.Maximized else WindowPlacement.Floating,
            size = initialSize,
            position = initialPos
        )
        var playerFullscreen by remember { mutableStateOf(false) }
        var placementBeforeFullscreen by remember { mutableStateOf(WindowPlacement.Floating) }

        // Set once the window is available: on Windows full screen is done natively (see WindowsFullscreen)
        var awtWindow by remember { mutableStateOf<java.awt.Window?>(null) }
        val isWindows = remember { System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true) }
        var nativeFullscreen by remember { mutableStateOf(false) }

        fun setPlayerFullscreen(on: Boolean) {
            if (on == playerFullscreen) return
            if (isWindows) {
                val w = awtWindow
                if (w != null && WindowsFullscreen.set(w, on)) {
                    nativeFullscreen = on
                    playerFullscreen = on
                    return
                }
            }
            if (on) {
                placementBeforeFullscreen = windowState.placement
                windowState.placement = WindowPlacement.Fullscreen
            } else {
                windowState.placement = placementBeforeFullscreen
            }
            playerFullscreen = on
        }

        // Persist window geometry (not while in player fullscreen)
        LaunchedEffect(windowState) {
            snapshotFlow { Triple(windowState.size, windowState.position, windowState.placement) }
                .debounce(600)
                .collect { (size, pos, placement) ->
                    if (placement == WindowPlacement.Fullscreen || nativeFullscreen) return@collect
                    val old = WindowStore.load()
                    if (placement == WindowPlacement.Maximized) {
                        WindowStore.save((old ?: WindowPrefs()).copy(maximized = true))
                    } else {
                        WindowStore.save(
                            WindowPrefs(
                                x = if (pos.isSpecified) pos.x.value.toInt() else old?.x,
                                y = if (pos.isSpecified) pos.y.value.toInt() else old?.y,
                                width = size.width.value.toInt(),
                                height = size.height.value.toInt()
                            )
                        )
                    }
                }
        }

        val appIcon = androidx.compose.runtime.remember {
            runCatching {
                Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png")!!.use {
                    androidx.compose.ui.graphics.painter.BitmapPainter(
                        org.jetbrains.skia.Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap()
                    )
                }
            }.getOrNull()
        }

        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "Zigurat Player",
            icon = appIcon,
            onPreviewKeyEvent = { e ->
                if (e.type == KeyEventType.KeyDown && playerFullscreen && e.key == Key.Escape) {
                    setPlayerFullscreen(false); true
                } else false
            }
        ) {
            androidx.compose.runtime.SideEffect { awtWindow = window }
            val focusTick by SingleInstance.focusRequests.collectAsState()
            LaunchedEffect(focusTick) {
                if (focusTick > 0) {
                    window.isMinimized = false
                    window.toFront()
                    window.requestFocus()
                }
            }

            // Windows: if true fullscreen was not granted, fall back to a maximized window so the player still fills it
            LaunchedEffect(playerFullscreen) {
                if (playerFullscreen && !nativeFullscreen) {
                    delay(700)
                    if (playerFullscreen && windowState.placement != WindowPlacement.Fullscreen) {
                        windowState.placement = WindowPlacement.Maximized
                    }
                }
            }

            MainScreen(
                isFullscreen = playerFullscreen,
                onToggleFullscreen = { setPlayerFullscreen(!playerFullscreen) }
            )
        }
    }
}