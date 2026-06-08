package ai.recallai.models



import android.content.Context

import kotlinx.coroutines.Dispatchers

import kotlinx.coroutines.withContext

import java.io.File

import java.io.IOException

import java.net.HttpURLConnection

import java.net.URL



data class DownloadProgress(

    val assetId: String,

    val fraction: Float,

    val bytesDownloaded: Long,

    val totalBytes: Long,

)



class AssetDownloader(private val context: Context) {

    val modelsDir: File = File(context.filesDir, "models").apply { mkdirs() }



    fun isReady(manifest: ModelManifest): Boolean =

        manifest.assets.all { File(modelsDir, it.fileName).let { f -> f.exists() && f.length() > 0 } }



    fun pathFor(fileName: String): File = File(modelsDir, fileName)



    suspend fun downloadAll(

        manifest: ModelManifest,

        wifiOnly: Boolean = false,

        onProgress: (DownloadProgress) -> Unit = {},

    ) = withContext(Dispatchers.IO) {

        if (wifiOnly) {

            val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)

                as android.net.ConnectivityManager

            val active = cm.activeNetwork

            val caps = active?.let { cm.getNetworkCapabilities(it) }

            val onWifi = caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true

            require(onWifi) { "Wi‑Fi only enabled — connect to Wi‑Fi to download" }

        }

        val total = manifest.assets.sumOf { it.sizeBytes.coerceAtLeast(1L) }

        var done = 0L

        for (asset in manifest.assets) {

            val out = File(modelsDir, asset.fileName)

            if (out.exists() && out.length() > 0) {

                done += asset.sizeBytes

                onProgress(DownloadProgress(asset.id, done.toFloat() / total, done, total))

                continue

            }

            downloadFile(asset.url, out) { bytes ->

                onProgress(

                    DownloadProgress(

                        asset.id,

                        (done + bytes).toFloat() / total,

                        done + bytes,

                        total,

                    ),

                )

            }

            done += asset.sizeBytes

        }

    }



    private fun downloadFile(url: String, out: File, onBytes: (Long) -> Unit) {

        val part = File(out.parent, "${out.name}.part")

        part.delete()

        try {

            val conn = (URL(url).openConnection() as HttpURLConnection).apply {

                connectTimeout = 30_000

                readTimeout = 600_000

                instanceFollowRedirects = true

                setRequestProperty("User-Agent", "RecallAI-Mobile/1.0 (Android)")

                setRequestProperty("Accept", "*/*")

            }

            val code = conn.responseCode

            if (code !in 200..299) {

                val err = conn.errorStream?.bufferedReader()?.readText()?.take(200)

                throw IOException("HTTP $code downloading ${out.name} from $url${err?.let { " — $it" } ?: ""}")

            }

            conn.inputStream.use { input ->

                part.outputStream().use { output ->

                    val buf = ByteArray(8192)

                    var n: Int

                    var total = 0L

                    while (input.read(buf).also { n = it } >= 0) {

                        output.write(buf, 0, n)

                        total += n

                        onBytes(total)

                    }

                }

            }

            if (!part.renameTo(out)) {

                part.copyTo(out, overwrite = true)

                part.delete()

            }

        } catch (e: Exception) {

            part.delete()

            out.delete()

            throw e

        }

    }

}


