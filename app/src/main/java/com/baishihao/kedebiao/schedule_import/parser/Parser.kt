package com.baishihao.kedebiao.schedule_import.parser

import android.content.Context
import com.baishihao.kedebiao.bean.CourseBaseBean
import com.baishihao.kedebiao.bean.CourseDetailBean
import com.baishihao.kedebiao.schedule_import.Common
import com.baishihao.kedebiao.schedule_import.bean.Course
import com.baishihao.kedebiao.utils.ViewUtils

abstract class Parser(val source: String) {

    private val _baseList: ArrayList<CourseBaseBean> = arrayListOf()
    private val _detailList: ArrayList<CourseDetailBean> = arrayListOf()

    abstract fun generateCourseList(): List<Course>

    /**
     * 定位课表格：优先按传统的固定 id（Table1 / table1）查找，
     * 找不到时退而按"课表特征"扫描页面里所有的 table，取最像课表的一个。
     * 兼容南阳师范等二次开发、表格 id 不叫 Table1 的正方页面。
     */
    protected fun findCourseTable(doc: org.jsoup.nodes.Document): org.jsoup.nodes.Element? {
        // 1. 传统 id 精确匹配（保留原行为）
        doc.getElementById("Table1")?.let { return it }
        doc.getElementById("table1")?.let { return it }

        // 2. 特征扫描：星期表头 + 节次 + 足够多的行列
        val weekWords = listOf("星期一", "星期二", "星期三", "星期四", "星期五",
                "周一", "周二", "周三", "周四", "周五")
        val nodePattern = Regex("""\d+\s*[-~至]\s*\d+\s*节|第\s*\d+\s*节|\(\d+节\)|（\d+节）""")
        var best: org.jsoup.nodes.Element? = null
        var bestScore = 0
        for (table in doc.getElementsByTag("table")) {
            val text = table.text()
            var score = 0
            weekWords.forEach { if (text.contains(it)) score += 2 }
            if (nodePattern.containsMatchIn(text)) score += 3
            val rowCount = table.getElementsByTag("tr").size
            if (rowCount >= 5) score += 2
            if (rowCount >= 10) score += 2
            if (table.getElementsByTag("td").size >= 20) score += 2
            if (score > bestScore) {
                bestScore = score
                best = table
            }
        }
        return if (bestScore >= 6) best else null
    }

    private fun convertCourse(context: Context, tableId: Int) {
        generateCourseList().forEach { course ->
            var id = Common.findExistedCourseId(_baseList, course.name)
            if (id == -1) {
                id = _baseList.size
                _baseList.add(
                        CourseBaseBean(
                                id = id, courseName = course.name,
                                color = "#${Integer.toHexString(ViewUtils.getCustomizedColor(context, id % 9))}",
                                tableId = tableId
                        )
                )
            }
            var step = course.endNode - course.startNode + 1
            if (step < 1) step = 1
            _detailList.add(CourseDetailBean(
                    id = id, room = course.room,
                    teacher = course.teacher,
                    day = if (course.day < 1) 1 else course.day,
                    step = step,
                    startWeek = if (course.startWeek < 1) 1 else course.startWeek,
                    endWeek = if (course.endWeek < 1) 1 else course.endWeek,
                    type = course.type,
                    startNode = if (course.startNode < 1) 1 else course.startNode,
                    tableId = tableId
            ))
        }
    }

    suspend fun saveCourse(context: Context, tableId: Int, block: suspend (baseList: List<CourseBaseBean>,
                                                                           detailList: List<CourseDetailBean>) -> Unit): Int {
        convertCourse(context, tableId)
        if (_baseList.isEmpty()) throw Exception("导入数据为空>_<请确保选择正确的教务类型\n以及到达显示课程的页面")
        block(_baseList, _detailList)
        return _baseList.size
    }

}