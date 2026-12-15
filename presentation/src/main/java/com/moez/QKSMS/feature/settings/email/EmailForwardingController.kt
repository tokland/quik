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

import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.jakewharton.rxbinding2.view.clicks
import dev.octoshrimpy.quik.R
import dev.octoshrimpy.quik.common.QkDialog
import dev.octoshrimpy.quik.common.base.QkController
import dev.octoshrimpy.quik.common.widget.PreferenceView
import dev.octoshrimpy.quik.common.widget.TextInputDialog
import dev.octoshrimpy.quik.databinding.EmailForwardingControllerBinding
import dev.octoshrimpy.quik.feature.settings.email.EmailForwardingView.Field
import dev.octoshrimpy.quik.injection.appComponent
import io.reactivex.Observable
import io.reactivex.subjects.PublishSubject
import io.reactivex.subjects.Subject
import javax.inject.Inject

class EmailForwardingController : QkController<EmailForwardingControllerBinding, EmailForwardingView, EmailForwardingState, EmailForwardingPresenter>(), EmailForwardingView {

    override fun inflateBinding(inflater: LayoutInflater, container: ViewGroup): EmailForwardingControllerBinding =
        EmailForwardingControllerBinding.inflate(inflater, container, false)

    @Inject override lateinit var presenter: EmailForwardingPresenter
    @Inject lateinit var securityDialog: QkDialog

    private val fieldChangedSubject: Subject<Pair<Field, String>> = PublishSubject.create()

    init {
        appComponent.inject(this)

        securityDialog.adapter.setData(R.array.settings_email_securities)
    }

    override fun onAttach(view: View) {
        super.onAttach(view)
        presenter.bindIntents(this)
        setTitle(R.string.settings_email_title)
        showBackButton(true)
    }

    override fun preferenceClicks(): Observable<PreferenceView> = (0 until binding.preferences.childCount)
        .map { index -> binding.preferences.getChildAt(index) }
        .mapNotNull { view -> view as? PreferenceView }
        .map { preference -> preference.clicks().map { preference } }
        .let { preferences -> Observable.merge(preferences) }

    override fun fieldChanged(): Observable<Pair<Field, String>> = fieldChangedSubject

    override fun securitySelected(): Observable<Int> = securityDialog.adapter.menuItemClicks

    override fun showFieldDialog(field: Field, value: String) {
        val (title, inputType) = when (field) {
            Field.RECIPIENT -> R.string.settings_email_recipient_title to InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            Field.HOST -> R.string.settings_email_host_title to InputType.TYPE_TEXT_VARIATION_URI
            Field.PORT -> R.string.settings_email_port_title to InputType.TYPE_CLASS_NUMBER
            Field.USERNAME -> R.string.settings_email_username_title to InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            Field.PASSWORD -> R.string.settings_email_password_title to InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        TextInputDialog(
            activity!!,
            activity!!.getString(title),
            { text -> fieldChangedSubject.onNext(field to text) },
            if (field == Field.PORT) inputType else InputType.TYPE_CLASS_TEXT or inputType
        ).setText(value).show()
    }

    override fun showSecurityDialog() = securityDialog.show(activity!!)

    override fun render(state: EmailForwardingState) {
        val resources = binding.root.resources
        val notSet = resources.getString(R.string.settings_email_not_set)

        binding.enabled.checkbox?.isChecked = state.enabled
        binding.recipient.summary = state.recipient.ifEmpty { notSet }
        binding.host.summary = state.host.ifEmpty { notSet }
        binding.security.summary = resources.getStringArray(R.array.settings_email_securities)[state.security]
        securityDialog.adapter.selectedItem = state.security
        binding.port.summary = state.port.toString()
        binding.username.summary = state.username.ifEmpty { notSet }
        binding.password.summary = resources.getString(when (state.hasPassword) {
            true -> R.string.settings_email_password_set
            false -> R.string.settings_email_password_help
        })
        binding.test.summary = when (state.sendingTest) {
            true -> resources.getString(R.string.settings_email_test_sending)
            false -> null
        }
    }

}
