package ph.edu.ciit.shuttletracker.data

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ph.edu.ciit.shuttletracker.MainActivity
import java.util.concurrent.atomic.AtomicInteger

/** Phone notifications. Each alert gets its own id so later ones never overwrite earlier ones. */
class Notifier(private val ctx: Context) {
    companion object {
        const val CH_ALERTS = "shuttle_alerts"     // high importance: head down, shuttle here, driver messages
        const val CH_ONGOING = "shuttle_ongoing"   // low importance: "Waiting for shuttle" / "Sharing location"
        const val ID_STUDENT_SERVICE = 2001
        const val ID_DRIVER_SERVICE = 2002
    }

    private val nextId = AtomicInteger(3000)

    init {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_ALERTS, "Shuttle alerts", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Head down now, shuttle arriving, driver messages"
            enableVibration(true)
        })
        nm.createNotificationChannel(NotificationChannel(CH_ONGOING, "Shuttle status", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Shown while waiting for the shuttle or sharing driver location"
        })
    }

    fun canPost(): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    @Suppress("MissingPermission")
    fun alert(title: String, text: String) {
        if (!canPost()) return
        val n = NotificationCompat.Builder(ctx, CH_ALERTS)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openApp())
            .setAutoCancel(true).build()
        NotificationManagerCompat.from(ctx).notify(nextId.incrementAndGet(), n)
    }

    fun ongoing(title: String, text: String): Notification =
        NotificationCompat.Builder(ctx, CH_ONGOING)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle(title).setContentText(text)
            .setOngoing(true).setOnlyAlertOnce(true)
            .setContentIntent(openApp())
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

    @Suppress("MissingPermission")
    fun updateOngoing(id: Int, title: String, text: String) {
        if (!canPost()) return
        NotificationManagerCompat.from(ctx).notify(id, ongoing(title, text))
    }
}
