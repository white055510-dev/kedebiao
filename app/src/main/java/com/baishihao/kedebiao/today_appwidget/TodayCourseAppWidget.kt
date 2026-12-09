package com.baishihao.kedebiao.today_appwidget

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Context.ALARM_SERVICE
import android.content.Context.NOTIFICATION_SERVICE
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import com.baishihao.kedebiao.AppDatabase
import com.baishihao.kedebiao.R
import com.baishihao.kedebiao.SplashActivity
import com.baishihao.kedebiao.utils.*
import java.util.*


/**
 * Implementation of App Widget functionality.
 */
class TodayCourseAppWidget : AppWidgetProvider() {

    private var calendar = Calendar.getInstance()

    @SuppressLint("NewApi")
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "KEDE_NEXT_DAY") {
            val dataBase = AppDatabase.getDatabase(context)
            val widgetDao = dataBase.appWidgetDao()
            val tableDao = dataBase.tableDao()
            goAsync {
                val table = tableDao.getDefaultTable()
                for (appWidget in widgetDao.getWidgetsByTypes(0, 1)) {
                    AppWidgetUtils.refreshTodayWidget(context, AppWidgetManager.getInstance(context), appWidget.id, table, true)
                }
            }
        }
        if (intent.action == "KEDE_BACK_TIME") {
            val dataBase = AppDatabase.getDatabase(context)
            val widgetDao = dataBase.appWidgetDao()
            val tableDao = dataBase.tableDao()
            goAsync {
                val table = tableDao.getDefaultTable()
                for (appWidget in widgetDao.getWidgetsByTypes(0, 1)) {
                    AppWidgetUtils.refreshTodayWidget(context, AppWidgetManager.getInstance(context), appWidget.id, table)
                }
            }
        }
        if (intent.action == "KEDE_CANCEL_REMINDER") {
            val manager = context.getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.cancel(intent.getIntExtra("index", 0))
        }
        super.onReceive(context, intent)
    }

    @SuppressLint("NewApi")
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val dataBase = AppDatabase.getDatabase(context)
        val widgetDao = dataBase.appWidgetDao()
        val tableDao = dataBase.tableDao()

        goAsync {
            val table = tableDao.getDefaultTable()
            // 上课提醒统一由 CourseRemindReceiver 负责（未来 3 天 + 每天滚动 + 系统精确闹钟），
            // 小部件这里不再自己排闹钟，避免同一节课弹两次通知

            for (appWidget in widgetDao.getWidgetsByTypes(0, 1)) {
                AppWidgetUtils.refreshTodayWidget(context, appWidgetManager, appWidget.id, table)
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val dataBase = AppDatabase.getDatabase(context)
        val widgetDao = dataBase.appWidgetDao()
        goAsync {
            for (id in appWidgetIds) {
                widgetDao.deleteAppWidget(id)
            }
        }
    }
}

