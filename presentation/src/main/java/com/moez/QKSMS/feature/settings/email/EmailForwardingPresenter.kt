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

import android.content.Context
import com.uber.autodispose.android.lifecycle.scope
import com.uber.autodispose.autoDisposable
import dev.octoshrimpy.quik.R
import dev.octoshrimpy.quik.common.base.QkPresenter
import dev.octoshrimpy.quik.common.util.extensions.makeToast
import dev.octoshrimpy.quik.feature.settings.email.EmailForwardingView.Field
import dev.octoshrimpy.quik.repository.EmailRepository
import dev.octoshrimpy.quik.util.Preferences
import io.reactivex.Completable
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.rxkotlin.plusAssign
import io.reactivex.schedulers.Schedulers
import timber.log.Timber
import javax.inject.Inject

class EmailForwardingPresenter @Inject constructor(
    private val context: Context,
    private val emailRepo: EmailRepository,
    private val prefs: Preferences
) : QkPresenter<EmailForwardingView, EmailForwardingState>(EmailForwardingState()) {

    companion object {
        private const val PORT_STARTTLS = 587
        private const val PORT_TLS = 465
    }

    init {
        disposables += prefs.emailForwarding.asObservable()
            .subscribe { enabled -> newState { copy(enabled = enabled) } }

        disposables += prefs.emailRecipient.asObservable()
            .subscribe { recipient -> newState { copy(recipient = recipient) } }

        disposables += prefs.emailHost.asObservable()
            .subscribe { host -> newState { copy(host = host) } }

        disposables += prefs.emailPort.asObservable()
            .subscribe { port -> newState { copy(port = port) } }

        disposables += prefs.emailSecurity.asObservable()
            .subscribe { security -> newState { copy(security = security) } }

        disposables += prefs.emailUsername.asObservable()
            .subscribe { username -> newState { copy(username = username) } }

        disposables += prefs.emailPassword.asObservable()
            .subscribe { password -> newState { copy(hasPassword = password.isNotEmpty()) } }
    }

    override fun bindIntents(view: EmailForwardingView) {
        super.bindIntents(view)

        view.preferenceClicks()
            .map { it.id }
            .withLatestFrom(state) { id, state -> id to state }
            .autoDisposable(view.scope())
            .subscribe { (id, state) ->
                when (id) {
                    R.id.enabled -> prefs.emailForwarding.set(!state.enabled)
                    R.id.recipient -> view.showFieldDialog(Field.RECIPIENT, state.recipient)
                    R.id.host -> view.showFieldDialog(Field.HOST, state.host)
                    R.id.security -> view.showSecurityDialog()
                    R.id.port -> view.showFieldDialog(Field.PORT, state.port.toString())
                    R.id.username -> view.showFieldDialog(Field.USERNAME, state.username)
                    // never show the stored password
                    R.id.password -> view.showFieldDialog(Field.PASSWORD, "")
                    R.id.test -> if (!state.sendingTest) sendTestEmail()
                }
            }

        view.fieldChanged()
            .autoDisposable(view.scope())
            .subscribe { (field, text) ->
                val value = text.trim()
                when (field) {
                    Field.RECIPIENT -> prefs.emailRecipient.set(value)
                    Field.HOST -> prefs.emailHost.set(value)
                    Field.PORT -> prefs.emailPort.set(
                        value.toIntOrNull()?.takeIf { it in 1..65535 }
                            ?: defaultPort(prefs.emailSecurity.get())
                    )
                    Field.USERNAME -> prefs.emailUsername.set(value)
                    Field.PASSWORD -> emailRepo.setPassword(value)
                }
            }

        view.securitySelected()
            .autoDisposable(view.scope())
            .subscribe { security ->
                // Keep the port if it was customized
                if (prefs.emailPort.get() == defaultPort(prefs.emailSecurity.get()))
                    prefs.emailPort.set(defaultPort(security))
                prefs.emailSecurity.set(security)
            }
    }

    private fun defaultPort(security: Int) =
        if (security == Preferences.EMAIL_SECURITY_TLS) PORT_TLS else PORT_STARTTLS

    private fun sendTestEmail() {
        val config = emailRepo.getConfig()
        if (!config.isComplete) {
            context.makeToast(R.string.settings_email_incomplete)
            return
        }

        newState { copy(sendingTest = true) }

        val subject = context.getString(R.string.app_name)
        val body = context.getString(R.string.settings_email_test_body)
        disposables += Completable.fromAction { emailRepo.send(config, subject, body) }
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .doFinally { newState { copy(sendingTest = false) } }
            .subscribe({
                context.makeToast(R.string.settings_email_test_sent)
            }, { error ->
                Timber.w(error, "test email failed")
                context.makeToast(context.getString(
                    R.string.settings_email_test_failed,
                    error.message?.trim() ?: error.javaClass.simpleName
                ))
            })
    }

}
