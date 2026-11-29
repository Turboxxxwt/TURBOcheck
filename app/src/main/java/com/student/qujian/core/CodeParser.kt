package com.student.qujian.core

import com.student.qujian.model.Platform

/**
 * 取件码解析器。
 *
 * 设计原则：宁可漏，不可错。优先匹配带明确关键词的文案，
 * 避免把手机号、订单号误当成取件码。
 *
 * 三级分类：
 * - area 一级区域：室外快递柜 / 室内货架区 / 其他
 * - spot 二级柜组：5号柜 / 009货架
 * - slot 三级柜号/层位：O12 / 2排3070
 */
object CodeParser {

    data class Result(
        val code: String,
        val station: String?,
        val cabinet: String?, // 旧版单级柜号，保留兼容
        val area: String?,    // 一级：区域类型
        val spot: String?,    // 二级：柜组/货架
        val slot: String?,    // 三级：柜号/层位
        val platform: Platform?,
        val isIdentityCode: Boolean,
        val confidence: Int // 0-100，越高越可信
    )

    /** 取件码候选字符集：字母、数字、短横线，长度 3-16 */
    private val TOKEN = "[A-Za-z0-9][A-Za-z0-9\\-]{2,15}"

    /** 取件码常见的包裹符：中英文引号、书名号、方括号、圆括号 */
    private val WRAP = "[「『\"'《\\[（(]?"
    private val WRAP_END = "[」』\"'》\\]）)]?"

    /** 高并发规则：关键词 + 码 */
    private val rules = listOf(
        // 取件码：xxxx / 取件码 xxxx / 取件码为 xxxx
        Rule(
            Regex("取件码(?:是|为|[:：])?\\s*#?\\s*($TOKEN)"),
            confidence = 95,
            identity = false
        ),
        // 近邻宝书名号两段码：凭「0899-5113」到…【5号柜】O12取件（去横线后为完整取件码）
        Rule(
            Regex("凭\\s*$WRAP(\\d{3,6}-\\d{3,6})$WRAP_END\\s*到[^，。；]{0,24}号柜"),
            confidence = 96,
            identity = false
        ),
        // 凭 xxxx 取件 / 凭「xxxx」取件 / 凭取件码 xxxx 取件（近邻宝常用书名号包裹）
        Rule(
            Regex("凭(?:取件码)?\\s*$WRAP#?\\s*($TOKEN)\\s*$WRAP_END\\s*(?:到|取件|领取)"),
            confidence = 92,
            identity = false
        ),
        // 货架定位码：004-6-6007（室内货架区，货架号统一 3 位，如 001/002/004）。
        // 首段严格 3 位 + 左边界：避免从「004」中间截出「04-6-6007」造成同一码被识别成两个。
        Rule(
            Regex("(?<![0-9])(\\d{3}-\\d{1,2}-\\d{3,4})"),
            confidence = 88,
            identity = false
        ),
        // 身份码 / 验证码
        Rule(
            Regex("(?:身份码|验证码)(?:是|为|[:：])?\\s*($TOKEN)"),
            confidence = 90,
            identity = true
        ),
        // 取件凭证 / 密码
        Rule(
            Regex("(?:取件凭证|取货密码|包裹密码)(?:是|为|[:：])?\\s*($TOKEN)"),
            confidence = 85,
            identity = false
        ),
        // 英文通知兜底：pickup code: xxxx
        Rule(
            Regex("(?:pickup|collection)\\s*code[:：]?\\s*($TOKEN)", RegexOption.IGNORE_CASE),
            confidence = 80,
            identity = false
        )
    )

    private data class Rule(
        val regex: Regex,
        val confidence: Int,
        val identity: Boolean
    )

