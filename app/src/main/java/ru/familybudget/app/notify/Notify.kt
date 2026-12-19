package ru.familybudget.app.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.familybudget.app.MainActivity
import ru.familybudget.app.R
import ru.familybudget.app.data.BudgetRepository
import ru.familybudget.app.data.DueNotice
import ru.familybudget.app.data.SettingsStore
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Notifier @Inject constructor(@ApplicationContext private val context: Context) {
    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL, "Плановые платежи", NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = "Напоминания о плановых платежах и оценке недвижимости"
        manager.createNotificationChannel(channel)
    }

    fun show(notice: DueNotice) {
        ensureChannel()
        val manager = context.getSystemService(NotificationManager::class.java)
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (notice.occurrenceId != null && !notice.auto) putExtra(MainActivity.EXTRA_OCCURRENCE, notice.occurrenceId)
        }
        val content = PendingIntent.getActivity(
            context,
            (notice.occurrenceId ?: notice.title).hashCode(),
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(notice.title)
            .setContentText(notice.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notice.body))
            .setContentIntent(content)
            .setAutoCancel(true)
        if (notice.occurrenceId != null && !notice.auto) {
            val confirm = Intent(context, PlannedActionReceiver::class.java).apply {
                action = ACTION_CONFIRM
                putExtra(EXTRA_ID, notice.occurrenceId)
            }
            builder.addAction(
                0,
                "Подтвердить",
                PendingIntent.getBroadcast(
                    context,
                    notice.occurrenceId.hashCode(),
                    confirm,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }
        manager.notify((notice.occurrenceId ?: notice.title).hashCode(), builder.build())
    }

    companion object {
        const val CHANNEL = "planned"
        const val ACTION_CONFIRM = "ru.familybudget.app.CONFIRM_PLANNED"
        const val EXTRA_ID = "occurrenceId"
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface NotifyEntryPoint {
    fun repository(): BudgetRepository
}

class PlannedActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(Notifier.EXTRA_ID) ?: return
        val pending = goAsync()
        val repo = EntryPointAccessors.fromApplication(context.applicationContext, NotifyEntryPoint::class.java).repository()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repo.confirmOccurrence(id, null)
            } finally {
                pending.finish()
            }
        }
    }
}

@HiltWorker
class PlannedWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: BudgetRepository,
    private val notifier: Notifier,
    private val settings: SettingsStore,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val result = repository.runAutomations(LocalDate.now())
        result.notices.forEach { notifier.show(it) }
        if (result.propertyStale) {
            val last = settings.propertyRemindedAt()
            val days = ChronoUnit.DAYS.between(java.time.Instant.ofEpochMilli(last).atZone(java.time.ZoneId.systemDefault()).toLocalDate(), LocalDate.now())
            if (last == 0L || days >= 80) {
                notifier.show(
                    DueNotice(
                        null,
                        "Оценка недвижимости",
                        "Обновите стоимость нежилого помещения — прошло больше квартала.",
                        true,
                    ),
                )
                settings.markPropertyReminded(System.currentTimeMillis())
            }
        }
        return Result.success()
    }
}
