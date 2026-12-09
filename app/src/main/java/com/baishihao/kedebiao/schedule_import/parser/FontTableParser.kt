package com.baishihao.kedebiao.schedule_import.parser

import com.baishihao.kedebiao.schedule_import.bean.Course
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * 通用"font 课表格"解析器：
 * 适配以 <font> 包裹课程名、课程格为「课程名/教师/周次[节次]/教室」结构的新版正方系页面
 * （如南阳师范学院"教学综合管理服务平台"，表格 id 为 mytable）。
 *
 * 不依赖固定表格 id，按"星期表头 + font 课程格"特征定位课表格。
 */
class FontTableParser(source: String) : Parser(source) {

    override fun generateCourseList(): List<Course> {
        val doc = Jsoup.parse(source)
        // 找最像课表的表格：含星期一~日表头，且课程格里含 [x-y] 节次文本
        var best: Element? = null
        var bestScore = 0
        for (table in doc.getElementsByTag("table")) {
            val text = table.text()
            var score = 0
            listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")
                    .forEach { if (text.contains(it)) score += 2 }
            if (Regex(""".*\[\d+-\d+\].*""").containsMatchIn(text)) score += 3
            if (score > bestScore) {
                bestScore = score
                best = table
            }
        }
        val table = best ?: return emptyList()

        val result = arrayListOf<Course>()
        val rows = table.getElementsByTag("tr")
        for (row in rows) {
            // 取该行所有直接 td（不递归到嵌套表格）
            val tds = row.children().filter { it.tagName() == "td" }
            if (tds.size < 3) continue
            // 计算周一所在列：课程列前面是"节次"td，节次前可能有"上午/下午/晚上"td（被 rowspan 合并时该行没有）。
            // 从行首找到第一个"节次标记"(一二三四五)的 td，它后面一列即周一。
            val firstCourseCol = findMondayColumn(tds)
            for (colIndex in tds.indices) {
                val td = tds[colIndex]
                val font = td.selectFirst("font") ?: continue
                val name = font.text().trim()
                if (name.isEmpty()) continue

                // 课程格纯文本按 <br> 拆行：课程名 / 教师 / 周次[节次] / 教室
                // 注意：不能用 \n 做分隔，因为 Jsoup.text() 会把换行当空白合并；用占位符代替。
                val lines = td.html()
                        .replace(Regex("(?i)<br\\s*/?>"), "@@BR@@")
                        .let { Jsoup.parse(it).text() }
                        .split("@@BR@@")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                if (lines.size < 3) continue

                val teacher = lines[1]
                val timeLine = lines.firstOrNull { it.contains("[") && it.contains("]") } ?: continue
                val room = lines.lastOrNull { it !== timeLine && it != teacher && it != name } ?: ""

                val parsed = parseTimeLine(timeLine) ?: continue
                // 星期 = 当前列 - 周一列 + 1，动态对齐，避免 rowspan 造成的整体偏移
                val day = colIndex - firstCourseCol + 1
                if (day !in 1..7) continue

                result.add(Course(
                        name = name,
                        day = day,
                        teacher = teacher,
                        room = room,
                        startNode = parsed.startNode,
                        endNode = parsed.endNode,
                        startWeek = parsed.startWeek,
                        endWeek = parsed.endWeek,
                        type = parsed.type
                ))
            }
        }
        return result
    }

    /**
     * 返回该行"星期一"所在的列索引。
     * 课表格每行结构：可选的"上午/下午/晚上"单元格 + 节次单元格(一二三四五) + 周一~周日 7 列。
     * 节次 td 的特征：class 含 td1 且文本是单个中文数字。它后面一列即周一。
     * 由于"上午/下午"单元格被 rowspan 合并，有的行没有它，不能写死偏移量。
     */
    private fun findMondayColumn(tds: List<Element>): Int {
        for (i in tds.indices) {
            val t = tds[i].text().trim()
            if (t.length == 1 && t[0] in "一二三四五六七八九十") {
                return i + 1
            }
        }
        // 兜底：找不到节次 td 时假设只有一个前缀列
        return 1
    }

    private data class TimeInfo(
            val startWeek: Int, val endWeek: Int,
            val startNode: Int, val endNode: Int,
            val type: Int
    )

    /** 解析 "1-9[1-2]" / "1-18 双 [3-4]" / "1-18[5-6]" 形式 */
    private fun parseTimeLine(line: String): TimeInfo? {
        var type = 0
        if (line.contains("双周") || Regex("""\d+\s*双\s*\[""").containsMatchIn(line) || line.contains(" 双 ")) type = 2
        else if (line.contains("单周") || Regex("""\d+\s*单\s*\[""").containsMatchIn(line) || line.contains(" 单 ")) type = 1

        val m = Regex("""(\d+)\s*-\s*(\d+)\s*(?:[单双])?\s*\[\s*(\d+)\s*-\s*(\d+)\s*\]""").find(line)
                ?: return null
        val startWeek = m.groupValues[1].toIntOrNull() ?: return null
        val endWeek = m.groupValues[2].toIntOrNull() ?: return null
        val startNode = m.groupValues[3].toIntOrNull() ?: return null
        val endNode = m.groupValues[4].toIntOrNull() ?: return null
        return TimeInfo(startWeek, endWeek, startNode, endNode, type)
    }
}
