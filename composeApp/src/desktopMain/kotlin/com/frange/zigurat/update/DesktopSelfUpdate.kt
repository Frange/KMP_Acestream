package com.frange.zigurat.update

import com.frange.zigurat.presentation.main.SelfUpdateBackend
import com.frange.zigurat.presentation.main.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * Replaces the installed app with the downloaded release.
 *  - Windows: the release zip holds the "Zigurat Player" folder; its files are copied over the install folder.
 *  - macOS: the release zip holds "Zigurat Player.app"; the bundle is replaced as a whole.
 * The files cannot be swapped while the app runs, so a small script waits for this process to end, swaps, and starts the app again.
 */
class DesktopSelfUpdate(
    private val targetOverride: File? = null,   // tests
    private val work: File = File(System.getProperty("user.home"), ".zigurat/update"),
    private val opener: String = "open"
) : SelfUpdateBackend {
    private val isWindows = System.getProperty("os.name").lowercase().contains("win")
    private val isMac = System.getProperty("os.name").lowercase().contains("mac")

    /** The installed copy: Windows = the folder with the .exe, macOS = the .app bundle. */
    private fun installTarget(): File? {
        targetOverride?.let { return it }
        val cmd = ProcessHandle.current().info().command().orElse(null) ?: return null
        val f = File(cmd)
        return when {
            isWindows && f.name.equals("Zigurat Player.exe", true) -> f.parentFile
            isMac -> generateSequence(f) { it.parentFile }.firstOrNull { it.name.endsWith(".app") }
            else -> null
        }?.takeIf { it.parentFile?.canWrite() == true && it.canWrite() }
    }

    override fun supported(): Boolean = installTarget() != null

    override suspend fun download(info: UpdateInfo, onProgress: (Int) -> Unit): kotlin.Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val url = info.downloadUrl ?: error("no download link")
            work.deleteRecursively(); work.mkdirs()
            val zip = File(work, "update.zip")
            val c = URL(url).openConnection()
            c.connectTimeout = 15000; c.readTimeout = 60000
            val total = c.contentLengthLong
            var done = 0L
            c.getInputStream().use { i -> zip.outputStream().use { o ->
                val buf = ByteArray(128 * 1024)
                while (true) {
                    val n = i.read(buf); if (n < 0) break
                    o.write(buf, 0, n); done += n
                    if (total > 0) onProgress((done * 100 / total).toInt().coerceAtMost(99))
                }
            } }
            val next = File(work, "new").apply { mkdirs() }
            if (isMac) {
                // ditto keeps permissions, symlinks and the code signature, which a plain unzip would break
                val p = ProcessBuilder("/usr/bin/ditto", "-x", "-k", zip.absolutePath, next.absolutePath).redirectErrorStream(true).start()
                val out = p.inputStream.bufferedReader().readText()
                if (p.waitFor() != 0) error("unzip failed: $out")
            } else {
                val root = next.canonicalFile
                ZipInputStream(zip.inputStream()).use { z ->
                    while (true) {
                        val e = z.nextEntry ?: break
                        val out = File(root, e.name.replace('\\', '/')).canonicalFile
                        if (!out.path.startsWith(root.path + File.separator)) continue   // never write outside the folder
                        if (e.isDirectory) out.mkdirs() else { out.parentFile.mkdirs(); out.outputStream().use { z.copyTo(it) } }
                    }
                }
            }
            zip.delete()
            val ok = if (isMac) File(next, "Zigurat Player.app/Contents/MacOS").isDirectory
            else File(next, "Zigurat Player/Zigurat Player.exe").isFile
            if (!ok) error("the downloaded package has an unexpected layout")
            onProgress(100)
        }.onFailure { work.deleteRecursively() }
    }

    override fun applyAndRestart(): kotlin.Result<Unit> = runCatching {
        val target = installTarget() ?: error("cannot locate the installed app")
        val pid = ProcessHandle.current().pid()
        if (isMac) {
            val new = File(work, "new/Zigurat Player.app")
            check(new.isDirectory) { "no downloaded update" }
            val sh = File(work, "apply.sh")
            sh.writeText("""#!/bin/sh
# wait for the app to quit, replace the bundle, start it again
while kill -0 $pid 2>/dev/null; do sleep 0.5; done
pkill -x outpace 2>/dev/null
sleep 1
OLD=${q(target.absolutePath)}
NEW=${q(new.absolutePath)}
rm -rf "${'$'}OLD.old"
mv "${'$'}OLD" "${'$'}OLD.old" && /usr/bin/ditto "${'$'}NEW" "${'$'}OLD" && rm -rf "${'$'}OLD.old" || { rm -rf "${'$'}OLD"; mv "${'$'}OLD.old" "${'$'}OLD"; }
xattr -dr com.apple.quarantine "${'$'}OLD" 2>/dev/null
rm -rf ${q(work.absolutePath)}
${opener} "${'$'}OLD"
""")
            sh.setExecutable(true)
            ProcessBuilder("/bin/sh", "-c", "nohup ${q(sh.absolutePath)} >/dev/null 2>&1 &").start()
        } else {
            val src = File(work, "new/Zigurat Player")
            check(src.isDirectory) { "no downloaded update" }
            val ps = File(work, "apply.ps1")
            ps.writeText("""
${'$'}ErrorActionPreference = 'SilentlyContinue'
try { Wait-Process -Id $pid -Timeout 60 } catch {}
Get-Process outpace | Stop-Process -Force
Start-Sleep -Seconds 1
${'$'}ok = ${'$'}false
for (${'$'}i = 0; ${'$'}i -lt 20 -and -not ${'$'}ok; ${'$'}i++) {
  robocopy ${w(src.absolutePath)} ${w(target.absolutePath)} /E /R:2 /W:1 /NFL /NDL /NJH /NJS | Out-Null
  if (${'$'}LASTEXITCODE -lt 8) { ${'$'}ok = ${'$'}true } else { Start-Sleep -Seconds 1 }
}
Remove-Item -Recurse -Force ${w(work.absolutePath)}
Start-Process ${w(File(target, "Zigurat Player.exe").absolutePath)}
""".trimIndent())
            ProcessBuilder("powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden", "-File", ps.absolutePath)
                .redirectErrorStream(true).start()
        }
        Unit
    }

    private fun q(s: String) = "'" + s.replace("'", "'\\''") + "'"
    private fun w(s: String) = "'" + s.replace("'", "''") + "'"
}
