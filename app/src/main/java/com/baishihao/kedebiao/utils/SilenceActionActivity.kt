package com.baishihao.kedebiao.utils

import android.app.Activity
import android.os.Bundle

/**
 * 「预约免打扰」的实际执行者。
 *
 * 为什么不用广播：部分 ROM（实测 ColorOS）在通知的自定义布局里点击按钮时，
 * 广播型 PendingIntent 不被派发；而 PendingIntent.getActivity 由点按直接触发，
 * 一定生效。这里不显示任何界面，执行完立刻退出。
 */
class SilenceActionActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val index = intent.getIntExtra(CourseRemindReceiver.EXTRA_INDEX, 0)
            val endAt = intent.getLongExtra(CourseRemindReceiver.EXTRA_END_TIME, 0L)
            CourseRemindReceiver.applySilence(this, index, endAt)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        finish()
        overridePendingTransition(0, 0)
    }
}
