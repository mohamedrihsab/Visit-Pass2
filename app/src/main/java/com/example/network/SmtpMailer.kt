package com.example.network

import android.util.Base64
import android.util.Log
import com.example.data.SmtpConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

object SmtpMailer {
    private const val TAG = "SmtpMailer"
    private const val TIMEOUT_MS = 12000

    private fun sanitizeHeaderValue(value: String): String {
        return value
            .replace("\r", "")
            .replace("\n", "")
            .filter { it.code >= 0x20 || it == '\t' }
            .trim()
    }

    private fun sanitizeEmailAddress(address: String): String? {
        val cleaned = sanitizeHeaderValue(address)
        if (cleaned.isBlank() ||
            !cleaned.contains("@") ||
            cleaned.any { it.isWhitespace() || it == '<' || it == '>' || it == ';' || it == ',' }
        ) {
            return null
        }
        return cleaned
    }

    private fun escapeHtml(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
    }

    /**
     * Normalizes line endings to CRLF and applies RFC 5321 section 4.5.2 dot-stuffing
     * so no body line can prematurely terminate the SMTP DATA stream or smuggle SMTP commands.
     */
    internal fun dotStuffSmtpData(body: String): String {
        val normalized = body
            .replace("\r\n", "\n")
            .replace("\r", "\n")
        return normalized.split("\n").joinToString("\r\n") { line ->
            if (line.startsWith(".")) ".$line" else line
        }
    }

    private fun configureAndHandshakeTls(sslSocket: SSLSocket, expectedHost: String) {
        val modernProtocols = sslSocket.supportedProtocols
            .filter { it == "TLSv1.3" || it == "TLSv1.2" }
            .toTypedArray()
        if (modernProtocols.isNotEmpty()) {
            sslSocket.enabledProtocols = modernProtocols
        }
        val params = sslSocket.sslParameters
        params.endpointIdentificationAlgorithm = "HTTPS"
        sslSocket.sslParameters = params
        sslSocket.startHandshake()
        val verified = HttpsURLConnection.getDefaultHostnameVerifier()
            .verify(expectedHost, sslSocket.session)
        if (!verified) {
            throw SSLPeerUnverifiedException("SMTP TLS certificate hostname did not match $expectedHost")
        }
    }

