package com.baishihao.kedebiao.intro

import android.os.Bundle
import androidx.appcompat.widget.AppCompatTextView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.baishihao.kedebiao.R
import com.baishihao.kedebiao.base_view.BaseBlurTitleActivity
import kotlinx.android.synthetic.main.activity_intro_young.*

class IntroYoungActivity : BaseBlurTitleActivity() {
    override val layoutId: Int
        get() = R.layout.activity_intro_young

    override fun onSetupSubButton(tvButton: AppCompatTextView): AppCompatTextView? {
        return null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Glide.with(this)
                .load("https://ws1.sinaimg.cn/large/006tNbRwgy1fxto1a67fej305c05cwen.jpg")
                .error(R.drawable.net_work_error)
                .transition(DrawableTransitionOptions.withCrossFade())
                .into(iv_logo)
    }
}
