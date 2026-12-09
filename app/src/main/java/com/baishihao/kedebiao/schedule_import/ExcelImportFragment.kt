package com.baishihao.kedebiao.schedule_import

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.baishihao.kedebiao.R
import com.baishihao.kedebiao.base_view.BaseFragment
import com.baishihao.kedebiao.utils.Const
import com.baishihao.kedebiao.utils.ViewUtils
import es.dmoral.toasty.Toasty
import kotlinx.android.synthetic.main.fragment_excel_import.*

class ExcelImportFragment : BaseFragment() {

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?,
                              savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_excel_import, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        ViewUtils.resizeStatusBar(context!!, v_status)

        // 内置模板：复制到剪贴板，用户粘贴到记事本另存为 .csv 即可，不依赖失效网盘
        tv_template.setOnClickListener {
            val template = requireContext().assets.open("course_template.csv").use { it.bufferedReader().readText() }
            val clip = android.content.ClipData.newPlainText("课表CSV模板", template)
            (requireContext().getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                    as android.content.ClipboardManager).setPrimaryClip(clip)
            Toasty.success(requireContext(), "模板已复制，粘贴到记事本另存为 .csv 即可", Toasty.LENGTH_LONG).show()
        }

        tv_self.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "text/*"
            }
            try {
                activity?.startActivityForResult(intent, Const.REQUEST_CODE_IMPORT_CSV)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        ib_back.setOnClickListener {
            activity!!.finish()
        }
    }

}
