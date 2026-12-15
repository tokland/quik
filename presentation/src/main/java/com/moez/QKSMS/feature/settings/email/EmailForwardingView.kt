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
package dev.octoshrimpy.quik.feature.settings.email

import dev.octoshrimpy.quik.common.base.QkViewContract
import dev.octoshrimpy.quik.common.widget.PreferenceView
import io.reactivex.Observable

interface EmailForwardingView : QkViewContract<EmailForwardingState> {

    enum class Field { RECIPIENT, HOST, PORT, USERNAME, PASSWORD }

    fun preferenceClicks(): Observable<PreferenceView>
    fun fieldChanged(): Observable<Pair<Field, String>>
    fun securitySelected(): Observable<Int>

    fun showFieldDialog(field: Field, value: String)
    fun showSecurityDialog()

}
