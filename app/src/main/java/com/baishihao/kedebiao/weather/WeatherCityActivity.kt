package com.baishihao.kedebiao.weather

import android.app.Activity
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.viewholder.BaseViewHolder
import com.baishihao.kedebiao.R
import com.baishihao.kedebiao.base_view.BaseTitleActivity
import kotlinx.android.synthetic.main.activity_weather_city.*

/**
 * 手动选择天气城市（不申请定位权限）
 */
class WeatherCityActivity : BaseTitleActivity() {

    override val layoutId: Int
        get() = R.layout.activity_weather_city

    private val data = arrayListOf<WeatherCity>()
    private val adapter = CityAdapter(R.layout.item_weather_city, data)
    private var selectedName: String? = null

    override fun createTitleBar() = super.createTitleBar().apply {
        mainTitle.text = "选择城市"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedName = WeatherRepo.city(this)?.name
        data.addAll(WeatherCities.all)

        rv_weather_city.layoutManager = LinearLayoutManager(this)
        rv_weather_city.adapter = adapter

        adapter.setOnItemClickListener { _, _, position ->
            val city = data.getOrNull(position) ?: return@setOnItemClickListener
            WeatherRepo.setCity(this, city)
            setResult(Activity.RESULT_OK)
            finish()
        }

        et_weather_search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                data.clear()
                data.addAll(WeatherCities.search(s?.toString() ?: ""))
                adapter.notifyDataSetChanged()
            }
        })
    }

    private inner class CityAdapter(layoutResId: Int, list: MutableList<WeatherCity>) :
            BaseQuickAdapter<WeatherCity, BaseViewHolder>(layoutResId, list) {

        override fun convert(helper: BaseViewHolder, item: WeatherCity?) {
            if (item == null) return
            helper.setText(R.id.tv_city_name, item.name)
            if (item.subtitle.isEmpty()) {
                helper.setGone(R.id.tv_city_province, true)
            } else {
                helper.setGone(R.id.tv_city_province, false)
                helper.setText(R.id.tv_city_province, item.subtitle)
            }
            helper.setGone(R.id.tv_city_selected, item.name != selectedName)
        }
    }
}
