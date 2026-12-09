package com.baishihao.kedebiao.settings

import com.chad.library.adapter.base.BaseProviderMultiAdapter
import com.baishihao.kedebiao.settings.items.BaseSettingItem
import com.baishihao.kedebiao.settings.provider.*

class SettingItemAdapter : BaseProviderMultiAdapter<BaseSettingItem>() {

    init {
        addItemProvider(CategoryItemProvider())
        addItemProvider(HorizontalItemProvider())
        addItemProvider(SeekBarItemProvider())
        addItemProvider(SwitchItemProvider())
        addItemProvider(VerticalItemProvider())
    }

    override fun getItemType(data: List<BaseSettingItem>, position: Int): Int {
        return data[position].getType()
    }

}