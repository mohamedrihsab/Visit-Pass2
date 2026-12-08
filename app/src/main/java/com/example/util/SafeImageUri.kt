package com.example.util

import android.content.Context
import java.io.File
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Validates and normalizes image URIs before passing them to Coil or local file loaders.
 *
 * Prevents arbitrary local file reads (path traversal, file:// probes outside app filesDir),
 * cleartext HTTP fetches, and unsafe inline SVG/script data URIs.
 */
object SafeImageUri {
    private val safeRasterDataUriRegex = Regex(
        pattern = "^data:image/(png|jpeg|jpg|webp|gif);base64,[A-Za-z0-9+/=\\r\\n]+$",
        option = RegexOption.IGNORE_CASE
    )

    fun resolveImageModel(context: Context, rawUri: String?): Any? {
        return resolveImageModel(rawUri, context.filesDir)
    }

    internal fun resolveImageModel(rawUri: String?, allowedLocalRoot: File): Any? {
        val trimmed = rawUri?.trim()
        if (trimmed.isNullOrEmpty()) return null

        val lower = trimmed.lowercase()
        return when {
            lower.startsWith("https://") -> trimmed
            lower.startsWith("content://") -> trimmed
            safeRasterDataUriRegex.matches(trimmed) -> trimmed
            lower.startsWith("file://") -> {
                val rawPath = trimmed.substring("file://".length)
                val decodedPath = try {
                    URLDecoder.decode(rawPath, StandardCharsets.UTF_8.name())
                } catch (_: Exception) {
                    return null
                }
                resolveConfinedFile(decodedPath, allowedLocalRoot)
            }
            trimmed.startsWith("/") -> resolveConfinedFile(trimmed, allowedLocalRoot)
            else -> null
        }
    }

    private fun resolveConfinedFile(path: String, allowedLocalRoot: File): File? {
        if (path.contains('\u0000')) return null
        return try {
            val rootCanonical = allowedLocalRoot.canonicalFile.path
            val rootPrefix = if (rootCanonical.endsWith(File.separator)) {
                rootCanonical
            } else {
                rootCanonical + File.separator
            }
            val candidate = File(path).canonicalFile
            if (candidate.path.startsWith(rootPrefix)) candidate else null
        } catch (_: Exception) {
            null
        }
    }
}
