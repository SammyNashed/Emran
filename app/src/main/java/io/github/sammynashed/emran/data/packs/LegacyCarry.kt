package io.github.sammynashed.emran.data.packs

import android.content.Context
import io.github.sammynashed.emran.BuildConfig
import java.io.File
import java.io.InputStream
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * Carries what Emran 2.3.4 kept INSIDE the app over to the app's own storage, so nobody downloads it again after updating.
 *
 * 2.3.4 read the hadith books, the three bundled tafsirs, the video backgrounds, the Hifz model and the onnxruntime engine
 * straight out of its APK. The light app does not carry them; it reads them from the pack folders (see [Packs]). People
 * updating from 2.3.4 get a "bridge" build (Gradle `-Pbridge`, delivered as a small update patch) that still contains
 * those files, and on its first launch this moves each one into the folder the light app looks in. After that, every
 * later light build finds them there and the phone never fetches them.
 *
 * Safe by construction:
 *  - It only runs when the files are in this APK (the light build has none: it returns at once, touching nothing).
 *  - Every file is checked against the SAME sha256 the download would be checked against ([PackCatalog]); a file that
 *    does not match is thrown away and the normal download stays available.
 *  - It writes to `<name>.part` and renames, so an interrupted run leaves nothing half-done that looks finished.
 *  - It never overwrites something already installed, and a failure anywhere only means "download it as before".
 */
object LegacyCarry {

    /** Runs the whole carry-over. Cheap when there is nothing to do. Call off the main thread. */
    fun run(context: Context): Int {
        val am = context.assets
        var carried = 0
        runCatching {
            // ---- hadith books: assets/hadith/<book>.hdp -> files/hadith/
            for (def in Packs.DEFS.filter { it.id.startsWith("hadith-") }) {
                if (Packs.isInstalled(context, def.id)) continue
                val row = PackCatalog.ROWS.firstOrNull { it.pack == def.id } ?: continue
                if (copyChecked(context, "hadith/${row.name}", File(def.dir(context), row.name), row)) carried++
            }
            // ---- video backgrounds: assets/video_bg/<name>.mp4 -> files/packs/video-bg/
            val bg = Packs.def("video-bg")
            if (bg != null && !Packs.isInstalled(context, bg.id)) {
                for (row in PackCatalog.ROWS.filter { it.pack == "video-bg" }) {
                    if (copyChecked(context, "video_bg/${row.name}", File(bg.dir(context), row.name), row)) carried++
                }
            }
            // ---- tafsir: assets/tafsir/<id>/ (meta.json + one json per surah) -> files/tafsir/<id>/ + the ".ok" marker
            for (def in Packs.DEFS.filter { it.id.startsWith("tafsir-") }) {
                if (Packs.isInstalled(context, def.id)) continue
                val id = def.id.removePrefix("tafsir-")
                val names = am.list("tafsir/$id") ?: continue
                if (names.isEmpty() || "meta.json" !in names) continue
                val dir = def.dir(context)
                var ok = true
                for (n in names) ok = ok && copyPlain(context, "tafsir/$id/$n", File(dir, n))
                if (ok) { File(dir, ".ok").writeText("carried"); carried++ }
            }
            // ---- Hifz: the model (+ vocab) from assets, the engine from the APK's native libraries
            val hifz = Packs.def("hifz")
            if (hifz != null) {
                val dir = hifz.dir(context)
                for (row in PackCatalog.ROWS.filter { it.pack == "hifz" && it.abi == null }) {
                    if (copyChecked(context, "ratl/model/${row.name}", File(dir, row.name), row)) carried++
                }
                // the model's companion file; it is tiny and not in the catalog
                val vocab = File(dir, "vocab.json")
                if (!vocab.isFile) runCatching { am.open("ratl/vocab.json").use { copyStream(it, vocab) } }
                // the engine: only the Telegram/site build looks for it in the pack (the F-Droid build keeps it in the APK)
                for (row in PackCatalog.ROWS.filter { it.pack == "hifz" && it.abi == Packs.abi && BuildConfig.SELF_UPDATE }) {
                    val dest = File(dir, "lib/${row.name}")
                    if (dest.isFile && dest.length() == row.size) continue
                    if (copyNative(context, row, dest)) carried++
                }
            }
        }
        if (carried > 0) Packs.refresh()
        return carried
    }

    /** Copies [asset] to [dest] if (and only if) it is exactly the file [row] describes. */
    private fun copyChecked(context: Context, asset: String, dest: File, row: PackCatalog.Row): Boolean {
        if (dest.isFile && dest.length() == row.size) return false // already there
        return runCatching { context.assets.open(asset).use { writeVerified(it, dest, row) } }.getOrDefault(false)
    }

    /** Copies the engine library for this phone's CPU out of the APK (or its extracted libs folder). */
    private fun copyNative(context: Context, row: PackCatalog.Row, dest: File): Boolean {
        val info = context.applicationInfo
        val apks = listOfNotNull(info.sourceDir) + (info.splitSourceDirs?.toList().orEmpty())
        for (apk in apks) {
            val ok = runCatching {
                ZipFile(apk).use { z ->
                    val e = z.getEntry("lib/${row.abi}/${row.name}") ?: return@use false
                    z.getInputStream(e).use { writeVerified(it, dest, row) }
                }
            }.getOrDefault(false)
            if (ok) return true
        }
        val extracted = File(info.nativeLibraryDir, row.name)
        return extracted.isFile && runCatching { extracted.inputStream().use { writeVerified(it, dest, row) } }.getOrDefault(false)
    }

    private fun writeVerified(input: InputStream, dest: File, row: PackCatalog.Row): Boolean {
        dest.parentFile?.mkdirs()
        val part = File(dest.path + ".part")
        val md = MessageDigest.getInstance("SHA-256")
        DigestInputStream(input, md).use { s -> part.outputStream().use { o -> s.copyTo(o, 64 * 1024) } }
        val hex = md.digest().joinToString("") { "%02x".format(it) }
        if (part.length() != row.size || !hex.equals(row.sha256, ignoreCase = true)) { part.delete(); return false }
        dest.delete()
        return part.renameTo(dest)
    }

    private fun copyPlain(context: Context, asset: String, dest: File): Boolean =
        runCatching { context.assets.open(asset).use { copyStream(it, dest) }; true }.getOrDefault(false)

    private fun copyStream(input: InputStream, dest: File) {
        dest.parentFile?.mkdirs()
        val part = File(dest.path + ".part")
        part.outputStream().use { input.copyTo(it, 64 * 1024) }
        dest.delete()
        check(part.renameTo(dest)) { "rename failed" }
    }
}