    /**
     * 规范化取件码：
     * 1. 近邻宝「5940-3017」「0899-5113」这类两段数字码 → 去横线 8 位（59403017 / 08995113）。
     * 2. 三段式货架码（室内货架区）：货架号统一补零为 3 位，如
     *    「4-6-6007」→「004-6-6007」、「04-6-6007」→「004-6-6007」。
     *    这样多条规则捕获同一货架码时归一到同一字符串，去重后只保留一个。
     */
    private fun normalizeCode(code: String): String {
        val raw = code.trim().trim('-')
        val twoPart = Regex("^(\\d{3,6})-(\\d{3,6})$").find(raw)
        if (twoPart != null) return twoPart.groupValues[1] + twoPart.groupValues[2]

        val threePart = Regex("^(\\d{1,3})-(\\d{1,2})-(\\d{3,4})$").find(raw)
        if (threePart != null) {
            val shelf = threePart.groupValues[1].padStart(3, '0')
            return "$shelf-${threePart.groupValues[2]}-${threePart.groupValues[3]}"
        }
        return raw
    }

    /** 明显不是取件码的 token */
    private fun isInvalid(code: String): Boolean {
        val digits = code.filter { it.isDigit() }
        return when {
            code.length < 3 || code.length > 16 -> true
            digits.length >= 11 -> true // 手机号 / 订单号
            code.matches(Regex("\\d{4}[-/]\\d{1,2}[-/]\\d{1,2}")) -> true // 日期
            code.matches(Regex("\\d{1,2}:\\d{2}")) -> true // 时间
            code.all { it == '0' } -> true
            else -> false
        }
    }

    /** 从文案中提取驿站/柜子名称 */
    private fun extractStation(text: String): String? {
        val patterns = listOf(
            Regex("([^，。；,\\s]{2,12}(?:驿站|快递柜|取件点|代收点|服务中心))"),
            Regex("到([^，。；,\\s]{2,12})(?:取件|领取)"),
            Regex("([^，。；,\\s]{2,10}学院|[^，。；,\\s]{2,10}大学)[^，。；,\\s]{0,6}(?:驿站|点)")
        )
        for (p in patterns) {
            p.find(text)?.let { raw ->
                return raw.groupValues[1]
                    .trim()
                    .removePrefix("到")
                    .removePrefix("在")
                    .removePrefix("至")
            }
        }
        return null
    }

    /**
     * 从文本与解析出的码里提取柜号/柜组，用于按柜分类。
     * 优先级：显式「X号柜/X区」> 货架码首段（2-1-1305 中的 2）。
     */
    fun extractCabinet(text: String, code: String): String? {
        Regex("[0-9]{1,3}\\s*号柜").find(text)?.let { m ->
            val num = m.value.filter { it.isDigit() }
            return "${num}号柜"
        }
        Regex("(?<![A-Za-z0-9])([A-Za-z])\\s*区(?:柜)?").find(text)?.let { m ->
            return "${m.groupValues[1].uppercase()}区"
        }
        Regex("柜号\\s*[:：]?\\s*([0-9A-Za-z]{1,3})").find(text)?.let { m ->
            return m.groupValues[1].uppercase()
        }
        Regex("^(\\d{1,3})-\\d{1,2}-\\d{3,4}$").find(code)?.let { m ->
            return "${m.groupValues[1].padStart(3, '0')}货架"
        }
        return null
    }

