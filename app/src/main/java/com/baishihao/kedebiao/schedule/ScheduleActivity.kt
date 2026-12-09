package com.baishihao.kedebiao.schedule

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.AppCompatImageButton
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.app.ShareCompat
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import androidx.core.view.GravityCompat
import androidx.lifecycle.Observer
import androidx.viewpager.widget.ViewPager
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.gson.Gson
import com.baishihao.kedebiao.R
import com.baishihao.kedebiao.UpdateFragment
import com.baishihao.kedebiao.base_view.BaseActivity
import com.baishihao.kedebiao.bean.TableBean
import com.baishihao.kedebiao.bean.TableSelectBean
import com.baishihao.kedebiao.bean.UpdateInfoBean
import com.baishihao.kedebiao.course_add.AddCourseActivity
import com.baishihao.kedebiao.intro.AboutActivity
import com.baishihao.kedebiao.intro.IntroYoungActivity
import com.baishihao.kedebiao.schedule_manage.ScheduleManageActivity
import com.baishihao.kedebiao.schedule_settings.ScheduleSettingsActivity
import com.baishihao.kedebiao.settings.SettingsActivity
import com.baishihao.kedebiao.utils.*
import com.baishihao.kedebiao.utils.UpdateUtils.getVersionCode
import com.baishihao.kedebiao.weather.WeatherCityActivity
import com.baishihao.kedebiao.weather.WeatherNow
import com.baishihao.kedebiao.weather.WeatherRepo
import es.dmoral.toasty.Toasty
import it.sephiroth.android.library.xtooltip.Tooltip
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import splitties.activities.start
import splitties.dimensions.dip
import splitties.resources.styledDimenPxSize
import splitties.snackbar.action
import splitties.snackbar.longSnack
import java.text.ParseException
import kotlin.math.roundToInt

class ScheduleActivity : BaseActivity() {

    private val viewModel by viewModels<ScheduleViewModel>()
    private var mAdapter: SchedulePagerAdapter? = null
    private var introSkipped = false

    private lateinit var ui: ScheduleActivityUI
    private lateinit var bottomSheetBehavior: BottomSheetBehavior<View>

    private val preLoad by lazy(LazyThreadSafetyMode.NONE) {
        getPrefer().getBoolean(Const.KEY_SCHEDULE_PRE_LOAD, true)
    }

