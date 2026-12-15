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
package dev.octoshrimpy.quik.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.octoshrimpy.quik.manager.NotificationManager
import dev.octoshrimpy.quik.model.Message
import dev.octoshrimpy.quik.repository.ConversationRepository
import dev.octoshrimpy.quik.repository.EmailRepository
import dev.octoshrimpy.quik.repository.MessageRepository
import dev.octoshrimpy.quik.util.Preferences
import timber.log.Timber
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.mail.AuthenticationFailedException
import javax.mail.MessagingException
import javax.mail.internet.AddressException

/**
 * Forwards a received message by email. This is a separate worker from the ones receiving the
 * messages so that it can wait for a network connection, and be retried, on its own
 */
class ForwardEmailWorker(appContext: Context, workerParams: WorkerParameters)
    : Worker(appContext, workerParams) {
    companion object {
        private const val INPUT_DATA_KEY_MESSAGE_ID = "messageId"

        // With the exponential backoff, this keeps trying for about 8 hours
        private const val MAX_ATTEMPTS = 11
        private const val BACKOFF_SECONDS = 30L

        fun enqueue(context: Context, messageId: Long) {
            WorkManager.getInstance(context).enqueue(
                OneTimeWorkRequestBuilder<ForwardEmailWorker>()
                    .setInputData(workDataOf(INPUT_DATA_KEY_MESSAGE_ID to messageId))
                    .setConstraints(
                        Constraints.Builder()
                            .setRequiredNetworkType(NetworkType.CONNECTED)
                            .build()
                    )
                    .setBackoffCriteria(
                        BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS
                    )
                    .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    .build()
            )
        }
    }

    @Inject lateinit var conversationRepo: ConversationRepository
    @Inject lateinit var emailRepo: EmailRepository
    @Inject lateinit var messageRepo: MessageRepository
    @Inject lateinit var notificationManager: NotificationManager
    @Inject lateinit var prefs: Preferences

    override fun doWork(): Result {
        Timber.v("started")

        // the user might have disabled forwarding while we were waiting for the network
        if (!prefs.emailForwarding.get())
            return Result.success()

        val config = emailRepo.getConfig()
        if (!config.isComplete) {
            Timber.w("email forwarding is enabled but not configured")
            return Result.failure()
        }

        val message = messageRepo.getMessage(inputData.getLong(INPUT_DATA_KEY_MESSAGE_ID, -1))
            ?: return Result.failure()

        val sender = getSender(message)
        val date = DateFormat.getDateTimeInstance().format(Date(message.date))

        return try {
            emailRepo.send(
                config,
                subject = "${if (message.isMms()) "MMS" else "SMS"}: $sender",
                body = "${message.getSummary()}\n\n-- \n$sender\n$date\n"
            )
            Timber.v("finished")
            Result.success()
        } catch (e: AuthenticationFailedException) {
            // trying again with the same credentials could get the account locked
            Timber.e(e, "wrong email credentials")
            Result.failure()
        } catch (e: AddressException) {
            Timber.e(e, "wrong email address")
            Result.failure()
        } catch (e: MessagingException) {
            Timber.e(e, "couldn't forward message, attempt ${runAttemptCount + 1}")
            if (runAttemptCount + 1 < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    /**
     * Returns the address of the sender, with their name if they are in the contacts
     */
    private fun getSender(message: Message): String {
        val recipients = conversationRepo.getConversation(message.threadId)?.recipients.orEmpty()
        val recipient = recipients.singleOrNull() ?: recipients.find { it.address == message.address }
        val name = recipient?.contact?.name?.takeIf { it.isNotBlank() }

        return if (name == null) message.address else "$name (${message.address})"
    }

    override fun getForegroundInfo() = ForegroundInfo(
        0,
        notificationManager.getForegroundNotificationForWorkersOnOlderAndroids()
    )

}
