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

interface EmailRepository {

    /**
     * Returns the account configured by the user. It might be incomplete
     */
    fun getConfig(): EmailConfig

    /**
     * Encrypts and stores the password. An empty password removes the stored one
     */
    fun setPassword(password: String)

    /**
     * Sends an email to the recipient in [config]. This blocks on the network, and throws a
     * javax.mail.MessagingException if the email can't be sent
     */
    fun send(config: EmailConfig, subject: String, body: String)

}
