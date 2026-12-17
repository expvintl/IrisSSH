package dev.iris.ssh.service.session

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.iris.ssh.app.AppStrings
import dev.iris.ssh.app.R

/**
 * 会话前台服务：仅负责让进程在后台保持存活并展示常驻通知。
 * 真正的连接由进程内 [SessionManager] 管理。
 *
 * 使用 `specialUse` 而非 `dataSync`：Android 15 对 dataSync 有 6 小时/24 小时硬上限。
 */
class SessionService : Service() {
    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DISCONNECT) {
            // 仅关闭通知生成时对应的会话，过期通知不得误断后续新连接。
            manager?.disconnectSessions(intent.getStringArrayListExtra(EXTRA_IDS).orEmpty())
        }
        val ids = manager?.activeIds().orEmpty()
        // 必须先调用 startForeground 再判断会话是否仍然活跃：
        // startForegroundService() 的请求在系统消息队列中排队，onStartCommand 执行前连接可能已瞬间失败/被断开，
        // 此时若直接 stopSelf 而不 startForeground，系统会在约 10 秒后抛
        // ForegroundServiceDidNotStartInTimeException 令进程崩溃。
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(ids),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                } else {
                    0
                },
            )
        } catch (e: Exception) {
            Log.w(TAG, "startForeground failed", e)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (ids.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                AppStrings.get(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = AppStrings.get(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(ids: List<String>): Notification {
        val disconnect = PendingIntent.getService(
            this,
            1,
            Intent(this, SessionService::class.java)
                .setAction(ACTION_DISCONNECT)
                .putStringArrayListExtra(EXTRA_IDS, ArrayList(ids)),
            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                0,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_terminal)
            .setContentTitle("IrisSSH")
            .setContentText(if (ids.isEmpty()) AppStrings.get(R.string.notification_preparing) else AppStrings.get(R.string.notification_sessions_count, ids.size))
            .apply {
                if (ids.isNotEmpty()) {
                    addAction(
                        android.R.drawable.ic_menu_close_clear_cancel,
                        if (ids.size == 1) AppStrings.get(R.string.action_disconnect) else AppStrings.get(R.string.notification_action_disconnect_all),
                        disconnect,
                    )
                }
            }
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .apply { if (contentIntent != null) setContentIntent(contentIntent) }
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "ssh_sessions"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_DISCONNECT = "dev.iris.ssh.action.DISCONNECT"
        private const val ACTION_REFRESH = "dev.iris.ssh.action.REFRESH"
        private const val EXTRA_IDS = "session_ids"
        private const val TAG = "SessionService"

        @Volatile private var manager: SessionManager? = null

        private val lock = Any()

        internal fun update(context: Context, owner: SessionManager) {
            synchronized(lock) {
                val intent = Intent(context, SessionService::class.java).setAction(ACTION_REFRESH)
                val running = owner.activeIds().isNotEmpty()
                // 不随 running 置空：onStartCommand 可能在会话结束之后才执行，仍需通过 owner 读取最新状态；
                // 同时避免服务 onDestroy 清理引用与新一次 startForegroundService 之间的竞态。
                manager = owner
                if (running) {
                    try {
                        ContextCompat.startForegroundService(context, intent)
                    } catch (e: Exception) {
                        Log.w(TAG, "startForegroundService failed", e)
                    }
                } else {
                    // 用 startService（而不是 stopService）通知服务自行收敛：
                    // 若此时存在尚未执行 onStartCommand 的 startForegroundService 请求，
                    // stopService 会走系统 “Bringing down service while still waiting for start foreground”
                    // 分支，约 10 秒后仍抛 ForegroundServiceDidNotStartInTimeException。
                    // 投递普通 startService 让 onStartCommand 统一先 startForeground（满足前台服务契约），
                    // 发现无活跃会话后再 stopForeground(REMOVE) + stopSelf；服务已在运行时（startRequested=true）
                    // 后台也允许这种 startService；若服务未运行且应用在后台，系统会抛异常，此处捕获忽略即可。
                    try {
                        context.startService(intent)
                    } catch (e: Exception) {
                        Log.w(TAG, "startService failed", e)
                    }
                }
            }
        }
    }
}
