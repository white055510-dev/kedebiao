package com.baishihao.kedebiao.schedule_import.parser.qz

import com.baishihao.kedebiao.schedule_import.bean.Course
import com.baishihao.kedebiao.schedule_import.parser.Parser
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

open class QzParser(source: String) : Parser(source) {

    open val tableName = "kbcontent"

    open fun parseCourseName(infoStr: String): String {
        return Jsoup.parse(infoStr.substringBefore("<font").trim()).text()
    }

    open fun convert(day: Int, nodeCount: Int, infoStr: String, courseList: MutableList<Course>) {
        val node = nodeCount * 2 - 1
        val courseHtml = Jsoup.parse(infoStr)
        val courseName = parseCourseName(infoStr)
        val teacher = courseHtml.getElementsByAttributeValue("title", "老师").text().trim()
        val room = courseHtml.getElementsByAttributeValue(
                "title",
                "教室"
        ).text().trim() + courseHtml.getElementsByAttributeValue("title", "分组").text().trim()
        val weekStr = courseHtml.getElementsByAttributeValue("title", "周次(节次)").text().substringBefore("(周)")
        val weekList = weekStr.split(',')
        var startWeek = 0
        var endWeek = 0
        var type = 0
        weekList.forEach {
            if (it.contains('-')) {
                val weeks = it.split('-')
                if (weeks.isNotEmpty()) {
                    startWeek = weeks[0].toInt()
                }
                if (weeks.size > 1) {
                    type = when {
                        weeks[1].contains('单') -> 1
                        weeks[1].contains('双') -> 2
                        else -> 0
                    }
                    endWeek = weeks[1].substringBefore('(').toInt()
                }
            } else {
                startWeek = it.substringBefore('(').toInt()
                endWeek = it.substringBefore('(').toInt()
            }
            courseList.add(
                    Course(
                            name = courseName, room = room,
                            teacher = teacher, day = day,
                            startNode = node, endNode = node + 1,
                            startWeek = startWeek, endWeek = endWeek,
                            type = type
                    )
            )
        }
    }

    override fun generateCourseList(): List<Course> {
        val courseList = arrayListOf<Course>()
        val doc = Jsoup.parse(source)

        // 优先使用旧版强智的 #kbtable；新版/改版页面没有这个 id，
        // 就遍历所有表格，按 kbcontent 的实际位置定位，避免直接空指针。
        val preferred = doc.getElementById("kbtable")
        val tables = if (preferred != null) listOf(preferred) else doc.getElementsByTag("table").toList()
        for (table in tables) {
            parseTable(table, courseList)
            if (courseList.isNotEmpty()) break
        }

        if (courseList.isEmpty()) {
            throw Exception("没有找到课表内容，请确认已打开「我的课表」页面，并等页面完全加载后再点导入")
        }
        return courseList
    }

    private fun parseTable(table: Element, courseList: MutableList<Course>) {
        val trs = table.getElementsByTag("tr")

        var nodeCount = 0
        for (tr in trs) {
            val tds = tr.getElementsByTag("td")
            if (tds.isEmpty()) {
                continue
            }
            nodeCount++

            for ((index, td) in tds.withIndex()) {
                // 星期永远是最右边 7 列，按右对齐换算，兼容行首多出「节次」列的情况
                val day = (index - (tds.size - 7) + 1).coerceIn(1, 7)

                val divs = td.getElementsByTag("div")
                for (div in divs) {
                    val courseElements = div.getElementsByClass(tableName)
                    if (courseElements.text().isBlank()) {
                        continue
                    }
                    val courseHtml = courseElements.html()
                    var startIndex = 0
                    var splitIndex = courseHtml.indexOf("-----")
                    while (splitIndex != -1) {
                        convert(
                                day,
                                nodeCount,
                                courseHtml.substring(startIndex, splitIndex),
                                courseList
                        )
                        startIndex = courseHtml.indexOf("<br>", splitIndex) + 4
                        splitIndex = courseHtml.indexOf("-----", startIndex)
                    }
                    convert(
                            day,
                            nodeCount,
                            courseHtml.substring(startIndex, courseHtml.length),
                            courseList
                    )
                }
            }
        }
    }

}