package com.baishihao.kedebiao.intro

import android.os.Bundle
import androidx.appcompat.widget.AppCompatTextView
import com.baishihao.kedebiao.R
import com.baishihao.kedebiao.base_view.BaseBlurTitleActivity
import com.baishihao.kedebiao.utils.UpdateUtils
import kotlinx.android.synthetic.main.activity_about.*

class AboutActivity : BaseBlurTitleActivity() {
    override val layoutId: Int
        get() = R.layout.activity_about

    override fun onSetupSubButton(tvButton: AppCompatTextView): AppCompatTextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            tv_version.text = "版本号：${UpdateUtils.getVersionName(this)}"
        } catch (e: Exception) {
            e.printStackTrace()
        }

    }
}