    suspend fun sendEmail(
        config: SmtpConfig,
        recipients: List<String>,
        subject: String,
        bodyText: String,
        bodyHtml: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!config.enabled) {
            return@withContext Result.failure(IllegalStateException("SMTP Outgoing Mail Server is not enabled"))
        }
        if (config.host.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("SMTP Host cannot be empty"))
        }
        if (recipients.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No email recipients specified"))
        }

        var socket: Socket? = null
        try {
            val rawFromEmail = if (config.senderEmail.isNotBlank()) config.senderEmail else config.username
            val fromEmail = sanitizeEmailAddress(rawFromEmail)
                ?: return@withContext Result.failure(IllegalArgumentException("Valid sender email address required"))
            val fromName = sanitizeHeaderValue(if (config.senderName.isNotBlank()) config.senderName else "SAIT Pass+")
                .replace("\"", "")
            val safeSubject = sanitizeHeaderValue(subject)

            val cleanRecipients = recipients.flatMap { it.split(",") }
                .mapNotNull { sanitizeEmailAddress(it) }

            if (cleanRecipients.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Valid recipient email addresses required"))
            }

            Log.d(TAG, "Connecting to SMTP ${config.host}:${config.port} (${config.encryption})...")

            val isSsl = config.encryption.equals("SSL", ignoreCase = true) || config.port == 465
            val isStartTls = config.encryption.equals("STARTTLS", ignoreCase = true) || config.port == 587

            if (isSsl) {
                val sslFactory = SSLSocketFactory.getDefault()
                val sslSocket = sslFactory.createSocket() as SSLSocket
                sslSocket.connect(InetSocketAddress(config.host, config.port), TIMEOUT_MS)
                sslSocket.soTimeout = TIMEOUT_MS
                configureAndHandshakeTls(sslSocket, config.host)
                socket = sslSocket
            } else {
                val plainSocket = Socket()
                plainSocket.connect(InetSocketAddress(config.host, config.port), TIMEOUT_MS)
                plainSocket.soTimeout = TIMEOUT_MS
                socket = plainSocket
            }

            var reader = BufferedReader(InputStreamReader(socket.getInputStream(), "UTF-8"))
            var writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), "UTF-8"))

            fun readResponse(): String {
                val sb = StringBuilder()
                var line: String?
                while (true) {
                    line = reader.readLine() ?: break
                    sb.append(line).append("\n")
                    // Multi-line SMTP response code ends when 4th character is space or end of code
                    if (line.length >= 4 && line[3] == ' ') break
                    if (line.length == 3) break
                }
                val resp = sb.toString().trim()
                val statusCode = resp.take(3)
                Log.d(TAG, "<-- SMTP status $statusCode")
                return resp
            }

            fun sendCommand(cmd: String, hideLog: Boolean = false): String {
                val verb = cmd.substringBefore(" ").uppercase(Locale.US)
                if (hideLog) Log.d(TAG, "--> [HIDDEN]") else Log.d(TAG, "--> $verb")
                writer.write(sanitizeHeaderValue(cmd) + "\r\n")
                writer.flush()
                return readResponse()
            }

            // 1. Initial Greeting (expect 220)
            val welcome = readResponse()
            if (!welcome.startsWith("220")) {
                return@withContext Result.failure(Exception("SMTP greeting failed: $welcome"))
            }

            // 2. EHLO
            var ehloResp = sendCommand("EHLO saitgroup.local")
            if (!ehloResp.startsWith("250")) {
                ehloResp = sendCommand("HELO saitgroup.local")
                if (!ehloResp.startsWith("250")) {
                    return@withContext Result.failure(Exception("HELO failed: $ehloResp"))
                }
            }

            // 3. Enforce STARTTLS strictly — abort instead of downgrading credentials to plaintext
            if (isStartTls && !isSsl) {
                val tlsResp = sendCommand("STARTTLS")
                if (!tlsResp.startsWith("220")) {
                    return@withContext Result.failure(
                        Exception("SMTP server rejected required STARTTLS encryption ($tlsResp). Connection aborted to protect credentials.")
                    )
                }
                val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
                val sslSocket = sslFactory.createSocket(socket, config.host, config.port, true) as SSLSocket
                sslSocket.soTimeout = TIMEOUT_MS
                configureAndHandshakeTls(sslSocket, config.host)
                socket = sslSocket

                reader = BufferedReader(InputStreamReader(socket.getInputStream(), "UTF-8"))
                writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), "UTF-8"))

                // Send EHLO again post-TLS handshake
                ehloResp = sendCommand("EHLO saitgroup.local")
                if (!ehloResp.startsWith("250")) {
                    return@withContext Result.failure(Exception("Post-TLS EHLO failed: $ehloResp"))
                }
            }

            // 4. AUTH LOGIN if credentials provided — strictly refuse plaintext authentication
            if (config.username.isNotBlank() && config.password.isNotBlank()) {
                if (socket !is SSLSocket) {
                    return@withContext Result.failure(
                        IllegalStateException("Refusing to send SMTP credentials over an unencrypted connection. Enable STARTTLS or SSL/TLS.")
                    )
                }
                val authResp = sendCommand("AUTH LOGIN")
                if (authResp.startsWith("334")) {
                    val userB64 = Base64.encodeToString(config.username.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                    val userResp = sendCommand(userB64, hideLog = true)
                    if (!userResp.startsWith("334")) {
                        return@withContext Result.failure(Exception("SMTP user auth failed: $userResp"))
                    }

                    val passB64 = Base64.encodeToString(config.password.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                    val passResp = sendCommand(passB64, hideLog = true)
                    if (!passResp.startsWith("235")) {
                        return@withContext Result.failure(Exception("SMTP password auth failed: $passResp"))
                    }
                } else {
                    return@withContext Result.failure(Exception("SMTP AUTH LOGIN rejected: $authResp"))
                }
            }

            // 5. MAIL FROM
            val mailFromResp = sendCommand("MAIL FROM:<$fromEmail>")
            if (!mailFromResp.startsWith("250")) {
                return@withContext Result.failure(Exception("MAIL FROM failed: $mailFromResp"))
            }

            // 6. RCPT TO for each recipient
            var recipientCount = 0
            for (rcpt in cleanRecipients) {
                val rcptResp = sendCommand("RCPT TO:<$rcpt>")
                if (rcptResp.startsWith("250") || rcptResp.startsWith("251")) {
                    recipientCount++
                } else {
                    Log.w(TAG, "RCPT TO rejected by SMTP server (status ${rcptResp.take(3)})")
                }
            }

            if (recipientCount == 0) {
                return@withContext Result.failure(Exception("No recipients accepted by SMTP server"))
            }

            // 7. DATA
            val dataResp = sendCommand("DATA")
            if (!dataResp.startsWith("354")) {
                return@withContext Result.failure(Exception("DATA command rejected: $dataResp"))
            }

            // 8. Headers & Body
            val dateStr = SimpleDateFormat("EEE, d MMM yyyy HH:mm:ss Z", Locale.US).format(Date())
            val msgBuilder = StringBuilder()
            msgBuilder.append("From: \"$fromName\" <$fromEmail>\r\n")
            msgBuilder.append("To: ${cleanRecipients.joinToString(", ")}\r\n")
            msgBuilder.append("Subject: $safeSubject\r\n")
            msgBuilder.append("Date: $dateStr\r\n")
            msgBuilder.append("MIME-Version: 1.0\r\n")

            if (!bodyHtml.isNullOrBlank()) {
                msgBuilder.append("Content-Type: text/html; charset=UTF-8\r\n")
                msgBuilder.append("Content-Transfer-Encoding: 8bit\r\n\r\n")
                msgBuilder.append(dotStuffSmtpData(bodyHtml))
            } else {
                msgBuilder.append("Content-Type: text/plain; charset=UTF-8\r\n")
                msgBuilder.append("Content-Transfer-Encoding: 8bit\r\n\r\n")
                msgBuilder.append(dotStuffSmtpData(bodyText))
            }
            msgBuilder.append("\r\n.\r\n")

            writer.write(msgBuilder.toString())
            writer.flush()

            val endResp = readResponse()
            if (!endResp.startsWith("250")) {
                return@withContext Result.failure(Exception("Failed to finalize email delivery: $endResp"))
            }

            // 9. QUIT
            try {
                sendCommand("QUIT")
            } catch (e: Exception) {
                // Ignore QUIT errors
            }

            Log.i(TAG, "Email successfully sent to $recipientCount recipient(s)")
            Result.success("Sent to $recipientCount recipient(s)")
        } catch (e: Exception) {
            Log.e(TAG, "SMTP Error: ${e.message}", e)
            Result.failure(e)
        } finally {
            try {
                socket?.close()
            } catch (e: Exception) {
                // Ignore close error
            }
        }
    }

    suspend fun testConnection(config: SmtpConfig, targetRecipient: String): Result<String> {
        val testSubject = "SAIT Pass+ - SMTP Test Connection"
        val testBody = "This is an automated test message sent from SAIT Pass+ system.\n\n" +
                "SMTP Server: ${config.host}:${config.port}\n" +
                "Encryption: ${config.encryption}\n" +
                "Sender: ${config.senderEmail}\n" +
                "Timestamp: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}\n\n" +
                "Outgoing mail server configuration is operational."

        val testHtml = """
            <div style="font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Arial, sans-serif; max-width: 600px; padding: 24px; background-color: #ffffff; color: #0F172A; border: 1px solid #CBD5E1; border-top: 4px solid #0F2942; border-radius: 10px;">
                <h2 style="color: #0F172A; margin-top: 0; margin-bottom: 4px;">SAIT Pass+</h2>
                <h4 style="color: #064E3B; margin-top: 0; margin-bottom: 14px;">SMTP Test Connection Successful</h4>
                <p style="color: #1E293B; font-size: 14px; line-height: 1.5; margin-top: 0;">This is an automated confirmation verifying that your outgoing mail server settings are configured correctly.</p>
                <table style="width: 100%; border-collapse: collapse; margin-top: 15px; border: 1px solid #E2E8F0;">
                    <tr style="background-color: #F8FAFC;"><td style="padding: 9px 10px; font-weight: bold; color: #1E293B; border-bottom: 1px solid #E2E8F0;">Host</td><td style="padding: 9px 10px; color: #0F172A; font-weight: 600; border-bottom: 1px solid #E2E8F0;">${escapeHtml(config.host)}:${config.port}</td></tr>
                    <tr style="background-color: #FFFFFF;"><td style="padding: 9px 10px; font-weight: bold; color: #1E293B; border-bottom: 1px solid #E2E8F0;">Encryption</td><td style="padding: 9px 10px; color: #0F172A; font-weight: 600; border-bottom: 1px solid #E2E8F0;">${escapeHtml(config.encryption)}</td></tr>
                    <tr style="background-color: #F8FAFC;"><td style="padding: 9px 10px; font-weight: bold; color: #1E293B; border-bottom: 1px solid #E2E8F0;">Sender</td><td style="padding: 9px 10px; color: #0F172A; font-weight: 600; border-bottom: 1px solid #E2E8F0;">${escapeHtml(config.senderEmail)}</td></tr>
                    <tr style="background-color: #FFFFFF;"><td style="padding: 9px 10px; font-weight: bold; color: #1E293B;">Time</td><td style="padding: 9px 10px; color: #0F172A; font-weight: 600;">${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}</td></tr>
                </table>
                <p style="font-size: 12px; color: #1E293B; margin-top: 20px; margin-bottom: 0; font-weight: 600;">SAIT Group Security &amp; Visitor Administration</p>
            </div>
        """.trimIndent()

        return sendEmail(
            config = config,
            recipients = listOf(targetRecipient),
            subject = testSubject,
            bodyText = testBody,
            bodyHtml = testHtml
        )
    }
}
