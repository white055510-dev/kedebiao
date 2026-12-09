package com.baishihao.kedebiao

import android.annotation.TargetApi
import android.app.Activity
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import com.microsoft.appcenter.AppCenter
import com.microsoft.appcenter.analytics.Analytics
import com.microsoft.appcenter.crashes.Crashes
import com.baishihao.kedebiao.schedule_settings.ScheduleSettingsActivity
import com.baishihao.kedebiao.utils.Const
import com.baishihao.kedebiao.utils.getPrefer
import es.dmoral.toasty.Toasty
import kotlinx.coroutines.launch

class App : Application() {

    var activityCount = 0

    override fun onCreate() {
        super.onCreate()
        Toasty.Config.getInstance()
                .setToastTypeface(Typeface.DEFAULT_BOLD)
                .setTextSize(12)
                .apply()
        // 崩溃统计的 App Secret 由本地 secrets.properties 注入，未配置时不上报
        val appCenterSecret = BuildConfig.APPCENTER_SECRET
        if (!BuildConfig.DEBUG && appCenterSecret.isNotBlank()) {
            AppCenter.start(this, appCenterSecret,
                    Analytics::class.java, Crashes::class.java)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // 课程提醒渠道：必须是高优先级 + 锁屏可见，才能在锁屏上像正版那样弹出来
            createRemindChannel(this)
            createNotificationChannel(this, "news", "公告", NotificationManager.IMPORTANCE_LOW)
        }
        when (getPrefer().getInt(Const.KEY_DAY_NIGHT_THEME, 2)) {
            0 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            1 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            2 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }
        // 独立上课提醒：App 启动时安排当天课程提醒（不依赖桌面小部件）
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            try {
                val i = android.content.Intent(this, com.baishihao.kedebiao.utils.CourseRemindReceiver::class.java)
                i.action = com.baishihao.kedebiao.utils.CourseRemindReceiver.ACTION_SCHEDULE
                sendBroadcast(i)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, 800)

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityPaused(activity: Activity) {
            }

            override fun onActivityResumed(activity: Activity) {
            }

            override fun onActivityStarted(activity: Activity) {
                activityCount++
            }

            override fun onActivityDestroyed(activity: Activity) {
            }

            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {
            }

            override fun onActivityStopped(activity: Activity) {
                activityCount--
                if (activity is ScheduleSettingsActivity && activityCount == 0) {
                    Toasty.info(applicationContext, "对小部件的编辑需要按「返回键」退出设置页面才能生效哦", Toast.LENGTH_LONG).show()
                }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            }

        })
    }

    @TargetApi(Build.VERSION_CODES.O)
    private fun createNotificationChannel(context: Context, channelId: String, channelName: String, importance: Int) {
        val channel = NotificationChannel(channelId, channelName, importance)
        channel.setShowBadge(true)
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    /**
     * 课程提醒专用渠道。
     * 渠道属性一旦创建就不能改，所以要用新的 id（v2）；旧的顺手删掉避免用户看到两个同名渠道。
     */
    @TargetApi(Build.VERSION_CODES.O)
    private fun createRemindChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
                com.baishihao.kedebiao.utils.CourseRemindReceiver.CHANNEL_ID,
                "课程提醒",
                NotificationManager.IMPORTANCE_HIGH)
        channel.setShowBadge(true)
        channel.enableVibration(true)
        channel.vibrationPattern = longArrayOf(0, 500, 300, 500)
        // 关键：允许在锁屏上显示完整内容
        channel.lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        channel.setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI,
                android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
        nm.createNotificationChannel(channel)
        try {
            nm.deleteNotificationChannel("schedule_reminder")
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

}