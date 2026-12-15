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
import dev.octoshrimpy.quik.util.Preferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class EmailRepositoryTest {

    private fun config(
        recipient: String = "me@example.com",
        security: Int = Preferences.EMAIL_SECURITY_STARTTLS,
        username: String = "user@example.com",
        password: String = "secret",
        port: Int = 587
    ) = EmailConfig(recipient, "smtp.example.com", port, security, username, password)

    private fun message(config: EmailConfig, subject: String = "Subject", body: String = "Body") =
        EmailRepositoryImpl.createMessage(
            EmailRepositoryImpl.createSession(config), config, subject, body
        )

    @Test
    fun incompleteConfig() {
        assertTrue(config().isComplete)
        assertFalse(config(recipient = "").isComplete)
        assertFalse(config(password = "").isComplete)
        assertFalse(config(port = 0).isComplete)
    }

    @Test
    fun configDoesNotExposePassword() {
        assertFalse("secret" in config().toString())
    }

    @Test
    fun startTlsIsRequired() {
        val session = EmailRepositoryImpl.createSession(config())
        assertEquals("true", session.getProperty("mail.smtp.starttls.required"))
        assertEquals("true", session.getProperty("mail.smtp.ssl.checkserveridentity"))
        assertNull(session.getProperty("mail.smtp.ssl.enable"))
    }

    @Test
    fun implicitTls() {
        val session = EmailRepositoryImpl.createSession(config(security = Preferences.EMAIL_SECURITY_TLS))
        assertEquals("true", session.getProperty("mail.smtp.ssl.enable"))
        assertEquals("true", session.getProperty("mail.smtp.ssl.checkserveridentity"))
    }

    @Test
    fun messageKeepsUnicode() {
        val output = ByteArrayOutputStream()
        val message = message(config(), "SMS: Núria", "Què tal? 👋")
        message.writeTo(output)
        assertEquals("SMS: Núria", message.subject)
        assertEquals("Què tal? 👋", message.content)
        assertTrue("charset=UTF-8" in output.toString())
    }

    @Test
    fun subjectCannotInjectHeaders() {
        val message = message(config(), "SMS: Eve\r\nBcc: eve@example.com")
        assertNull(message.getHeader("Bcc"))
        assertEquals("SMS: Eve Bcc: eve@example.com", message.subject)
        assertEquals(1, message.allRecipients.size)
    }

    @Test
    fun severalRecipients() {
        val message = message(config(recipient = "a@example.com, b@example.com"))
        assertEquals(listOf("a@example.com", "b@example.com"), message.allRecipients.map { it.toString() })
    }

    @Test
    fun usernameThatIsNotAnAddress() {
        assertEquals("user@example.com", message(config()).from.single().toString())
        assertEquals("me@example.com", message(config(username = "user")).from.single().toString())
    }

}
