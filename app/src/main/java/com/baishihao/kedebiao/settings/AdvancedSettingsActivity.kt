package com.baishihao.kedebiao.settings

import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.InputType
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.AppCompatCheckBox
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.edit
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.baishihao.kedebiao.AppDatabase
import com.baishihao.kedebiao.R
import com.baishihao.kedebiao.base_view.BaseListActivity
import com.baishihao.kedebiao.dao.AppWidgetDao
import com.baishihao.kedebiao.settings.items.*
import com.baishihao.kedebiao.utils.AppWidgetUtils
import com.baishihao.kedebiao.utils.Const
import com.baishihao.kedebiao.utils.getPrefer
import com.baishihao.kedebiao.widget.colorpicker.ColorPickerFragment
import splitties.resources.color
import splitties.snackbar.longSnack

class AdvancedSettingsActivity : BaseListActivity(), ColorPickerFragment.ColorPickerDialogListener {

    override fun onColorSelected(dialogId: Int, color: Int) {
        getPrefer().edit {
            putInt(Const.KEY_THEME_COLOR, color)
        }
        mRecyclerView.longSnack("重启App后生效哦~")
    }

    private lateinit var dataBase: AppDatabase
    private lateinit var widgetDao: AppWidgetDao

    private val mAdapter = SettingItemAdapter()

    override fun onSetupSubButton(tvButton: AppCompatTextView): AppCompatTextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        dataBase = AppDatabase.getDatabase(application)
        widgetDao = dataBase.appWidgetDao()

