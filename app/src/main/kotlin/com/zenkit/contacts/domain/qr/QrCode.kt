package com.zenkit.contacts.domain.qr

/** 生成的二维码矩阵：size × size，true 为深色模块（含定位与校正图形，不含白色静区）。 */
data class QrMatrix(
    val version: Int,
    val size: Int,
    private val modules: BooleanArray,
) {
    fun isDark(x: Int, y: Int): Boolean = modules[y * size + x]
}

/**
 * 纯 Kotlin 二维码生成器（无第三方依赖、无网络）。
 * 仅支持字节模式（UTF-8）与纠错等级 L，版本 1–15（最多约 520 字节）。
 */
object QrCodeEncoder {

    private class VersionSpec(
        val version: Int,
        val ecPerBlock: Int,
        /** 各数据块的数据码字数，块数 = 列表长度。 */
        val dataBlockSizes: List<Int>,
    ) {
        val size: Int get() = 17 + version * 4
        val totalDataCodewords: Int get() = dataBlockSizes.sum()
        val totalCodewords: Int get() = totalDataCodewords + ecPerBlock * dataBlockSizes.size
    }

    private val VERSION_SPECS: List<VersionSpec> = listOf(
        VersionSpec(1, 7, listOf(19)),
        VersionSpec(2, 10, listOf(34)),
        VersionSpec(3, 15, listOf(55)),
        VersionSpec(4, 20, listOf(80)),
        VersionSpec(5, 26, listOf(108)),
        VersionSpec(6, 18, listOf(68, 68)),
        VersionSpec(7, 20, listOf(78, 78)),
        VersionSpec(8, 24, listOf(97, 97)),
        VersionSpec(9, 30, listOf(116, 116)),
        VersionSpec(10, 18, listOf(68, 68, 69, 69)),
        VersionSpec(11, 20, listOf(81, 81, 81, 81)),
        VersionSpec(12, 24, listOf(92, 92, 93, 93)),
        VersionSpec(13, 26, listOf(107, 107, 107, 107)),
        VersionSpec(14, 30, listOf(115, 115, 115, 116)),
        VersionSpec(15, 22, listOf(87, 87, 87, 87, 87, 88)),
    )

    private val ALIGNMENT_CENTERS: List<IntArray> = listOf(
        intArrayOf(),
        intArrayOf(),
        intArrayOf(6, 18),
        intArrayOf(6, 22),
        intArrayOf(6, 26),
        intArrayOf(6, 30),
        intArrayOf(6, 34),
        intArrayOf(6, 22, 38),
        intArrayOf(6, 24, 42),
        intArrayOf(6, 26, 46),
        intArrayOf(6, 28, 50),
        intArrayOf(6, 30, 54),
        intArrayOf(6, 32, 58),
        intArrayOf(6, 34, 62),
        intArrayOf(6, 26, 46, 66),
        intArrayOf(6, 26, 48, 70),
    )

    fun encodeText(text: String): QrMatrix? {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val spec = VERSION_SPECS.firstOrNull { fits(it, bytes.size) } ?: return null
        return build(spec, bytes)
    }

    private fun countBits(version: Int): Int = if (version <= 9) 8 else 16

    private fun fits(spec: VersionSpec, byteCount: Int): Boolean =
        4 + countBits(spec.version) + byteCount * 8 <= spec.totalDataCodewords * 8

    private fun build(spec: VersionSpec, bytes: ByteArray): QrMatrix {
        val dataCodewords = buildDataCodewords(spec, bytes)
        val blocks = ArrayList<ByteArray>()
        var offset = 0
        spec.dataBlockSizes.forEach { length ->
            blocks += dataCodewords.copyOfRange(offset, offset + length)
            offset += length
        }
        val eccBlocks = blocks.map { reedSolomon(it, spec.ecPerBlock) }
        val allCodewords = ArrayList<Int>(spec.totalCodewords)
        val maxDataLen = blocks.maxOf { it.size }
        for (i in 0 until maxDataLen) {
            blocks.forEach { block -> if (i < block.size) allCodewords += block[i].toInt() and 0xFF }
        }
        for (i in 0 until spec.ecPerBlock) {
            eccBlocks.forEach { block -> allCodewords += block[i].toInt() and 0xFF }
        }
        val dataBits = ArrayList<Boolean>(allCodewords.size * 8)
        allCodewords.forEach { byte ->
            for (bit in 7 downTo 0) dataBits += ((byte shr bit) and 1) == 1
        }
        return drawMatrix(spec, dataBits)
    }

