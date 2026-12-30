package com.rezkamodern.data.download

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File

object ExternalDownloadHelper {
    private const val TAG = "ExternalDownloadHelper"

    fun openInExternalDownloader(context: Context, title: String, url: String): Boolean {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return false
        return try {
            val uri = Uri.parse(cleanUrl)
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                putExtra("title", title)
                putExtra(Intent.EXTRA_TITLE, title)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (e: Exception) {
            Log.w(TAG, "Failed to open external downloader for $cleanUrl", e)
            false
        }
    }

    fun openInExternalPlayer(
        context: Context,
        title: String,
        url: String,
        subtitleUrl: String? = null
    ): Boolean {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return false
        return try {
            val uri = resolvePlayableUri(context, cleanUrl)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "video/*")
                putExtra("title", title)
                putExtra(Intent.EXTRA_TITLE, title)
                if (uri.scheme == "content" || uri.scheme == "file") {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                if (!subtitleUrl.isNullOrBlank()) {
                    val subUri = resolvePlayableUri(context, subtitleUrl.trim())
                    // MX Player / Just Player / Nova extras
                    putExtra("subs", arrayOf(subUri))
                    putExtra("subs.enable", arrayOf(subUri))
                    putExtra("subs.name", arrayOf(title))
                    // VLC extra
                    putExtra("subtitles_location", subUri.toString())
                }
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (e: Exception) {
            Log.w(TAG, "Failed to open external player for $cleanUrl", e)
            false
        }
    }

    fun copyLinkToClipboard(context: Context, label: String, url: String) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        manager.setPrimaryClip(ClipData.newPlainText(label, url))
    }

    private fun resolvePlayableUri(context: Context, raw: String): Uri {
        val parsed = Uri.parse(raw)
        return when (parsed.scheme?.lowercase()) {
            "content", "http", "https" -> parsed
            "file" -> {
                val file = parsed.path?.let { File(it) }
                if (file != null && file.exists()) {
                    runCatching {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    }.getOrDefault(parsed)
                } else {
                    parsed
                }
            }
            null, "" -> {
                val file = File(raw)
                runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }.getOrElse { Uri.fromFile(file) }
            }
            else -> parsed
        }
    }
}