    /**
     * 智能三级分类：区域类型 → 柜组/货架 → 柜号/层位。
     *
     * 区域判断优先级：
     * 1. 文本关键词：「室内货架/货架区」→ 室内货架区；「快递柜/号柜」→ 室外快递柜
     * 2. 码格式（D 智能推断）：三段码 → 室内货架区；两段/纯数字/字母码 → 室外快递柜
     * 3. 都不匹配 → 其他
     */
    fun extractAreaSpot(text: String, code: String): Triple<String, String?, String?> {
        val isShelf = text.contains("室内货架") || text.contains("货架区")
        val isCabinet = text.contains("快递柜") || Regex("[0-9]{1,3}\\s*号柜").containsMatchIn(text)
        val shelfCode = Regex("^(\\d{1,3})-(\\d{1,2})-(\\d{3,4})$").find(code)
        val twoPartCode = Regex("^\\d{4,12}$").matches(code) ||
            Regex("^[A-Za-z][A-Za-z0-9]{2,10}$").matches(code)

        // 一级区域：关键词优先，其次按码格式智能推断
        val area = when {
            isShelf || shelfCode != null -> "室内货架区"
            isCabinet -> "室外快递柜"
            twoPartCode -> "室外快递柜" // 柜机码（含去横线后的 8 位数字）多为室外柜
            else -> "其他"
        }

        // 二级柜组：货架码首段 → 009货架（室内货架区统一补零为 3 位）；文本「X号柜」→ 5号柜
        val spot = when {
            shelfCode != null -> "${shelfCode.groupValues[1].padStart(3, '0')}货架"
            isCabinet -> Regex("([0-9]{1,3})\\s*号柜").find(text)
                ?.let { "${it.groupValues[1]}号柜" }
                ?: Regex("([A-Za-z][0-9]?)\\s*柜").find(text)
                    ?.let { "${it.groupValues[1].uppercase()}柜" }
            text.contains("货架") -> Regex("([0-9]{2,4})\\s*货架").find(text)
                ?.let { "${it.groupValues[1]}货架" }
            else -> null
        }

        // 三级柜号/层位：【N号柜】后的字母数字标识 → O12；三段码 → 2排3070；文本 X排Y → 2排3012
        val slot = when {
            Regex("号柜\\s*[】\\]]?\\s*([A-Za-z]\\d{1,4})").find(text) != null ->
                Regex("号柜\\s*[】\\]]?\\s*([A-Za-z]\\d{1,4})").find(text)!!.groupValues[1].uppercase()
            shelfCode != null ->
                "${shelfCode.groupValues[2]}排${shelfCode.groupValues[3]}"
            Regex("([0-9]{1,2})\\s*排\\s*([0-9]{2,4})").find(text) != null ->
                Regex("([0-9]{1,2})\\s*排\\s*([0-9]{2,4})").find(text)!!.let {
                    "${it.groupValues[1]}排${it.groupValues[2]}"
                }
            else -> null
        }
        return Triple(area, spot, slot)
    }

    /** 由单条规则匹配构造解析结果，供 parse / parseAll 复用 */
    private fun buildResult(
        code: String,
        text: String,
        packageName: String?,
        rule: Rule
    ): Result {
        val (area, spot, slot) = extractAreaSpot(text, code)
        return Result(
            code = code,
            station = extractStation(text),
            cabinet = extractCabinet(text, code),
            area = area,
            spot = spot,
            slot = slot,
            platform = Platform.fromPackage(packageName)
                .takeIf { it != Platform.OTHER }
                ?: Platform.fromText(text)
                ?: Platform.OTHER,
            isIdentityCode = rule.identity,
            confidence = rule.confidence
        )
    }

    /**
     * 解析一段通知/短信文本。
     * @param text 通知正文（标题 + 内容拼起来）
     * @param packageName 来源包名，可为空
     * @return 解析结果，无可用取件码时返回 null
     */
    fun parse(text: String, packageName: String? = null): Result? {
        if (text.isBlank()) return null

        // 必须出现在快递语境里，避免误抓普通验证码
        val hasContext = text.contains(Regex("取件|快递|驿站|包裹|配送|物流|丰巢|柜"))
        if (!hasContext) return null

        var best: Result? = null
        for (rule in rules) {
            val match = rule.regex.find(text) ?: continue
            val code = normalizeCode(match.groupValues[1])
            if (isInvalid(code)) continue
            val candidate = buildResult(code, text, packageName, rule)
            if (best == null || candidate.confidence > best.confidence) {
                best = candidate
            }
        }
        return best
    }

    /**
     * 从一段文本中批量解析所有取件码（图片 OCR 场景：一张截图可能含多条取件码）。
     * 按取件码去重，同一码保留置信度最高的结果；顺序按首次出现排列。
     */
    fun parseAll(text: String, packageName: String? = null): List<Result> {
        if (text.isBlank()) return emptyList()
        val hasContext = text.contains(Regex("取件|快递|驿站|包裹|配送|物流|丰巢|柜|取货"))
        if (!hasContext) return emptyList()

        val found = LinkedHashMap<String, Result>()
        for (rule in rules) {
            for (match in rule.regex.findAll(text)) {
                val code = normalizeCode(match.groupValues[1])
                if (isInvalid(code)) continue
                val candidate = buildResult(code, text, packageName, rule)
                val existing = found[candidate.code]
                if (existing == null || candidate.confidence > existing.confidence) {
                    found[candidate.code] = candidate
                }
            }
        }
        return found.values.toList()
    }
}
