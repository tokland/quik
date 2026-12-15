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
package dev.octoshrimpy.quik.model

import dev.octoshrimpy.quik.util.Preferences

/**
 * SMTP account used to forward received messages, see [Preferences.emailForwarding]
 *
 * Not a data class, so that the password can't end up in a log through toString()
 */
class EmailConfig(
    val recipient: String,
    val host: String,
    val port: Int,
    val security: Int,
    val username: String,
    val password: String
) {

    val isComplete: Boolean
        get() = listOf(recipient, host, username, password).none { it.isBlank() } && port in 1..65535

}
