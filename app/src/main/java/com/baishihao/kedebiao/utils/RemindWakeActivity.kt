package com.baishihao.kedebiao.utils

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.WindowManager

/**
 * 只做一件事：把屏幕点亮、让锁屏浮到最上层，然后立刻退出。
 *
 * 上课提醒通过 fullScreenIntent 拉起它，用户看到的是「点亮的锁屏 + 提醒卡片」，
 * 而不是被强制跳进 App。
 */
class RemindWakeActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                setShowWhenLocked(true)
                setTurnScreenOn(true)
            } else {
                @Suppress("DEPRECATION")
                window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                        or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        // 立刻退出，把画面还给锁屏（提醒本身是那条通知卡片）
        window.decorView.postDelayed({
            try {
                finish()
                overridePendingTransition(0, 0)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, 300)
    }

    override fun onResume() {
        super.onResume()
        // 兜底：任何情况下都不要停留在这里
        window.decorView.postDelayed({
            try {
                if (!isFinishing) finish()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, 1200)
    }
}
