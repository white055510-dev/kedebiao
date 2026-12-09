package com.baishihao.kedebiao.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 开机 / 应用升级后自动重排上课提醒。
 * 系统闹钟在关机或覆盖安装时会被清空，这里补一次。
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED -> CourseRemindReceiver.schedule(context)
        }
    }
}
