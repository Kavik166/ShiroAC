/*
 * This file is part of Shiro, a modified version of Shard (https://github.com/KaelusAI/Shard).
 * Copyright (C) 2026 Shiro contributors
 *
 * Shiro is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Shiro is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package ac.shiro.data

import ac.shiro.config.ConfigManager
import ac.shiro.http.ShiroHttp
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URI
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.logging.Logger
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Sends finished collect recordings (plugins/Shiro/collect/<session>/) to the Shiro backend, which
 * stores them under data/datasets/<label>/ for training new models. A session that was uploaded
 * gets an [UPLOADED_MARKER] file; sessions without it are retried on the next start.
 */
class DatasetUploader(
  private val logger: Logger,
  private val http: ShiroHttp,
  private val configManager: ConfigManager,
) {
  /** Returns true when the session is on the backend (now or before). */
  @Suppress("TooGenericExceptionCaught", "ReturnCount")
  fun upload(session: File): Boolean {
    if (File(session, UPLOADED_MARKER).exists()) return true
    val settings = configManager.settings
    if (!settings.collect.upload) return false
    val ai = settings.ai
    if (!ai.enabled || ai.key.isBlank() || ai.key == PLACEHOLDER_KEY) return false
    val url = ai.deviceUrl("datasets")
    if (url == null) {
      logger.warning(
        "[Collect] Not uploading ${session.name}: ai.server must be https or localhost"
      )
      return false
    }
    val files = session.listFiles { f -> f.isFile && MEMBER.matches(f.name) }.orEmpty().toList()
    if (files.none { it.name == META_FILE }) return false
    return try {
      val zip = zip(files)
      val request =
        http
          .keyed(URI.create(url), ai.key)
          .header("Content-Type", "application/zip")
          .header("X-Collect-Session", safeName(session.name))
          .timeout(UPLOAD_TIMEOUT)
          .POST(HttpRequest.BodyPublishers.ofByteArray(zip))
          .build()
      val response = http.client.send(request, HttpResponse.BodyHandlers.ofString())
      if (response.statusCode() in HTTP_OK) {
        File(session, UPLOADED_MARKER).writeText(System.currentTimeMillis().toString())
        logger.info("[Collect] Uploaded ${session.name} to the backend (${zip.size / KIB} KiB)")
        true
      } else {
        logger.warning(
          "[Collect] Upload of ${session.name} failed: HTTP ${response.statusCode()} " +
            response.body().take(MAX_BODY_LOG)
        )
        false
      }
    } catch (e: Exception) {
      logger.warning("[Collect] Upload of ${session.name} failed: ${e.message}")
      false
    }
  }

  /** Uploads every saved session that has not reached the backend yet. */
  fun uploadPending(dataFolder: File) {
    if (!configManager.settings.collect.upload) return
    val root = File(dataFolder, COLLECT_DIR)
    val pending =
      root
        .listFiles { f -> f.isDirectory && !f.name.startsWith(".") }
        .orEmpty()
        .filter { !File(it, UPLOADED_MARKER).exists() }
        .sortedBy { it.name }
    for (session in pending) {
      if (!upload(session)) return // backend down or not configured: try again next start
    }
  }

  private fun zip(files: List<File>): ByteArray {
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
      for (file in files.sortedBy { it.name }) {
        zip.putNextEntry(ZipEntry(file.name))
        file.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
      }
    }
    return out.toByteArray()
  }

  private fun safeName(name: String): String =
    name.replace(UNSAFE, "_").trimStart('.', '_').take(MAX_NAME).ifBlank { "session" }

  companion object {
    const val UPLOADED_MARKER = ".uploaded"
    private const val COLLECT_DIR = "collect"
    private const val META_FILE = "session.meta"
    private const val PLACEHOLDER_KEY = "API-KEY"
    private const val KIB = 1024
    private const val MAX_BODY_LOG = 200
    private const val MAX_NAME = 128
    private val HTTP_OK = 200..299
    private val MEMBER = Regex("""w\d{1,7}\.csv|session\.meta""")
    private val UNSAFE = Regex("[^A-Za-z0-9_.\\-]")
    private val UPLOAD_TIMEOUT: Duration = Duration.ofMinutes(5)
  }
}
