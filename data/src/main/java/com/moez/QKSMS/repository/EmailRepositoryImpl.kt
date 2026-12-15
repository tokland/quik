/*
 * This file is part of QUIK.
 *
 * QUIK is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * QUIK is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with QUIK.  If not, see <http://www.gnu.org/licenses/>.
 */
package dev.octoshrimpy.quik.repository

import dev.octoshrimpy.quik.model.EmailConfig
import dev.octoshrimpy.quik.util.KeystoreCipher
import dev.octoshrimpy.quik.util.Preferences
import java.util.Date
import java.util.Properties
import javax.inject.Inject
import javax.mail.Message
import javax.mail.Session
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage

class EmailRepositoryImpl @Inject constructor(
    private val cipher: KeystoreCipher,
    private val prefs: Preferences
) : EmailRepository {

    companion object {
        private const val TIMEOUT_MILLIS = "30000"

        /**
         * The connection is always encrypted and the certificate of the server verified, otherwise
         * we'd be leaking both the password and the messages
         */
        internal fun createSession(config: EmailConfig): Session = Session.getInstance(
            Properties().apply {
                put("mail.smtp.host", config.host)
                put("mail.smtp.port", config.port.toString())
                put("mail.smtp.auth", "true")
                put("mail.smtp.ssl.checkserveridentity", "true")
                put("mail.smtp.connectiontimeout", TIMEOUT_MILLIS)
                put("mail.smtp.timeout", TIMEOUT_MILLIS)
                put("mail.smtp.writetimeout", TIMEOUT_MILLIS)

                when (config.security) {
                    Preferences.EMAIL_SECURITY_TLS -> put("mail.smtp.ssl.enable", "true")
                    else -> {
                        put("mail.smtp.starttls.enable", "true")
                        put("mail.smtp.starttls.required", "true")
                    }
                }
            }
        )

        internal fun createMessage(
            session: Session, config: EmailConfig, subject: String, body: String
        ) = MimeMessage(session).apply {
            val recipients = InternetAddress.parse(config.recipient)

            // Some servers use a plain username instead of an email address
            setFrom(if ('@' in config.username) InternetAddress(config.username) else recipients.first())
            setRecipients(Message.RecipientType.TO, recipients)

            // The subject might include text from the sender, don't let it add other headers
            setSubject(subject.replace(Regex("\\p{Cntrl}+"), " "), "UTF-8")
            setText(body, "UTF-8")
            sentDate = Date()
            saveChanges()
        }
    }

    override fun getConfig() = EmailConfig(
        recipient = prefs.emailRecipient.get(),
        host = prefs.emailHost.get(),
        port = prefs.emailPort.get(),
        security = prefs.emailSecurity.get(),
        username = prefs.emailUsername.get(),
        password = prefs.emailPassword.get().takeIf { it.isNotEmpty() }?.let(cipher::decrypt) ?: ""
    )

    override fun setPassword(password: String) =
        prefs.emailPassword.set(if (password.isEmpty()) "" else cipher.encrypt(password))

    override fun send(config: EmailConfig, subject: String, body: String) {
        val session = createSession(config)
        val message = createMessage(session, config, subject, body)

        session.getTransport("smtp").use { transport ->
            transport.connect(config.username, config.password)
            transport.sendMessage(message, message.allRecipients)
        }
    }

}
