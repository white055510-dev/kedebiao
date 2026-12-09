package com.baishihao.kedebiao.utils

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.baishihao.kedebiao.AppDatabase
import com.baishihao.kedebiao.R
import com.baishihao.kedebiao.schedule.ScheduleActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * 独立的上课提醒，行为对齐正版：设一次开关，之后靠系统闹钟自己滚动，不需要每天打开 App。
 *
 * - ACTION_SCHEDULE：重排未来 3 天所有未到时间的课，并挂一个「次日 00:10」的心跳闹钟
 * - ACTION_FIRE：闹钟到点，发出通知，并顺手再排一次（双保险）
 * - ACTION_CANCEL：取消某条通知
 * - ACTION_SILENCE：真的开启勿扰，并在下课时自动恢复
 * - ACTION_RESTORE_DND：下课时恢复勿扰之前的状态
 */
class CourseRemindReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_SCHEDULE = "kede.action.SCHEDULE_REMIND"
        const val ACTION_FIRE = "kede.action.REMIND_FIRE"
        const val ACTION_CANCEL = "kede.action.REMIND_CANCEL"
        const val ACTION_SILENCE = "kede.action.REMIND_SILENCE"
        const val ACTION_RESTORE_DND = "kede.action.RESTORE_DND"
        const val EXTRA_INDEX = "idx"
        const val EXTRA_COURSE = "course"
        const val EXTRA_ROOM = "room"
        const val EXTRA_TIME = "time"
        const val EXTRA_END_TIME = "endTime"
        const val EXTRA_BEFORE = "before"

        /** 通知渠道：属性创建后不可修改，改行为时必须换新 id */
        const val CHANNEL_ID = "schedule_reminder_v2"

        /** 往后排几天（真正的防漏靠心跳重排，这里只是兜底窗口） */
        private const val DAYS_AHEAD = 3
        /** 提醒闹钟 requestCode 基址（避开小部件用的 0..） */
        private const val REQ_BASE = 1000
        /** 心跳闹钟 requestCode */
        private const val REQ_HEARTBEAT = 9001
        /** 下课后恢复勿扰的 requestCode */
        private const val REQ_DND_RESTORE = 9002
        /** 每天最多可能有多少门课，用于清理旧闹钟 */
        private const val MAX_INDEX = 40

        /** 异步重排（App 启动、Activity 回前台、开机广播都走这里） */
        fun schedule(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    runSchedule(context)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        /** 立刻弹一条示例提醒，用来验证通知链路是否正常 */
        fun testNotify(context: Context) {
            val startCal = Calendar.getInstance().apply { add(Calendar.MINUTE, 1) }
            val endCal = Calendar.getInstance().apply {
                timeInMillis = startCal.timeInMillis
                add(Calendar.MINUTE, 45)
            }
            postNotification(
                    context,
                    8888,
                    "高等数学",
                    "教学楼A-302",
                    format(startCal),
                    format(endCal),
                    context.getPrefer().getInt(Const.KEY_REMINDER_TIME, 20)
            )
        }

        /**
         * 调试用：delaySeconds 秒后走真实闹钟链路弹一条提醒。
         * 卡片里显示的时间 = 触发那一刻 + 提前分钟数，保证「N 分钟后上课」和显示的时间对得上。
         */
        fun testAlarm(context: Context, delaySeconds: Int) {
            try {
                val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val before = context.getPrefer().getInt(Const.KEY_REMINDER_TIME, 20)
                val startCal = Calendar.getInstance().apply {
                    add(Calendar.SECOND, delaySeconds)
                    add(Calendar.MINUTE, before)
                }
                val endCal = Calendar.getInstance().apply {
                    timeInMillis = startCal.timeInMillis
                    add(Calendar.MINUTE, 45)
                }
                val intent = Intent(context, CourseRemindReceiver::class.java).apply {
                    action = ACTION_FIRE
                    putExtra(EXTRA_INDEX, 8888)
                    putExtra(EXTRA_COURSE, "闹钟链路测试")
                    putExtra(EXTRA_ROOM, "教学楼A-302")
                    putExtra(EXTRA_TIME, format(startCal))
                    putExtra(EXTRA_END_TIME, format(endCal))
                    putExtra(EXTRA_BEFORE, before)
                }
                val pi = PendingIntent.getBroadcast(context, 8888, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                setExact(manager, System.currentTimeMillis() + delaySeconds * 1000L, pi)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        private fun format(c: Calendar): String =
                String.format("%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))

        private suspend fun runSchedule(context: Context) {
            val prefs = context.getPrefer()
            val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

            // 先清掉旧闹钟（改课、改时间、换课表后避免残留）
            for (d in 0..DAYS_AHEAD) {
                for (i in 0 until MAX_INDEX) {
                    manager.cancel(cancelPendingIntent(context, d * 100 + i + REQ_BASE))
                }
            }
            manager.cancel(heartbeatPendingIntent(context))

            if (!prefs.getBoolean(Const.KEY_COURSE_REMIND, false)) {
                prefs.edit().putString(Const.KEY_REMIND_STATUS, "上课提醒已关闭").apply()
                return
            }

            val db = AppDatabase.getDatabase(context)
            val table = db.tableDao().getDefaultTable() ?: return
            val currentWeek = CourseUtils.countWeek(table.startDate, table.sundayFirst)
            if (currentWeek < 0) return
            val times = db.timeDetailDao().getTimeList(table.timeTable)
            if (times.isEmpty()) return

            val before = prefs.getInt(Const.KEY_REMINDER_TIME, 20)
            val now = System.currentTimeMillis()

            var day = CourseUtils.getWeekdayInt()
            var week = currentWeek
            val cal = Calendar.getInstance()
            var scheduledCount = 0
            var lastOffset = -1

            for (d in 0 until DAYS_AHEAD) {
                if (d > 0) {
                    day = if (day >= 7) 1 else day + 1
                    // 跨周：默认周一换周；sundayFirst 时周日换周
                    if (day == 1 && !table.sundayFirst) week++
                    if (day == 7 && table.sundayFirst) week++
                }
                if (week < 1 || week > table.maxWeek) continue

                val type = if (week % 2 == 0) 2 else 1
                val courses = db.courseDao().getCourseByDayOfTableSync(day, week, type, table.id)
                courses.forEachIndexed { index, course ->
                    if (course.startNode < 1 || course.startNode > times.size) return@forEachIndexed
                    val start = times[course.startNode - 1].startTime
                    val parts = start.split(":")
                    if (parts.size < 2) return@forEachIndexed
                    val hour = parts[0].toIntOrNull() ?: return@forEachIndexed
                    val minute = parts[1].toIntOrNull() ?: return@forEachIndexed

                    // 结束时间：按最后一节的 endTime 取
                    val endNode = (course.startNode + course.step - 1).coerceAtMost(times.size)
                    val end = times[endNode - 1].endTime

                    cal.timeInMillis = now
                    cal.add(Calendar.DAY_OF_MONTH, d)
                    cal.set(Calendar.HOUR_OF_DAY, hour)
                    cal.set(Calendar.MINUTE, minute)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    cal.add(Calendar.MINUTE, -before)
                    if (cal.timeInMillis <= now) return@forEachIndexed

                    val req = d * 100 + index + REQ_BASE
                    val intent = Intent(context, CourseRemindReceiver::class.java).apply {
                        action = ACTION_FIRE
                        putExtra(EXTRA_INDEX, req)
                        putExtra(EXTRA_COURSE, course.courseName)
                        putExtra(EXTRA_ROOM, course.room ?: "")
                        putExtra(EXTRA_TIME, start)
                        putExtra(EXTRA_END_TIME, end)
                        putExtra(EXTRA_BEFORE, before)
                    }
                    setExact(manager, cal.timeInMillis,
                            PendingIntent.getBroadcast(context, req, intent,
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                    scheduledCount++
                    if (d > lastOffset) lastOffset = d
                }
            }

            // 心跳：明天 00:10 重排一次，让窗口一直往前滚（哪怕好几天没开 App）
            val heartbeat = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 10)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            setExact(manager, heartbeat.timeInMillis, heartbeatPendingIntent(context))

            // 把结果写进设置页，让用户能一眼确认提醒还在正常工作
            val status = if (scheduledCount == 0) {
                "最近 $DAYS_AHEAD 天没有需要提醒的课"
            } else {
                val end = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, lastOffset) }
                "已排 $scheduledCount 条提醒，覆盖到 ${end.get(Calendar.MONTH) + 1}月${end.get(Calendar.DAY_OF_MONTH)}日"
            }
            prefs.edit().putString(Const.KEY_REMIND_STATUS, status).apply()
        }

        /**
         * 设置精确闹钟。
         * 注意：国产 ROM（实测 ColorOS/Android 17）会把 setExactAndAllowWhileIdle 降级成
         * 带 45 秒~1 小时窗口的非精确闹钟，提醒会迟到；setAlarmClock 才是系统保证精确、
         * 且不受省电/待机限制的类型，所以这里优先用它。
         */
        private fun setExact(manager: AlarmManager, triggerAt: Long, pi: PendingIntent) {
            try {
                if (Build.VERSION.SDK_INT >= 21) {
                    manager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, null), pi)
                    return
                }
                if (Build.VERSION.SDK_INT >= 19) {
                    manager.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    manager.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                try {
                    manager.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } catch (e2: Exception) {
                    e2.printStackTrace()
                }
            }
        }

        private fun cancelPendingIntent(context: Context, requestCode: Int): PendingIntent =
                PendingIntent.getBroadcast(context, requestCode,
                        Intent(context, CourseRemindReceiver::class.java).apply { action = ACTION_FIRE },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        private fun heartbeatPendingIntent(context: Context): PendingIntent =
                PendingIntent.getBroadcast(context, REQ_HEARTBEAT,
                        Intent(context, CourseRemindReceiver::class.java).apply { action = ACTION_SCHEDULE },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        private fun dndRestorePendingIntent(context: Context): PendingIntent =
                PendingIntent.getBroadcast(context, REQ_DND_RESTORE,
                        Intent(context, CourseRemindReceiver::class.java).apply { action = ACTION_RESTORE_DND },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        /** 发提醒：深色大卡片 + 锁屏可见 + 常驻 */
        private fun postNotification(context: Context, index: Int, course: String, room: String,
                                     time: String, endTime: String, before: Int) {
            val endAt = endTimeToMillis(endTime)

            // 「预约免打扰」：真的开勿扰，下课后自动恢复
            // 注意用 Activity 承载而不是广播——ColorOS 上自定义布局里的广播按钮点不动
            val silencePi = PendingIntent.getActivity(context, index + 5000,
                    Intent(context, SilenceActionActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                        putExtra(EXTRA_INDEX, index)
                        putExtra(EXTRA_END_TIME, endAt)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val cancelPi = PendingIntent.getBroadcast(context, index,
                    Intent(context, CourseRemindReceiver::class.java).apply {
                        action = ACTION_CANCEL
                        putExtra(EXTRA_INDEX, index)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val openPi = PendingIntent.getActivity(context, 0,
                    Intent(context, ScheduleActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

            // 第一行：时间段 + 地点（对齐正版「14:55-16:25 3#420 环术设计实验室」）
            val roomText = room.takeUnless { it.isBlank() || it == "未知" } ?: ""
            val title = if (roomText.isEmpty()) {
                if (time.isNotEmpty()) time else "上课提醒"
            } else {
                "$time  $roomText".trim()
            }
            val countdown = if (before <= 0) "马上就上课啦" else "$before 分钟后上课"

            val views = RemoteViews(context.packageName, R.layout.notification_remind).apply {
                setTextViewText(R.id.tv_remind_title, title)
                setTextViewText(R.id.tv_remind_course, course)
                setTextViewText(R.id.tv_remind_countdown, countdown)
                setOnClickPendingIntent(R.id.btn_remind_silence, silencePi)
                setOnClickPendingIntent(R.id.btn_remind_dismiss, cancelPi)
                setOnClickPendingIntent(R.id.tv_remind_course, openPi)
                setOnClickPendingIntent(R.id.tv_remind_title, openPi)
            }

            // 折叠态用紧凑版，展开后才是完整卡片（否则系统会把卡片底部裁掉）
            val compactViews = RemoteViews(context.packageName, R.layout.notification_remind_compact).apply {
                setTextViewText(R.id.tv_compact_countdown, countdown)
                setTextViewText(R.id.tv_compact_detail,
                        ("$time  $course").trim())
                setOnClickPendingIntent(R.id.btn_compact_silence, silencePi)
                setOnClickPendingIntent(R.id.tv_compact_detail, openPi)
                setOnClickPendingIntent(R.id.tv_compact_countdown, openPi)
            }

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.kede)
                    .setCustomContentView(compactViews)
                    .setCustomBigContentView(views)
                    .setContentTitle("$countdown")
                    .setContentText("$time  $course")
                    .setWhen(System.currentTimeMillis())
                    .setShowWhen(false)
                    .setAutoCancel(false)
                    .setOngoing(context.getPrefer().getBoolean(Const.KEY_REMINDER_ON_GOING, true))
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setVibrate(longArrayOf(0, 500, 300, 500))
                    .setContentIntent(openPi)

            // 息屏/锁屏时把屏幕点亮，让提醒出现在锁屏上（正常用手机时不打扰）
            try {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
                val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
                val screenOff = pm == null || !pm.isInteractive
                val locked = km == null || km.isKeyguardLocked
                if (screenOff || locked) {
                    val wakePi = PendingIntent.getActivity(context, 7000 + index,
                            Intent(context, RemindWakeActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                        or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                        or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    builder.setFullScreenIntent(wakePi, true)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                    ?.notify(index, builder.build())
        }

        /** 一键勿扰：真的开启勿扰（不是只跳设置页），并在下课时自动恢复 */
        fun applySilence(context: Context, index: Int, endAt: Long) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
                toast(context, "当前系统不支持一键勿扰")
                return
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (!nm.isNotificationPolicyAccessGranted) {
                // 没授权：跳授权页，授权后需要再点一次
                try {
                    val i = Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(i)
                    toast(context, "请先允许本应用访问勿扰模式，然后再点一次「预约免打扰」")
                } catch (e: Exception) {
                    e.printStackTrace()
                    toast(context, "打不开勿扰权限设置页")
                }
                return
            }
            try {
                // 记住原来的状态，下课后还原
                val prev = nm.currentInterruptionFilter
                context.getPrefer().edit().putInt("dnd_prev_filter", prev).apply()
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
                nm.cancel(index)

                val restoreAt = if (endAt > System.currentTimeMillis()) endAt
                else System.currentTimeMillis() + 45 * 60 * 1000L
                val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                if (manager != null) {
                    setExact(manager, restoreAt, dndRestorePendingIntent(context))
                }
                toast(context, "已开启勿扰，下课后自动恢复")
            } catch (e: Exception) {
                e.printStackTrace()
                toast(context, "开启勿扰失败，请到系统设置里手动打开")
            }
        }

        private fun toast(context: Context, msg: String) {
            try {
                Toast.makeText(context.applicationContext, msg, Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        /** "16:25" → 今天 16:25 的时间戳（已过则取明天，兜底给 45 分钟后） */
        private fun endTimeToMillis(endTime: String): Long {
            val parts = endTime.split(":")
            val cal = Calendar.getInstance()
            if (parts.size >= 2) {
                val h = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                if (h != null && m != null) {
                    cal.set(Calendar.HOUR_OF_DAY, h)
                    cal.set(Calendar.MINUTE, m)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    if (cal.timeInMillis <= System.currentTimeMillis()) {
                        cal.add(Calendar.DAY_OF_MONTH, 1)
                    }
                    return cal.timeInMillis
                }
            }
            cal.add(Calendar.MINUTE, 45)
            return cal.timeInMillis
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SCHEDULE -> {
                // 广播里要查数据库，用 goAsync 保住进程别被回收
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        runSchedule(context)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        try {
                            pending.finish()
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }
            }
            ACTION_FIRE -> {
                val index = intent.getIntExtra(EXTRA_INDEX, 0)
                // 息屏时先把屏幕点亮，提醒才能出现在锁屏上
                wakeScreen(context)
                postNotification(
                        context,
                        index,
                        intent.getStringExtra(EXTRA_COURSE) ?: "课程",
                        intent.getStringExtra(EXTRA_ROOM).takeUnless { it.isNullOrBlank() } ?: "未知",
                        intent.getStringExtra(EXTRA_TIME) ?: "",
                        intent.getStringExtra(EXTRA_END_TIME) ?: "",
                        intent.getIntExtra(EXTRA_BEFORE, 20)
                )
                // 每次提醒后顺延重排，窗口始终覆盖往后 3 天
                schedule(context)
            }
            ACTION_CANCEL -> {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(intent.getIntExtra(EXTRA_INDEX, 0))
            }
            ACTION_SILENCE -> applySilence(context,
                    intent.getIntExtra(EXTRA_INDEX, 0),
                    intent.getLongExtra(EXTRA_END_TIME, 0L))
            ACTION_RESTORE_DND -> restoreDnd(context)
        }
    }

    /** 息屏时点亮屏幕（部分 ROM 会拦截 fullScreenIntent，这里再兜一层） */
    private fun wakeScreen(context: Context) {
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager ?: return
            if (pm.isInteractive) return
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                    android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                            or android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP
                            or android.os.PowerManager.ON_AFTER_RELEASE,
                    "kede:remind")
            wl.acquire(6000)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /** 下课后恢复原来的勿扰状态 */
    private fun restoreDnd(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        try {
            val prev = context.getPrefer().getInt("dnd_prev_filter", NotificationManager.INTERRUPTION_FILTER_ALL)
            nm.setInterruptionFilter(
                    if (prev == NotificationManager.INTERRUPTION_FILTER_UNKNOWN)
                        NotificationManager.INTERRUPTION_FILTER_ALL else prev)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

}