        val items = mutableListOf<BaseSettingItem>()
        onItemsCreated(items)
        mAdapter.data = items
        mRecyclerView.layoutManager = LinearLayoutManager(this)
        mRecyclerView.itemAnimator?.changeDuration = 250
        mRecyclerView.adapter = mAdapter
        mAdapter.addChildClickViewIds(R.id.anko_check_box)
        mAdapter.setOnItemChildClickListener { _, view, position ->
            when (val item = items[position]) {
                is SwitchItem -> onSwitchItemCheckChange(item, view.findViewById<AppCompatCheckBox>(R.id.anko_check_box).isChecked)
            }
        }
        mAdapter.setOnItemClickListener { _, view, position ->
            when (val item = items[position]) {
                is VerticalItem -> onVerticalItemClick(item)
                is SwitchItem -> view.findViewById<AppCompatCheckBox>(R.id.anko_check_box).performClick()
                is SeekBarItem -> onSeekBarItemClick(item, position)
            }
        }
    }

    private fun onItemsCreated(items: MutableList<BaseSettingItem>) {
        val colorStr = getPrefer().getInt(Const.KEY_THEME_COLOR, color(R.color.colorAccent))
                .toString(16)
        items.add(CategoryItem("外观", true))

        items.add(VerticalItem("主题颜色", "调整大部分标签和虚拟键的颜色。\n以下关于虚拟键的设置，只对有虚拟键的手机有效哦，是为了有更好的沉浸效果~\n有实体按键或全面屏手势的手机本身就很棒啦~"))
        items.add(SwitchItem("主界面虚拟键沉浸", getPrefer().getBoolean(Const.KEY_HIDE_NAV_BAR, false)))

        items.add(CategoryItem("上课提醒", false))
        items.add(VerticalItem("功能说明", "开启后会自动把<b><font color='#$colorStr'>未来 3 天</font></b>的课都排成系统闹钟，并每天自动往后顺延，所以<b><font color='#$colorStr'>不需要每天打开 App</font></b>，重启手机也会自动重排。<br>提醒依赖系统的精确闹钟，如果被手机的省电策略清理掉就可能不响。<b><font color='#$colorStr'>建议把下面的「允许后台运行」设置一下。</font></b>", true))
        items.add(SwitchItem("开启上课提醒", getPrefer().getBoolean(Const.KEY_COURSE_REMIND, false)))
        items.add(SwitchItem("提醒通知常驻", getPrefer().getBoolean(Const.KEY_REMINDER_ON_GOING, true)))
        items.add(SeekBarItem("提前几分钟提醒", getPrefer().getInt(Const.KEY_REMINDER_TIME, 20), 0, 90, "分钟"))
        items.add(VerticalItem("测试提醒通知", "点一下 60 秒后走真实闹钟弹一条。卡片里显示的上课时间 = 触发时刻 + 上面设置的提前分钟数，所以「N 分钟后上课」和时间是对得上的。"))
        items.add(VerticalItem("提醒状态", (getPrefer().getString(Const.KEY_REMIND_STATUS, "")
                ?: "").ifBlank { "还没排过" } + "\n点这一行可以立刻重排一次"))
        items.add(VerticalItem("锁屏通知显示", "锁屏上看不到提醒时点这里：进入本应用的通知设置，把「锁屏通知」设为显示、允许横幅和声音。"))
        items.add(VerticalItem("允许后台运行", "提醒靠系统闹钟触发。点这里打开本应用的系统设置，把「自启动 / 后台运行」设为允许，把「省电策略」设为无限制，否则提醒可能被系统清掉。"))
        //items.add(SwitchItem("提醒同时将手机静音", PreferenceUtils.getBooleanFromSP(applicationContext, "silence_reminder", false)))
    }

    private fun onSwitchItemCheckChange(item: SwitchItem, isChecked: Boolean) {
        when (item.title) {
            "主界面虚拟键沉浸" -> {
                getPrefer().edit {
                    putBoolean(Const.KEY_HIDE_NAV_BAR, isChecked)
                }
                mRecyclerView.longSnack("重启App后生效哦~")
                item.checked = isChecked
            }
            "开启上课提醒" -> {
                launch {
                    // 独立提醒不再依赖日视图小部件，可直接开启
                    getPrefer().edit {
                        putBoolean(Const.KEY_COURSE_REMIND, isChecked)
                    }
                    AppWidgetUtils.updateWidget(applicationContext)
                    // 开启后立即安排当天的提醒
                    if (isChecked) {
                        val i = android.content.Intent(applicationContext,
                                com.baishihao.kedebiao.utils.CourseRemindReceiver::class.java)
                        i.action = com.baishihao.kedebiao.utils.CourseRemindReceiver.ACTION_SCHEDULE
                        applicationContext.sendBroadcast(i)
                    }
                    item.checked = isChecked
                }
            }
            "提醒通知常驻" -> {
                getPrefer().edit {
                    putBoolean(Const.KEY_REMINDER_ON_GOING, isChecked)
                }
                item.checked = isChecked
                mRecyclerView.longSnack("对下一次提醒通知生效哦")
            }
            "提醒同时将手机静音" -> {
                val notificationManager = applicationContext.getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && !notificationManager.isNotificationPolicyAccessGranted) {
                    val intent = Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                    startActivity(intent)
                    item.checked = false
                } else {
                    getPrefer().edit {
                        putBoolean(Const.KEY_SILENCE_REMINDER, isChecked)
                    }
                    AppWidgetUtils.updateWidget(applicationContext)
                    item.checked = isChecked
                }
            }
        }
    }

    private var lastVerticalClickAt = 0L

    private fun onVerticalItemClick(item: VerticalItem) {
        // 防连点：1.5 秒内重复点击直接忽略，避免反复排闹钟、反复重排
        val now = System.currentTimeMillis()
        if (now - lastVerticalClickAt < 1500) return
        lastVerticalClickAt = now
        when (item.title) {
            "主题颜色" -> {
                ColorPickerFragment.newBuilder()
                        .setShowAlphaSlider(true)
                        .setColor(getPrefer().getInt(Const.KEY_THEME_COLOR, color(R.color.colorAccent)))
                        .show(this)
            }
            "测试提醒通知" -> {
                com.baishihao.kedebiao.utils.CourseRemindReceiver.testAlarm(applicationContext, 60)
                mRecyclerView.longSnack("60 秒后弹一条，锁屏上看看～")
            }
            "提醒状态" -> {
                val i = Intent(applicationContext,
                        com.baishihao.kedebiao.utils.CourseRemindReceiver::class.java)
                i.action = com.baishihao.kedebiao.utils.CourseRemindReceiver.ACTION_SCHEDULE
                applicationContext.sendBroadcast(i)
                mRecyclerView.longSnack("正在重排，退回再进来就能看到最新状态～")
            }
            "锁屏通知显示" -> {
                try {
                    val i = Intent("android.settings.APP_NOTIFICATION_SETTINGS")
                    i.putExtra("android.provider.extra.APP_PACKAGE", packageName)
                    i.putExtra("app_package", packageName)
                    i.putExtra("app_uid", applicationInfo.uid)
                    startActivity(i)
                } catch (e: Exception) {
                    e.printStackTrace()
                    mRecyclerView.longSnack("打不开通知设置，请手动到系统设置里打开锁屏通知")
                }
            }
            "允许后台运行" -> {
                try {
                    startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.parse("package:$packageName")))
                } catch (e: Exception) {
                    e.printStackTrace()
                    mRecyclerView.longSnack("打不开系统设置，请手动到设置里允许后台运行")
                }
            }
        }
    }

    private fun onSeekBarItemClick(item: SeekBarItem, position: Int) {
        val dialog = MaterialAlertDialogBuilder(this)
                .setTitle(item.title)
                .setView(R.layout.dialog_edit_text)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.sure, null)
                .create()
        dialog.show()
        val inputLayout = dialog.findViewById<TextInputLayout>(R.id.text_input_layout)
        val editText = dialog.findViewById<TextInputEditText>(R.id.edit_text)
        inputLayout?.helperText = "范围 ${item.min} ~ ${item.max}"
        inputLayout?.suffixText = item.unit
        editText?.inputType = InputType.TYPE_CLASS_NUMBER
        val valueStr = item.valueInt.toString()
        editText?.setText(valueStr)
        editText?.setSelection(valueStr.length)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val value = editText?.text
            if (value.isNullOrBlank()) {
                inputLayout?.error = "数值不能为空哦>_<"
                return@setOnClickListener
            }
            val valueInt = try {
                value.toString().toInt()
            } catch (e: Exception) {
                inputLayout?.error = "输入异常>_<"
                return@setOnClickListener
            }
            if (valueInt < item.min || valueInt > item.max) {
                inputLayout?.error = "注意范围 ${item.min} ~ ${item.max}"
                return@setOnClickListener
            }
            when (item.title) {
                "提前几分钟提醒" -> {
                    getPrefer().edit {
                        putInt(Const.KEY_REMINDER_TIME, valueInt)
                    }
                    AppWidgetUtils.updateWidget(applicationContext)
                }
            }
            item.valueInt = valueInt
            mAdapter.notifyItemChanged(position)
            dialog.dismiss()
        }
    }

    override fun onDestroy() {
        AppWidgetUtils.updateWidget(applicationContext)
        super.onDestroy()
    }
}
