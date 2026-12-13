package com.example.data.payment

/**
 * Pure-Kotlin ISO/IEC 18004 Byte-Mode QR Code Matrix Generator (ECC Level L, Versions 1..10).
 * Generates genuinely scannable UPI payment QR codes for any UPI URI up to 271 bytes.
 */
object QrCodeGenerator {

    data class QrMatrix(val size: Int, val modules: BooleanArray) {
        fun get(x: Int, y: Int): Boolean = modules[y * size + x]
    }

    // Total data codewords (ECC Level L) for versions 1..10 (single block for V1-2, multi-block specs)
    private data class VersionSpec(
        val version: Int,
        val totalDataCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val numBlocksGroup1: Int,
        val dataCodewordsGroup1: Int,
        val numBlocksGroup2: Int = 0,
        val dataCodewordsGroup2: Int = 0,
        val alignmentCenters: IntArray
    )

    private val VERSION_SPECS = listOf(
        VersionSpec(1, 19, 7, 1, 19, alignmentCenters = intArrayOf()),
        VersionSpec(2, 34, 10, 1, 34, alignmentCenters = intArrayOf(6, 18)),
        VersionSpec(3, 55, 15, 1, 55, alignmentCenters = intArrayOf(6, 22)),
        VersionSpec(4, 80, 20, 1, 80, alignmentCenters = intArrayOf(6, 26)),
        VersionSpec(5, 108, 26, 1, 108, alignmentCenters = intArrayOf(6, 30)),
        VersionSpec(6, 136, 18, 2, 68, alignmentCenters = intArrayOf(6, 34)),
        VersionSpec(7, 156, 20, 2, 78, alignmentCenters = intArrayOf(6, 22, 38)),
        VersionSpec(8, 194, 24, 2, 97, alignmentCenters = intArrayOf(6, 24, 42)),
        VersionSpec(9, 232, 30, 2, 116, alignmentCenters = intArrayOf(6, 26, 46)),
        VersionSpec(10, 274, 18, 2, 68, 2, 69, alignmentCenters = intArrayOf(6, 28, 50))
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun rsGeneratorPoly(ecCount: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until ecCount) {
            val next = IntArray(poly.size + 1)
            val factor = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
            }
            poly = next
        }
        return poly
    }

    private fun computeEcc(data: IntArray, ecCount: Int): IntArray {
        val gen = rsGeneratorPoly(ecCount)
        val buffer = IntArray(data.size + ecCount)
        data.copyInto(buffer)
        for (i in data.indices) {
            val coef = buffer[i]
            if (coef != 0) {
                for (j in gen.indices) {
                    buffer[i + j] = buffer[i + j] xor gfMul(gen[j], coef)
                }
            }
        }
        return buffer.copyOfRange(data.size, buffer.size)
    }

    fun encode(text: String): QrMatrix {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val spec = VERSION_SPECS.firstOrNull { spec ->
            val charCountBits = if (spec.version <= 9) 8 else 16
            val totalBits = 4 + charCountBits + bytes.size * 8
            totalBits <= spec.totalDataCodewords * 8
        } ?: VERSION_SPECS.last()

        val maxBytes = (spec.totalDataCodewords * 8 - 4 - (if (spec.version <= 9) 8 else 16)) / 8
        val payload = if (bytes.size > maxBytes) bytes.copyOf(maxBytes) else bytes

        val bitStream = ArrayList<Int>(spec.totalDataCodewords * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in (count - 1) downTo 0) {
                bitStream.add((value ushr i) and 1)
            }
        }

        // Byte mode indicator: 0100
        appendBits(0b0100, 4)
        appendBits(payload.size, if (spec.version <= 9) 8 else 16)
        for (b in payload) {
            appendBits(b.toInt() and 0xFF, 8)
        }
        val capacityBits = spec.totalDataCodewords * 8
        val terminatorBits = minOf(4, capacityBits - bitStream.size)
        repeat(terminatorBits) { bitStream.add(0) }
        while (bitStream.size % 8 != 0) bitStream.add(0)
        var padIndex = 0
        while (bitStream.size < capacityBits) {
            appendBits(if (padIndex % 2 == 0) 0xEC else 0x11, 8)
            padIndex++
        }

        val dataCodewords = IntArray(spec.totalDataCodewords) { idx ->
            var v = 0
            for (b in 0 until 8) {
                v = (v shl 1) or bitStream[idx * 8 + b]
            }
            v
        }

        // Split into blocks & compute ECC
        val dataBlocks = mutableListOf<IntArray>()
        val eccBlocks = mutableListOf<IntArray>()
        var offset = 0
        repeat(spec.numBlocksGroup1) {
            val block = dataCodewords.copyOfRange(offset, offset + spec.dataCodewordsGroup1)
            offset += spec.dataCodewordsGroup1
            dataBlocks.add(block)
            eccBlocks.add(computeEcc(block, spec.ecCodewordsPerBlock))
        }
        repeat(spec.numBlocksGroup2) {
            val block = dataCodewords.copyOfRange(offset, offset + spec.dataCodewordsGroup2)
            offset += spec.dataCodewordsGroup2
            dataBlocks.add(block)
            eccBlocks.add(computeEcc(block, spec.ecCodewordsPerBlock))
        }

        val interleaved = ArrayList<Int>()
        val maxDataLen = dataBlocks.maxOf { it.size }
        for (i in 0 until maxDataLen) {
            for (block in dataBlocks) {
                if (i < block.size) interleaved.add(block[i])
            }
        }
        for (i in 0 until spec.ecCodewordsPerBlock) {
            for (block in eccBlocks) {
                if (i < block.size) interleaved.add(block[i])
            }
        }

        val finalBits = ArrayList<Int>(interleaved.size * 8 + 7)
        for (cw in interleaved) {
            for (b in 7 downTo 0) finalBits.add((cw ushr b) and 1)
        }
        while (finalBits.size < interleaved.size * 8 + 7) finalBits.add(0)

        val size = 17 + spec.version * 4
        val modules = BooleanArray(size * size)
        val isFunction = BooleanArray(size * size)

        fun setFunc(x: Int, y: Int, black: Boolean) {
            if (x in 0 until size && y in 0 until size) {
                modules[y * size + x] = black
                isFunction[y * size + x] = true
            }
        }

        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    val x = cx + dx
                    val y = cy + dy
                    if (x in 0 until size && y in 0 until size) {
                        val black = dist != 2 && dist != 4
                        setFunc(x, y, black)
                    }
                }
            }
        }

        drawFinder(3, 3)
        drawFinder(size - 4, 3)
        drawFinder(3, size - 4)

        // Timing patterns
        for (i in 8 until size - 8) {
            setFunc(i, 6, i % 2 == 0)
            setFunc(6, i, i % 2 == 0)
        }

        // Alignment patterns
        val centers = spec.alignmentCenters
        for (cy in centers) {
            for (cx in centers) {
                if (isFunction[cy * size + cx]) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                        setFunc(cx + dx, cy + dy, dist != 1)
                    }
                }
            }
        }

        // Reserve format info areas
        for (i in 0..8) {
            if (i != 6) {
                setFunc(8, i, false)
                setFunc(i, 8, false)
            }
        }
        for (i in 0 until 8) {
            setFunc(size - 1 - i, 8, false)
            setFunc(8, size - 1 - i, false)
        }
        setFunc(8, size - 8, true) // Dark module

        // Reserve version info for version >= 7
        if (spec.version >= 7) {
            for (i in 0 until 6) {
                for (j in 0 until 3) {
                    setFunc(i, size - 11 + j, false)
                    setFunc(size - 11 + j, i, false)
                }
            }
        }

        // Place data bits (zig-zag upward/downward)
        var bitIdx = 0
        var upward = true
        var col = size - 1
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until size) {
                val row = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val x = col - dx
                    if (!isFunction[row * size + x]) {
                        val bit = if (bitIdx < finalBits.size) finalBits[bitIdx++] == 1 else false
                        modules[row * size + x] = bit
                    }
                }
            }
            upward = !upward
            col -= 2
        }

        // Apply Mask 0: (row + col) % 2 == 0
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (!isFunction[y * size + x] && (x + y) % 2 == 0) {
                    modules[y * size + x] = !modules[y * size + x]
                }
            }
        }

        // Format info for ECC L (01) + Mask 0 (000) -> 5-bit data = 01000 -> BCH + mask 101010000010010 = 111011111000100
        val formatBits = 0b111011111000100
        for (i in 0..5) setFunc(8, i, ((formatBits ushr i) and 1) == 1)
        setFunc(8, 7, ((formatBits ushr 6) and 1) == 1)
        setFunc(8, 8, ((formatBits ushr 7) and 1) == 1)
        setFunc(7, 8, ((formatBits ushr 8) and 1) == 1)
        for (i in 9..14) setFunc(14 - i, 8, ((formatBits ushr i) and 1) == 1)

        for (i in 0..7) setFunc(size - 1 - i, 8, ((formatBits ushr i) and 1) == 1)
        for (i in 8..14) setFunc(8, size - 15 + i, ((formatBits ushr i) and 1) == 1)

        // Version info (BCH 18-bit) for versions 7..10
        if (spec.version >= 7) {
            var rem = spec.version
            repeat(12) { rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25) }
            val vBits = (spec.version shl 12) or rem
            for (i in 0 until 18) {
                val bit = ((vBits ushr i) and 1) == 1
                val a = size - 11 + (i % 3)
                val b = i / 3
                setFunc(a, b, bit)
                setFunc(b, a, bit)
            }
        }

        return QrMatrix(size, modules)
    }
}