    private fun buildDataCodewords(spec: VersionSpec, bytes: ByteArray): ByteArray {
        val capacityBits = spec.totalDataCodewords * 8
        val bits = ArrayList<Boolean>(capacityBits)
        fun append(value: Int, length: Int) {
            for (i in length - 1 downTo 0) bits += ((value shr i) and 1) == 1
        }
        append(0b0100, 4)
        append(bytes.size, countBits(spec.version))
        bytes.forEach { append(it.toInt() and 0xFF, 8) }
        // 终止符最多 4 个 0，不超出容量
        val terminator = minOf(4, capacityBits - bits.size)
        repeat(terminator) { bits += false }
        // 补齐到整字节
        while (bits.size % 8 != 0) bits += false
        // 交替填充字节 0xEC / 0x11
        var pad = 0xEC
        while (bits.size < capacityBits) {
            append(pad, 8)
            pad = if (pad == 0xEC) 0x11 else 0xEC
        }
        val codewords = ByteArray(spec.totalDataCodewords)
        for (i in codewords.indices) {
            var value = 0
            for (b in 0 until 8) {
                value = (value shl 1) or (if (bits[i * 8 + b]) 1 else 0)
            }
            codewords[i] = value.toByte()
        }
        return codewords
    }

    private fun drawMatrix(spec: VersionSpec, dataBits: List<Boolean>): QrMatrix {
        val size = spec.size
        val modules = BooleanArray(size * size)
        val isFunction = BooleanArray(size * size)
        fun setFunction(x: Int, y: Int, dark: Boolean) {
            if (x !in 0 until size || y !in 0 until size) return
            modules[y * size + x] = dark
            isFunction[y * size + x] = true
        }
        // 定位图形 + 分隔符（9×9 区域）
        val finderCenters = listOf(3 to 3, size - 4 to 3, 3 to size - 4)
        finderCenters.forEach { (cx, cy) ->
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    setFunction(cx + dx, cy + dy, dist != 2 && dist != 4)
                }
            }
        }
        // 时序图形
        for (i in 8 until size - 8) {
            setFunction(i, 6, i % 2 == 0)
            setFunction(6, i, i % 2 == 0)
        }
        // 校正图形
        val centers = ALIGNMENT_CENTERS[spec.version]
        centers.forEach { cy ->
            centers.forEach { cx ->
                val overlapsFinder = (cx == 6 && cy == 6) ||
                    (cx == 6 && cy == size - 7) ||
                    (cx == size - 7 && cy == 6)
                if (!overlapsFinder) {
                    for (dy in -2..2) {
                        for (dx in -2..2) {
                            val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                            setFunction(cx + dx, cy + dy, dist != 1)
                        }
                    }
                }
            }
        }
        // 预留格式信息区域
        for (i in 0..5) setFunction(8, i, false)
        setFunction(8, 7, false)
        setFunction(8, 8, false)
        setFunction(7, 8, false)
        for (i in 9..14) setFunction(14 - i, 8, false)
        for (i in 0..7) setFunction(size - 1 - i, 8, false)
        for (i in 8..14) setFunction(8, size - 15 + i, false)
        // 固定深色模块
        setFunction(8, size - 8, true)
        // 版本信息（版本 7 及以上）
        if (spec.version >= 7) {
            val versionBits = versionBits(spec.version)
            for (i in 0 until 18) {
                val dark = ((versionBits shr i) and 1) == 1
                val a = size - 11 + i % 3
                val b = i / 3
                setFunction(a, b, dark)
                setFunction(b, a, dark)
            }
        }
        // 数据模块蛇形放置
        var bitIndex = 0
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                val upward = ((right + 1) and 2) == 0
                val y = if (upward) size - 1 - vert else vert
                for (j in 0..1) {
                    val x = right - j
                    val idx = y * size + x
                    if (!isFunction[idx]) {
                        modules[idx] = bitIndex < dataBits.size && dataBits[bitIndex]
                        bitIndex++
                    }
                }
            }
            right -= 2
        }
        // 选择罚分最低的掩码
        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        for (mask in 0 until 8) {
            applyMask(modules, isFunction, size, mask)
            drawFormatInfo(modules, size, mask, setFunctionRaw = { x, y, dark -> modules[y * size + x] = dark })
            val penalty = penaltyScore(modules, size)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
            }
            // 还原掩码
            applyMask(modules, isFunction, size, mask)
        }
        // 最终应用最优掩码并写入格式信息
        applyMask(modules, isFunction, size, bestMask)
        drawFormatInfo(modules, size, bestMask, setFunctionRaw = { x, y, dark -> modules[y * size + x] = dark })
        return QrMatrix(version = spec.version, size = size, modules = modules)
    }

    private fun applyMask(modules: BooleanArray, isFunction: BooleanArray, size: Int, mask: Int) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val idx = y * size + x
                if (!isFunction[idx] && maskBit(x, y, mask)) {
                    modules[idx] = !modules[idx]
                }
            }
        }
    }

    private fun maskBit(x: Int, y: Int, mask: Int): Boolean = when (mask) {
        0 -> (x + y) % 2 == 0
        1 -> y % 2 == 0
        2 -> x % 3 == 0
        3 -> (x + y) % 3 == 0
        4 -> (x / 3 + y / 2) % 2 == 0
        5 -> (x * y) % 2 + (x * y) % 3 == 0
        6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0
        else -> ((x + y) % 2 + (x * y) % 3) % 2 == 0
    }

    private fun drawFormatInfo(
        modules: BooleanArray,
        size: Int,
        mask: Int,
        setFunctionRaw: (Int, Int, Boolean) -> Unit,
    ) {
        // 纠错等级 L 的格式位为 01
        val data = (0b01 shl 3) or mask
        var rem = data
        for (i in 0 until 10) {
            rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412
        fun bit(i: Int): Boolean = ((bits shr i) and 1) == 1
        for (i in 0..5) setFunctionRaw(8, i, bit(i))
        setFunctionRaw(8, 7, bit(6))
        setFunctionRaw(8, 8, bit(7))
        setFunctionRaw(7, 8, bit(8))
        for (i in 9..14) setFunctionRaw(14 - i, 8, bit(i))
        for (i in 0..7) setFunctionRaw(size - 1 - i, 8, bit(i))
        for (i in 8..14) setFunctionRaw(8, size - 15 + i, bit(i))
        setFunctionRaw(8, size - 8, true)
    }

    private fun versionBits(version: Int): Int {
        var rem = version
        for (i in 0 until 12) {
            rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
        }
        return (version shl 12) or rem
    }

    private fun penaltyScore(modules: BooleanArray, size: Int): Int {
        var penalty = 0
        // 规则 1：同色连续 5 个以上
        for (y in 0 until size) {
            var runColor = modules[y * size]
            var runLen = 1
            for (x in 1 until size) {
                val dark = modules[y * size + x]
                if (dark == runColor) {
                    runLen++
                    if (runLen == 5) penalty += 3 else if (runLen > 5) penalty += 1
                } else {
                    runColor = dark
                    runLen = 1
                }
            }
        }
        for (x in 0 until size) {
            var runColor = modules[x]
            var runLen = 1
            for (y in 1 until size) {
                val dark = modules[y * size + x]
                if (dark == runColor) {
                    runLen++
                    if (runLen == 5) penalty += 3 else if (runLen > 5) penalty += 1
                } else {
                    runColor = dark
                    runLen = 1
                }
            }
        }
        // 规则 2：2×2 同色块
        for (y in 0 until size - 1) {
            for (x in 0 until size - 1) {
                val c = modules[y * size + x]
                if (c == modules[y * size + x + 1] &&
                    c == modules[(y + 1) * size + x] &&
                    c == modules[(y + 1) * size + x + 1]
                ) {
                    penalty += 3
                }
            }
        }
        // 规则 3：类似定位图形的 1:1:3:1:1 序列
        val pattern1 = booleanArrayOf(true, false, true, true, true, false, true, false, false, false, false)
        val pattern2 = booleanArrayOf(false, false, false, false, true, false, true, true, true, false, true)
        fun matches(line: BooleanArray, start: Int, pattern: BooleanArray): Boolean {
            for (i in pattern.indices) if (line[start + i] != pattern[i]) return false
            return true
        }
        for (y in 0 until size) {
            val line = BooleanArray(size) { modules[y * size + it] }
            for (x in 0..size - 11) {
                if (matches(line, x, pattern1) || matches(line, x, pattern2)) penalty += 40
            }
        }
        for (x in 0 until size) {
            val line = BooleanArray(size) { modules[it * size + x] }
            for (y in 0..size - 11) {
                if (matches(line, y, pattern1) || matches(line, y, pattern2)) penalty += 40
            }
        }
        // 规则 4：深色模块比例偏离 50%
        val darkCount = modules.count { it }
        val percent = darkCount * 100.0 / modules.size
        val k = kotlin.math.abs(percent - 50.0).toInt() / 5
        penalty += k * 10
        return penalty
    }

    private fun reedSolomon(data: ByteArray, degree: Int): ByteArray {
        val divisor = reedSolomonDivisor(degree)
        val result = ByteArray(degree)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor (result[0].toInt() and 0xFF)
            for (i in 0 until degree - 1) result[i] = result[i + 1]
            result[degree - 1] = 0
            for (i in 0 until degree) {
                result[i] = ((result[i].toInt() and 0xFF) xor gfMultiply(divisor[i].toInt() and 0xFF, factor)).toByte()
            }
        }
        return result
    }

    private fun reedSolomonDivisor(degree: Int): ByteArray {
        val result = IntArray(degree)
        result[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            for (j in 0 until degree) {
                result[j] = gfMultiply(result[j], root)
                if (j + 1 < degree) result[j] = result[j] xor result[j + 1]
            }
            root = gfMultiply(root, 0x02)
        }
        return ByteArray(degree) { result[it].toByte() }
    }

    private fun gfMultiply(x0: Int, y0: Int): Int {
        var z = 0
        var x = x0
        var y = y0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
        }
        // 固定 8 位结果
        return z and 0xFF
    }
}
