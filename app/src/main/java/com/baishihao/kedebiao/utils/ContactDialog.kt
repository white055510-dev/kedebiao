package com.baishihao.kedebiao.utils

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import androidx.appcompat.app.AlertDialog
import com.baishihao.kedebiao.R
import es.dmoral.toasty.Toasty

/**
 * 统一的「联系作者」对话框。
 *
 * 两个邮箱点哪行复制哪个，第三行跳 GitHub Issues。
 * 侧栏「吐个槽」和选学校页的 ⚠️ 共用这一处，改联系方式只改这里。
 */
object ContactDialog {

    const val EMAIL_QQ = "357221851@qq.com"
    const val EMAIL_GMAIL = "white055510@gmail.com"

    fun show(activity: Activity) {
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_contact, null)
        bindCopy(activity, view.findViewById(R.id.row_qq), EMAIL_QQ)
        bindCopy(activity, view.findViewById(R.id.row_gmail), EMAIL_GMAIL)
        view.findViewById<View>(R.id.row_issues).setOnClickListener {
            Utils.openUrl(activity, Const.URL_GITHUB_ISSUES)
        }
        AlertDialog.Builder(activity)
                .setTitle("联系作者")
                .setView(view, 0, 0, 0, 0)
                .setPositiveButton("关闭", null)
                .show()
    }

    /** 整行可点，点击即复制；contentDescription 让读屏软件能念出完整邮箱 */
    private fun bindCopy(activity: Activity, row: View, email: String) {
        row.contentDescription = email
        row.setOnClickListener { copy(activity, email) }
    }

    private fun copy(activity: Activity, email: String) {
        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("邮箱", email))
        Toasty.success(activity, "已复制 $email", Toasty.LENGTH_SHORT).show()
    }
}
