package com.zenkit.contacts.domain.index

/**
 * 零依赖拼音工具：
 * - 首字母：按 GB2312 一级汉字按拼音排序的特性，通过 GBK 编码与 23 个拼音边界字比较得到；
 * - 全拼：查 [PinyinTable]（GB2312 一级字库 3755 字的无声调音节），并对人名常见多音字补充异读；
 * - [matchesLetters]：把一串字母按「每字首字母 / 完整音节（末音节可只输入前缀）」匹配姓名，
 *   支持全拼、首字母、首字母与全拼混输，可从姓名任意一个字开始匹配。
 *
 * 局限（已在 README 说明）：多音字仅覆盖常用异读；GB2312 二级字库（生僻字）无法判定读音，
 * 首字母归入 `#`，不参与拼音搜索。
 */
object Pinyin {

    private const val BOUNDARIES = "啊芭擦搭蛾发噶哈击喀垃妈拿哦啪期然撒塌挖昔压匝"
    private const val LETTERS = "ABCDEFGHJKLMNOPQRSTWXYZ"
    private const val GB2312_LEVEL1_END = 0xD7F9

    private val boundaryCodes: IntArray by lazy { BOUNDARIES.map { gbkCode(it) }.toIntArray() }

    /**
     * 常见多音字补充读音（不含 [PinyinTable] 中已有的主读音），以姓氏、人名常见读法为主。
     */
    private val POLYPHONES: Map<Char, List<String>> = mapOf(
        '曾' to listOf("zeng"),
        '单' to listOf("chan", "shan"),
        '解' to listOf("xie"),
        '仇' to listOf("qiu"),
        '区' to listOf("ou"),
        '查' to listOf("zha"),
        '沈' to listOf("chen"),
        '长' to listOf("chang"),
        '乐' to listOf("yue"),
        '重' to listOf("chong"),
        '贾' to listOf("gu"),
        '缪' to listOf("miao", "miu"),
        '朴' to listOf("piao", "po"),
        '翟' to listOf("zhai"),
        '覃' to listOf("qin", "yan"),
        '盖' to listOf("ge"),
        '薄' to listOf("bo", "bu"),
        '召' to listOf("shao"),
        '折' to listOf("she"),
        '秘' to listOf("bi"),
        '种' to listOf("chong"),
        '行' to listOf("hang"),
        '朝' to listOf("zhao"),
        '盛' to listOf("cheng"),
        '员' to listOf("yun"),
        '传' to listOf("zhuan"),
        '还' to listOf("huan"),
        '调' to listOf("tiao"),
        '都' to listOf("du"),
        '了' to listOf("liao"),
        '着' to listOf("zhao", "zhuo"),
        '得' to listOf("dei"),
        '藏' to listOf("zang"),
        '尉' to listOf("yu"),
        '蔚' to listOf("yu"),
        '车' to listOf("ju"),
        '角' to listOf("jue"),
        '陆' to listOf("liu"),
        '六' to listOf("lu"),
        '宿' to listOf("xiu"),
        '祭' to listOf("zhai"),
        '洗' to listOf("xian"),
        '蕃' to listOf("bo"),
        '奇' to listOf("ji"),
        '厦' to listOf("xia"),
        '石' to listOf("dan"),
        '万' to listOf("mo"),
        '俟' to listOf("si"),
        '柏' to listOf("bo"),
        '牟' to listOf("mu"),
        '繁' to listOf("po"),
    )

    fun isCjk(ch: Char): Boolean = ch in '\u4E00'..'\u9FFF'

    fun initialOf(ch: Char): Char {
        if (ch in 'A'..'Z') return ch
        if (ch in 'a'..'z') return ch.uppercaseChar()
        if (!isCjk(ch)) return '#'
        val code = gbkCode(ch)
        if (code <= 0) return '#'
        if (code < boundaryCodes[0] || code > GB2312_LEVEL1_END) return '#'
        var index = 0
        for (i in boundaryCodes.indices) {
            if (code >= boundaryCodes[i]) index = i else break
        }
        return LETTERS[index]
    }

    /** 提取用于搜索比对的拼音首字母序列（忽略空白与标点数字）。 */
    fun initials(text: String): String = buildString {
        for (ch in text) {
            if (ch.isWhitespace()) continue
            if (isCjk(ch)) {
                val c = initialOf(ch)
                if (c != '#') append(c)
            } else if (ch in 'A'..'Z' || ch in 'a'..'z') {
                append(ch.uppercaseChar())
            }
        }
    }

    /** 单个字符的全部可匹配读音（小写无声调）：拉丁字母为自身，汉字为主读音 + 常见异读，其余为空。 */
    fun readingsOf(ch: Char): List<String> {
        if (ch in 'A'..'Z' || ch in 'a'..'z') return listOf(ch.lowercaseChar().toString())
        if (!isCjk(ch)) return emptyList()
        val index = PinyinTable.level1Index(gbkCode(ch))
        val primary = PinyinTable.syllableAt(index) ?: return emptyList()
        val extra = POLYPHONES[ch] ?: return listOf(primary)
        return listOf(primary) + extra
    }

    /** 常用主读音拼接成的全拼（小写，无声调）；非汉字、生僻字与标点忽略。 */
    fun fullPinyin(text: String): String = buildString {
        for (ch in text) {
            val reading = readingsOf(ch).firstOrNull() ?: continue
            append(reading)
        }
    }

    /**
     * 判断纯字母 [rawToken]（a–z）能否匹配 [text] 的拼音/字母序列：
     * 每个字可贡献首字母或完整音节（最后一个音节允许只输入前缀），可从任意一个字开始。
     */
    fun matchesLetters(text: String, rawToken: String): Boolean {
        val token = rawToken.lowercase()
        if (token.isEmpty()) return true
        if (token.any { it !in 'a'..'z' }) return false
        val units = ArrayList<List<String>>()
        for (ch in text) {
            val readings = readingsOf(ch)
            if (readings.isNotEmpty()) units += readings
        }
        if (units.isEmpty()) return false
        val failed = HashSet<Long>()
        fun match(unitIndex: Int, pos: Int): Boolean {
            if (pos == token.length) return true
            if (unitIndex >= units.size) return false
            val key = (unitIndex.toLong() shl 16) or pos.toLong()
            if (!failed.add(key)) return false
            for (reading in units[unitIndex]) {
                if (reading[0] == token[pos] && match(unitIndex + 1, pos + 1)) return true
                val remain = token.length - pos
                if (remain >= reading.length) {
                    if (token.startsWith(reading, pos) && match(unitIndex + 1, pos + reading.length)) return true
                } else if (reading.startsWith(token.substring(pos))) {
                    // 查询串在本字的音节中途结束，按音节前缀命中
                    return true
                }
            }
            return false
        }
        for (start in units.indices) {
            if (match(start, 0)) return true
        }
        return false
    }

    private fun gbkCode(ch: Char): Int = try {
        val bytes = ch.toString().toByteArray(charset("GBK"))
        if (bytes.size == 2) {
            ((bytes[0].toInt() and 0xFF) shl 8) or (bytes[1].toInt() and 0xFF)
        } else {
            -1
        }
    } catch (_: Exception) {
        -1
    }
}