    private var weatherJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (getPrefer().getBoolean(Const.KEY_HIDE_NAV_BAR, false)) {
            window.addFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION)
        }
        ui = ScheduleActivityUI(this)
        setContentView(ui.root)

        val json = getPrefer().getString(Const.KEY_OLD_VERSION_COURSE, "")
        if (!json.isNullOrEmpty()) {
            launch {
                try {
                    viewModel.updateFromOldVer(json)
                    Toasty.success(applicationContext, "升级成功~").show()
                } catch (e: Exception) {
                    Toasty.error(applicationContext, "出现异常>_<\n${e.message}").show()
                }
            }
        }

        bottomSheetBehavior = BottomSheetBehavior.from(ui.bottomSheet)

        ui.content.postDelayed({
            if (!getPrefer().getBoolean(Const.KEY_HAS_INTRO, false)) {
                initIntro()
            }
        }, 500)

        initView()
        initNavView()

        if (!getPrefer().getBoolean(Const.KEY_HAS_COUNT, false)) {
            MyRetrofitUtils.instance.addCount(applicationContext)
        }

        if (getPrefer().getBoolean(Const.KEY_CHECK_UPDATE, true)) {
            MyRetrofitUtils.instance.getService().getUpdateInfo().enqueue(object : Callback<ResponseBody> {
                override fun onFailure(call: Call<ResponseBody>?, t: Throwable?) {}

                override fun onResponse(call: Call<ResponseBody>?, response: Response<ResponseBody>?) {
                    if (response!!.body() != null) {
                        val gson = Gson()
                        try {
                            val updateInfo = gson.fromJson<UpdateInfoBean>(response.body()!!.string(), UpdateInfoBean::class.java)
                            if (updateInfo.id > getVersionCode(this@ScheduleActivity.applicationContext)) {
                                UpdateFragment.newInstance(updateInfo).show(supportFragmentManager, "updateDialog")
                            }
                        } catch (e: Exception) {

                        }
                    }
                }
            })
        }

        viewModel.initTableSelectList().observe(this, Observer {
            if (it == null) return@Observer
            viewModel.tableSelectList.clear()
            viewModel.tableSelectList.addAll(it)
            if (ui.rvTableName.adapter == null) {
                initTableMenu(viewModel.tableSelectList)
            } else {
                ui.rvTableName.adapter?.notifyDataSetChanged()
            }
        })

        initBottomSheetAction()
    }

    private fun initTheme() {
        if (viewModel.table.background != "") {
            val x = (ViewUtils.getRealSize(this).x * 0.5).toInt()
            val y = (ViewUtils.getRealSize(this).y * 0.5).toInt()
            Glide.with(this)
                    .load(viewModel.table.background)
                    .override(x, y)
                    .transition(DrawableTransitionOptions.withCrossFade())
                    .listener(object : RequestListener<Drawable> {
                        override fun onLoadFailed(e: GlideException?, model: Any?, target: Target<Drawable>?, isFirstResource: Boolean): Boolean {
                            Toasty.error(this@ScheduleActivity, "无法检索背景图片，可能是它为某个应用私有所致，可以尝试在文件管理器中将它移动到其他位置，或是选择其它图片", Toasty.LENGTH_LONG).show()
                            return false
                        }

                        override fun onResourceReady(resource: Drawable?, model: Any?, target: Target<Drawable>?, dataSource: DataSource?, isFirstResource: Boolean): Boolean {
                            return false
                        }
                    })
                    .error(R.drawable.main_background_2020_1)
                    .into(ui.bg)
            Glide.with(this)
                    .load(viewModel.table.background)
                    .override((x * 0.8).toInt(), (y * 0.8).toInt())
                    .transition(DrawableTransitionOptions.withCrossFade())
                    .error(R.drawable.main_background_2020_1)
                    .into(ui.navViewStart.getHeaderView(0).findViewById(R.id.iv_header))
        } else {
            val x = (ViewUtils.getRealSize(this).x * 0.5).toInt()
            val y = (ViewUtils.getRealSize(this).y * 0.5).toInt()
            Glide.with(this)
                    .load(R.drawable.main_background_2020_1)
                    .override(x, y)
                    .transition(DrawableTransitionOptions.withCrossFade())
                    .into(ui.bg)
            Glide.with(this)
                    .load(R.drawable.main_background_2020_1)
                    .override((x * 0.8).toInt(), (y * 0.8).toInt())
                    .transition(DrawableTransitionOptions.withCrossFade())
                    .into(ui.navViewStart.getHeaderView(0).findViewById(R.id.iv_header))
        }

        for (i in 0 until ui.content.childCount) {
            val view = ui.content.getChildAt(i)
            when (view) {
                is AppCompatTextView -> view.setTextColor(viewModel.table.textColor)
                is AppCompatImageButton -> view.setColorFilter(viewModel.table.textColor)
            }
        }

        // 天气容器不是直接子 View，单独跟着换算一遍颜色
        applyWeatherColor()

        if (ViewUtils.judgeColorIsLight(viewModel.table.textColor)) {
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR)
            }
        }

        // 旧默认行高 56dp 太挤（时间轴的数字和上下课时间挤在一起），一次性抬到 64dp
        if (!getPrefer().getBoolean("bumped_item_height_to64", false)) {
            getPrefer().edit().putBoolean("bumped_item_height_to64", true).apply()
            if (viewModel.table.itemHeight == 56) {
                viewModel.table.itemHeight = 64
                launch {
                    try {
                        viewModel.saveTable()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
        viewModel.itemHeight = dip(viewModel.table.itemHeight)
    }

    private fun initTableMenu(data: MutableList<TableSelectBean>) {
        val appWidgetManager = AppWidgetManager.getInstance(applicationContext)
        val adapter = TableNameAdapter(R.layout.item_table_select_main, data)
        adapter.addChildClickViewIds(R.id.menu_setting)
        adapter.setOnItemChildClickListener { _, view, _ ->
            when (view.id) {
                R.id.menu_setting -> {
                    startActivityForResult(Intent(this,
                            ScheduleSettingsActivity::class.java).apply {
                        putExtra("tableData", viewModel.table)
                    }, Const.REQUEST_CODE_SCHEDULE_SETTING)
                }
            }
        }
        adapter.setOnItemClickListener { _, _, position ->
            if (position < data.size) {
                if (data[position].id != viewModel.table.id) {
                    launch {
                        viewModel.changeDefaultTable(data[position].id)
                        initView()
                        val list = viewModel.getScheduleWidgetIds()
                        val table = viewModel.getDefaultTable()
                        list.forEach {
                            when (it.detailType) {
                                1 -> AppWidgetUtils.refreshTodayWidget(applicationContext, appWidgetManager, it.id, table)
                            }
                        }
                    }
                }
            }
        }
        ui.rvTableName.adapter = adapter
    }

    private fun initBottomSheetAction() {
        bottomSheetBehavior.addBottomSheetCallback(object : BottomSheetBehavior.BottomSheetCallback() {
            override fun onSlide(bottomSheet: View, slideOffset: Float) {

            }

            override fun onStateChanged(bottomSheet: View, newState: Int) {
                if (newState == BottomSheetBehavior.STATE_EXPANDED) {
                    ui.weekScrollView.smoothScrollTo(if (viewModel.selectedWeek > 4) (viewModel.selectedWeek - 4) * dip(56) else 0, 0)
                    if (ui.weekToggleGroup.checkedButtonId != viewModel.selectedWeek) {
                        ui.weekToggleGroup.check(viewModel.selectedWeek)
                    }
                }
            }
        })
        ui.createScheduleBtn.setOnClickListener {
            val dialog = MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.setting_schedule_name)
                    .setView(R.layout.dialog_edit_text)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.sure, null)
                    .create()
            dialog.show()
            val inputLayout = dialog.findViewById<TextInputLayout>(R.id.text_input_layout)
            val editText = dialog.findViewById<TextInputEditText>(R.id.edit_text)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val value = editText?.text
                if (value.isNullOrBlank()) {
                    inputLayout?.error = "名称不能为空哦>_<"
                } else {
                    launch {
                        try {
                            viewModel.addBlankTable(editText.text.toString())
                            Toasty.success(this@ScheduleActivity, "新建成功~").show()
                        } catch (e: Exception) {
                            Toasty.error(this@ScheduleActivity, "操作失败>_<").show()
                        }
                        dialog.dismiss()
                    }
                }
            }
            bottomSheetBehavior.state = BottomSheetBehavior.STATE_HIDDEN
        }
        ui.manageScheduleBtn.setOnClickListener {
            startActivityForResult(
                    Intent(this, ScheduleManageActivity::class.java), Const.REQUEST_CODE_SCHEDULE_SETTING)
        }
        ui.changeWeekBtn.setOnClickListener {
            startActivityForResult(Intent(this,
                    ScheduleSettingsActivity::class.java).apply {
                putExtra("tableData", viewModel.table)
                putExtra("settingItem", "当前周")
            }, Const.REQUEST_CODE_SCHEDULE_SETTING)
        }
        ui.timeBtn.setOnClickListener {
            startActivityForResult(Intent(this,
                    ScheduleSettingsActivity::class.java).apply {
                putExtra("tableData", viewModel.table)
                putExtra("settingItem", "上课时间")
            }, Const.REQUEST_CODE_SCHEDULE_SETTING)
        }
        ui.changeBgBtn.setOnClickListener {
            startActivityForResult(Intent(this,
                    ScheduleSettingsActivity::class.java).apply {
                putExtra("tableData", viewModel.table)
                putExtra("settingItem", "课程表背景")
            }, Const.REQUEST_CODE_SCHEDULE_SETTING)
        }
        ui.courseBtn.setOnClickListener {
            start<ScheduleManageActivity> {
                putExtra("selectedTable", TableSelectBean(
                        id = viewModel.table.id,
                        background = viewModel.table.background,
                        tableName = viewModel.table.tableName,
                        maxWeek = viewModel.table.maxWeek,
                        nodes = viewModel.table.nodes,
                        type = viewModel.table.type
                ))
            }
        }
        ui.qaBtn.setOnClickListener {
            Utils.openUrl(this, "https://support.qq.com/embed/97617/faqs-more")
        }
    }

    private fun initIntro() {
        val builder = Tooltip.Builder(this@ScheduleActivity)
                .overlay(true)
                .maxWidth(dip(280))
                .customView(R.layout.my_tooltip, R.id.tv_tip)
        val navTooltip = builder
                .text("点这里打开左栏")
                .anchor(ui.navBtn)
                .create()
        val jumpTooltip = builder
                .text("点这里快速回到当前周")
                .anchor(ui.weekDayView)
                .create()
        val addBtnTooltip = builder
                .text("点这里手动添加课程")
                .anchor(ui.addBtn)
                .create()
        val importTooltip = builder
                .text("点这里导入课表")
                .anchor(ui.importBtn)
                .create()
        val shareTooltip = builder
                .text("点这里导出、分享课表")
                .anchor(ui.shareBtn)
                .create()
        val moreTooltip = builder
                .text("点这里查看更多设置")
                .anchor(ui.moreBtn)
                .create()

        // 任意一步都可以点「跳过」，直接结束整段新手教程
        // 注意：contentView 要等 show 之后才初始化，所以放在 doOnShown 里
        listOf(navTooltip, jumpTooltip, addBtnTooltip, importTooltip, shareTooltip, moreTooltip).forEach { tooltip ->
            tooltip.doOnShown { shown ->
                shown.contentView?.findViewById<TextView>(R.id.btn_skip)?.setOnClickListener {
                    introSkipped = true
                    getPrefer().edit {
                        putBoolean(Const.KEY_HAS_INTRO, true)
                    }
                    shown.hide()
                }
            }
        }

        navTooltip.doOnHidden {
            if (introSkipped) return@doOnHidden
            jumpTooltip.doOnHidden {
                if (introSkipped) return@doOnHidden
                addBtnTooltip.doOnHidden {
                    if (introSkipped) return@doOnHidden
                    importTooltip.doOnHidden {
                        if (introSkipped) return@doOnHidden
                        shareTooltip.doOnHidden {
                            if (introSkipped) return@doOnHidden
                            moreTooltip.doOnHidden {
                                if (introSkipped) return@doOnHidden
                                getPrefer().edit {
                                    putBoolean(Const.KEY_HAS_INTRO, true)
                                }
                                showBottomSheetDialog()
                            }.show(ui.content, Tooltip.Gravity.LEFT)
                            moreTooltip.contentView?.findViewById<TextView>(R.id.btn_next)?.apply {
                                text = "完成教程"
                                setOnClickListener {
                                    moreTooltip.hide()
                                }
                            }
                        }.show(ui.content, Tooltip.Gravity.LEFT)
                        shareTooltip.contentView?.findViewById<TextView>(R.id.btn_next)?.setOnClickListener {
                            shareTooltip.hide()
                        }
                    }.show(ui.content, Tooltip.Gravity.LEFT)
                    importTooltip.contentView?.findViewById<TextView>(R.id.btn_next)?.setOnClickListener {
                        importTooltip.hide()
                    }
                }.show(ui.content, Tooltip.Gravity.BOTTOM)
                addBtnTooltip.contentView?.findViewById<TextView>(R.id.btn_next)?.setOnClickListener {
                    addBtnTooltip.hide()
                }
            }.show(ui.content, Tooltip.Gravity.BOTTOM)
            jumpTooltip.contentView?.findViewById<TextView>(R.id.btn_next)?.setOnClickListener {
                jumpTooltip.hide()
            }
        }.show(ui.content, Tooltip.Gravity.RIGHT)
        navTooltip.contentView?.findViewById<TextView>(R.id.btn_next)?.setOnClickListener {
            navTooltip.hide()
        }
    }

    override fun onStart() {
        super.onStart()
        ui.dateView.text = CourseUtils.getTodayDate()
        // 回到课表页就重排一次提醒：改课、换课表、改上课时间后立刻生效
        com.baishihao.kedebiao.utils.CourseRemindReceiver.schedule(this)
    }

    private fun initNavView() {
        ui.navViewStart.setNavigationItemSelectedListener {
            when (it.itemId) {
                R.id.nav_setting -> {
                    ui.drawerLayout.closeDrawer(GravityCompat.START)
                    ui.drawerLayout.postDelayed({
                        startActivityForResult(Intent(this, SettingsActivity::class.java), Const.REQUEST_CODE_SCHEDULE_SETTING)
                    }, 360)
                    return@setNavigationItemSelectedListener true
                }
                R.id.nav_course -> {
                    ui.drawerLayout.closeDrawer(GravityCompat.START)
                    ui.drawerLayout.postDelayed({
                        start<ScheduleManageActivity> {
                            putExtra("selectedTable", TableSelectBean(
                                    id = viewModel.table.id,
                                    background = viewModel.table.background,
                                    tableName = viewModel.table.tableName,
                                    maxWeek = viewModel.table.maxWeek,
                                    nodes = viewModel.table.nodes,
                                    type = viewModel.table.type
                            ))
                        }
                    }, 360)
                    return@setNavigationItemSelectedListener true
                }
                R.id.nav_feedback -> {
                    ui.drawerLayout.closeDrawer(GravityCompat.START)
                    ui.drawerLayout.postDelayed({
                        val email = "357221851@qq.com"
                        androidx.appcompat.app.AlertDialog.Builder(this)
                                .setTitle("联系作者")
                                .setMessage("邮箱：$email\n\nGitHub Issues：\n${Const.URL_GITHUB_ISSUES}\n\n使用问题、教务系统适配建议，推荐提到 Issues，方便其他人一起看、一起解决。")
                                .setPositiveButton("复制邮箱") { _, _ ->
                                    val clip = android.content.ClipData.newPlainText("联系邮箱", email)
                                    (getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                            as android.content.ClipboardManager).setPrimaryClip(clip)
                                    Toasty.success(this, "邮箱已复制", Toasty.LENGTH_SHORT).show()
                                }
                                .setNeutralButton("打开 Issues") { _, _ ->
                                    com.baishihao.kedebiao.utils.Utils.openUrl(this, Const.URL_GITHUB_ISSUES)
                                }
                                .setNegativeButton("关闭", null)
                                .show()
                    }, 360)
                    return@setNavigationItemSelectedListener true
                }
                R.id.nav_about -> {
                    ui.drawerLayout.closeDrawer(GravityCompat.START)
                    ui.drawerLayout.postDelayed({
                        start<AboutActivity>()
                    }, 360)
                    return@setNavigationItemSelectedListener true
                }
                R.id.nav_young -> {
                    ui.drawerLayout.closeDrawer(GravityCompat.START)
                    ui.drawerLayout.postDelayed({
                        start<IntroYoungActivity>()
                    }, 360)
                    return@setNavigationItemSelectedListener true
                }
                else -> {
                    Toasty.info(this.applicationContext, "敬请期待").show()
                    return@setNavigationItemSelectedListener true
                }
            }
        }
    }

    /**
     * 天气：有缓存先显示，超过 30 分钟再后台悄悄拉一次；没选城市就显示一个淡淡的“天气”入口
     */
    private fun refreshWeather() {
        val city = WeatherRepo.city(this)
        if (city == null) {
            ui.weatherIcon.setImageResource(R.drawable.ic_weather_cloud)
            ui.weatherTempView.text = "天气"
            ui.weatherRangeView.visibility = View.GONE
            applyWeatherColor(true)
            return
        }
        val cached = WeatherRepo.cached(this, city)
        if (cached != null) bindWeather(cached)
        if (cached != null && WeatherRepo.isFresh(cached)) return
        if (weatherJob?.isActive == true) return
        weatherJob = launch {
            val now = WeatherRepo.refresh(applicationContext, city) ?: return@launch
            bindWeather(now)
        }
    }

    private fun bindWeather(now: WeatherNow) {
        ui.weatherIcon.setImageResource(now.iconRes)
        ui.weatherTempView.text = "${now.temp}°"
        ui.weatherRangeView.visibility = View.VISIBLE
        ui.weatherRangeView.text = "${now.min}°~${now.max}°"
        applyWeatherColor()
    }

    private fun applyWeatherColor(dim: Boolean = ui.weatherRangeView.visibility != View.VISIBLE) {
        val color = viewModel.table.textColor
        val rawAlpha = (color ushr 24) and 0xff
        val a = if (rawAlpha == 0) 0xff else rawAlpha
        if (dim) {
            ui.weatherIcon.setColorFilter(ColorUtils.setAlphaComponent(color, (a * 0.5).toInt()))
            ui.weatherTempView.setTextColor(ColorUtils.setAlphaComponent(color, (a * 0.6).toInt()))
        } else {
            ui.weatherIcon.setColorFilter(color)
            ui.weatherTempView.setTextColor(color)
        }
        ui.weatherRangeView.setTextColor(ColorUtils.setAlphaComponent(color, (a * 0.62).toInt()))
    }

    private fun showWeatherDetail() {
        val city = WeatherRepo.city(this) ?: return
        val now = WeatherRepo.cached(this, city)
        val msg = if (now == null) {
            "天气还在获取中，稍等一下~"
        } else {
            "${now.desc}\n现在 ${now.temp}°　今日 ${now.min}° ~ ${now.max}°"
        }
        MaterialAlertDialogBuilder(this)
                .setTitle(city.name)
                .setMessage(msg)
                .setPositiveButton("更换城市") { _, _ -> openWeatherCityPicker() }
                .setNegativeButton("关闭", null)
                .show()
    }

    private fun openWeatherCityPicker() {
        startActivityForResult(Intent(this, WeatherCityActivity::class.java), Const.REQUEST_CODE_WEATHER_CITY)
    }

    private fun initViewPage(maxWeek: Int, table: TableBean) {
        if (mAdapter == null) {
            mAdapter = SchedulePagerAdapter(maxWeek, preLoad, supportFragmentManager)
            ui.viewPager.adapter = mAdapter
            ui.viewPager.offscreenPageLimit = 1
        }
        mAdapter!!.maxWeek = maxWeek
        mAdapter!!.notifyDataSetChanged()
        if (CourseUtils.countWeek(table.startDate, table.sundayFirst) > 0) {
            ui.viewPager.currentItem = CourseUtils.countWeek(table.startDate, table.sundayFirst) - 1
        } else {
            ui.viewPager.currentItem = 0
        }
    }

    private fun initEvent() {
        ui.weatherGroup.setOnClickListener {
            val city = WeatherRepo.city(this)
            if (city == null) {
                openWeatherCityPicker()
            } else {
                showWeatherDetail()
            }
        }

        refreshWeather()

        ui.addBtn.setOnClickListener {
            start<AddCourseActivity> {
                putExtra("tableId", viewModel.table.id)
                putExtra("maxWeek", viewModel.table.maxWeek)
                putExtra("nodes", viewModel.table.nodes)
                putExtra("id", -1)
            }
        }

        ui.moreBtn.setOnClickListener {
            showBottomSheetDialog()
            //ui.drawerLayout.openDrawer(Gravity.END)
        }

        ui.bottomSheet.setOnClickListener {
            bottomSheetBehavior.state = BottomSheetBehavior.STATE_HIDDEN
        }

        ui.weekToggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                ui.viewPager.currentItem = checkedId - 1
            }
        }

        ui.navBtn.setOnClickListener { ui.drawerLayout.openDrawer(GravityCompat.START) }

        ui.shareBtn.setOnClickListener {
            ExportSettingsFragment().show(supportFragmentManager, null)
        }

        ui.importBtn.setOnClickListener {
            ImportChooseFragment().show(supportFragmentManager, "importDialog")
        }

        ui.weekDayView.setOnClickListener {
            ui.weekDayView.text = CourseUtils.getWeekday()
            if (viewModel.currentWeek > 0) {
                ui.viewPager.currentItem = viewModel.currentWeek - 1
            } else {
                ui.viewPager.currentItem = 0
            }
        }

        ui.viewPager.addOnPageChangeListener(object : ViewPager.OnPageChangeListener {

            override fun onPageSelected(position: Int) {
                viewModel.selectedWeek = position + 1
                try {
                    if (viewModel.currentWeek > 0) {
                        if (viewModel.selectedWeek == viewModel.currentWeek) {
                            ui.weekView.text = "第${viewModel.selectedWeek}周"
                            ui.weekDayView.text = CourseUtils.getWeekday()
                        } else {
                            ui.weekView.text = "第${viewModel.selectedWeek}周"
                            ui.weekDayView.text = "非本周"
                        }
                    } else {
                        ui.weekView.text = "第${viewModel.selectedWeek}周"
                        ui.weekDayView.text = "还没有开学哦"
                    }
                } catch (e: ParseException) {
                    e.printStackTrace()
                }
            }

            override fun onPageScrolled(a: Int, b: Float, c: Int) {

            }

            override fun onPageScrollStateChanged(state: Int) {

            }
        })

    }

    private fun showBottomSheetDialog() {
        bottomSheetBehavior.state = BottomSheetBehavior.STATE_EXPANDED

    }

    private fun initView() {
        launch {
            viewModel.table = viewModel.getDefaultTable()
            viewModel.currentWeek = CourseUtils.countWeek(viewModel.table.startDate, viewModel.table.sundayFirst)
            viewModel.selectedWeek = viewModel.currentWeek
            if (viewModel.currentWeek > 0) {
                if (viewModel.currentWeek <= viewModel.table.maxWeek) {
                    ui.weekView.text = "第${viewModel.currentWeek}周"
                } else {
                    ui.weekView.text = "当前周已超出设定范围"
                    MaterialAlertDialogBuilder(this@ScheduleActivity)
                            .setTitle("提示")
                            .setMessage("发现当前周已超出设定的周数范围，是否去设置修改「当前周」或「开学日期」？")
                            .setPositiveButton("打开设置") { _, _ ->
                                startActivityForResult(Intent(this@ScheduleActivity,
                                        ScheduleSettingsActivity::class.java).apply {
                                    putExtra("tableData", viewModel.table)
                                }, Const.REQUEST_CODE_SCHEDULE_SETTING)
                            }
                            .setNegativeButton(R.string.cancel, null)
                            .show()
                }
            } else {
                ui.weekView.text = "还没有开学哦"
            }

            ui.weekToggleGroup.removeAllViews()
            ui.weekToggleGroup.clearChecked()
            for (i in 1..viewModel.table.maxWeek) {
                ui.weekToggleGroup.addView(ui.createOutlineButton().apply {
                    id = i
                    text = i.toString()
                    textSize = 12f
                }, dip(48), dip(48))
            }

            launch {
                delay(1000)
                if (ui.weekToggleGroup.checkedButtonId != viewModel.selectedWeek) {
                    ui.weekToggleGroup.check(viewModel.selectedWeek)
                }
                ui.weekScrollView.smoothScrollTo(if (viewModel.selectedWeek > 4) (viewModel.selectedWeek - 4) * dip(56) else 0, 0)
            }

            ui.weekDayView.text = CourseUtils.getWeekday()

            initTheme()

            viewModel.timeList = viewModel.getTimeList(viewModel.table.timeTable)

            viewModel.alphaInt = (255 * (viewModel.table.itemAlpha.toFloat() / 100)).roundToInt()

            initViewPage(viewModel.table.maxWeek, viewModel.table)

            initEvent()

            for (i in 1..7) {
                viewModel.getRawCourseByDay(i, viewModel.table.id).observe(this@ScheduleActivity, Observer { list ->
                    if (list == null) return@Observer
                    if (list.isNotEmpty() && list[0].tableId != viewModel.table.id) return@Observer
                    viewModel.allCourseList[i - 1].value = list
                })
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (resultCode != RESULT_OK) {
            when (requestCode) {
                Const.REQUEST_CODE_EXPORT -> {
                    ui.content.longSnack("导出是否遇到了问题？") {
                        action("查看教程") {
                            Utils.openUrl(this@ScheduleActivity, "https://support.qq.com/embed/phone/97617/faqs/59883")
                        }
                    }
                }
            }
            super.onActivityResult(requestCode, resultCode, data)
            return
        }
        when (requestCode) {
            Const.REQUEST_CODE_SCHEDULE_SETTING -> initView()
            Const.REQUEST_CODE_WEATHER_CITY -> refreshWeather()
            Const.REQUEST_CODE_IMPORT -> {
                showBottomSheetDialog()
                //ui.drawerLayout.openDrawer(Gravity.END)
                MaterialAlertDialogBuilder(this)
                        .setTitle("温馨提示")
                        .setView(AppCompatTextView(this).apply {
                            text = ViewUtils.getHtmlSpannedString("记得<b><font color='#fa6278'>仔细检查</font></b>有没有少课、课程信息对不对哦，不要到时候<b><font color='#fa6278'>一不小心就翘课</font></b>啦<br>解析算法不是100%可靠的哦<br>但会朝这个方向努力")
                            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                            val space = styledDimenPxSize(R.attr.dialogPreferredPadding)
                            setPadding(space, dip(8), space, 0)
                        })
                        .setCancelable(false)
                        .setPositiveButton("我知道啦", null)
                        .show()
            }
            Const.REQUEST_CODE_EXPORT -> {
                val uri = data?.data
                launch {
                    try {
                        viewModel.exportData(uri)
                        showShareDialog("分享课程文件", uri!!)
                    } catch (e: Exception) {
                        Toasty.error(this@ScheduleActivity, "导出失败>_<${e.message}")
                    }
                }
            }
            Const.REQUEST_CODE_EXPORT_ICS -> {
                val uri = data?.data
                launch {
                    try {
                        viewModel.exportICS(uri)
                        showShareDialog("分享日历文件", uri!!)
                    } catch (e: Exception) {
                        Toasty.error(this@ScheduleActivity, "导出失败>_<${e.message}")
                    }
                }
            }
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    private fun showShareDialog(title: String, uri: Uri) {
        MaterialAlertDialogBuilder(this)
                .setTitle("分享")
                .setMessage("成功导出至你指定的路径啦，是否还要分享出去呢？")
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton("分享") { _, _ ->
                    val shareIntent = ShareCompat.IntentBuilder.from(this)
                            .setChooserTitle(title)
                            .setStream(uri)
                            .setType("*/*")
                            .createChooserIntent()
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(shareIntent)
                }
                .setCancelable(false)
                .show()
    }

    override fun onBackPressed() {
        when {
            ui.drawerLayout.isDrawerOpen(GravityCompat.START) -> ui.drawerLayout.closeDrawer(GravityCompat.START)
            ui.drawerLayout.isDrawerOpen(GravityCompat.END) -> ui.drawerLayout.closeDrawer(GravityCompat.END)
            bottomSheetBehavior.state == BottomSheetBehavior.STATE_EXPANDED -> bottomSheetBehavior.state = BottomSheetBehavior.STATE_HIDDEN
            else -> super.onBackPressed()
        }
    }

    override fun onDestroy() {
        ui.viewPager.clearOnPageChangeListeners()
        ui.weekToggleGroup.clearOnButtonCheckedListeners()
        AppWidgetUtils.updateWidget(applicationContext)
        super.onDestroy()
    }

}