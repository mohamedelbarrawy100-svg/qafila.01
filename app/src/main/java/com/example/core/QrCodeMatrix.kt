package com.example.core

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Pure-Kotlin QR Code Model 2 (Byte mode, ECC Level L, Versions 1..10) generator
 * so pilgrim passes and Nusuk QR payloads render crisply offline with zero native dependencies.
 */
object QrCodeMatrix {

    // Total data codewords and ECC codewords per block for Level L, Versions 1..10
    private val DATA_CODEWORDS_L = intArrayOf(0, 19, 34, 55, 80, 108, 136, 156, 194, 232, 274)
    private val ECC_PER_BLOCK_L = intArrayOf(0, 7, 10, 15, 20, 26, 18, 20, 24, 30, 18)
    private val BLOCKS_L = intArrayOf(0, 1, 1, 1, 1, 1, 2, 2, 2, 2, 4)

    private val ALIGNMENT_POSITIONS = arrayOf(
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
        intArrayOf(6, 28, 50)
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if ((x and 0x100) != 0) x = x xor 0x11d
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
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

    private fun rsComputeEcc(data: IntArray, eccCount: Int): IntArray {
        val gen = rsGeneratorPoly(eccCount)
        val rem = IntArray(eccCount)
        for (b in data) {
            val factor = b xor rem[0]
            for (i in 0 until eccCount - 1) rem[i] = rem[i + 1]
            rem[eccCount - 1] = 0
            for (i in 0 until eccCount) {
                rem[i] = rem[i] xor gfMul(gen[i + 1], factor)
            }
        }
        return rem
    }

    fun encode(text: String): Array<BooleanArray> {
        val rawBytes = text.toByteArray(Charsets.UTF_8)
        val maxBytes = DATA_CODEWORDS_L[10] - 3
        val payloadBytes = if (rawBytes.size > maxBytes) rawBytes.copyOf(maxBytes) else rawBytes

        var version = 1
        while (version <= 10) {
            val charCountBits = if (version <= 9) 8 else 16
            val bitLen = 4 + charCountBits + payloadBytes.size * 8
            if ((bitLen + 7) / 8 <= DATA_CODEWORDS_L[version]) break
            version++
        }
        if (version > 10) version = 10

        val totalData = DATA_CODEWORDS_L[version]
        val eccCount = ECC_PER_BLOCK_L[version]
        val numBlocks = BLOCKS_L[version]

        val bits = ArrayList<Int>(totalData * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add((value ushr i) and 1)
        }

        // Byte mode indicator (0100)
        appendBits(0b0100, 4)
        val charCountBits = if (version <= 9) 8 else 16
        appendBits(payloadBytes.size, charCountBits)
        for (b in payloadBytes) appendBits(b.toInt() and 0xFF, 8)

        val capacityBits = totalData * 8
        val terminatorLen = minOf(4, capacityBits - bits.size)
        appendBits(0, terminatorLen)
        while (bits.size % 8 != 0) bits.add(0)

        var padToggle = true
        while (bits.size < capacityBits) {
            appendBits(if (padToggle) 0xEC else 0x11, 8)
            padToggle = !padToggle
        }

        val dataBytes = IntArray(totalData) { i ->
            var v = 0
            for (b in 0 until 8) v = (v shl 1) or bits[i * 8 + b]
            v
        }

        val shortBlockLen = totalData / numBlocks
        val numLongBlocks = totalData % numBlocks
        val dataBlocks = ArrayList<IntArray>(numBlocks)
        val eccBlocks = ArrayList<IntArray>(numBlocks)
        var offset = 0
        for (i in 0 until numBlocks) {
            val blockLen = shortBlockLen + if (i >= numBlocks - numLongBlocks) 1 else 0
            val block = dataBytes.copyOfRange(offset, offset + blockLen)
            offset += blockLen
            dataBlocks.add(block)
            eccBlocks.add(rsComputeEcc(block, eccCount))
        }

        val interleaved = ArrayList<Int>(totalData + numBlocks * eccCount)
        val maxDataBlockLen = shortBlockLen + if (numLongBlocks > 0) 1 else 0
        for (i in 0 until maxDataBlockLen) {
            for (b in dataBlocks) {
                if (i < b.size) interleaved.add(b[i])
            }
        }
        for (i in 0 until eccCount) {
            for (e in eccBlocks) interleaved.add(e[i])
        }

        val streamBits = BooleanArray(interleaved.size * 8)
        for (idx in interleaved.indices) {
            val v = interleaved[idx]
            for (b in 0 until 8) {
                streamBits[idx * 8 + b] = ((v ushr (7 - b)) and 1) == 1
            }
        }

        val size = version * 4 + 17
        val modules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        fun setFunction(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until size && c in 0 until size) {
                modules[r][c] = dark
                isFunction[r][c] = true
            }
        }

        fun drawFinder(top: Int, left: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = top + dr
                    val c = left + dc
                    if (r !in 0 until size || c !in 0 until size) continue
                    val dist = maxOf(abs(dr - 3), abs(dc - 3))
                    val dark = dr in 0..6 && dc in 0..6 && (dist == 0 || dist == 1 || dist == 3)
                    setFunction(r, c, dark)
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, size - 7)
        drawFinder(size - 7, 0)

        val alignCoords = ALIGNMENT_POSITIONS[version]
        for (ar in alignCoords) {
            for (ac in alignCoords) {
                if (isFunction[ar][ac]) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val dist = maxOf(abs(dr), abs(dc))
                        setFunction(ar + dr, ac + dc, dist != 1)
                    }
                }
            }
        }

        for (i in 8 until size - 8) {
            val dark = (i % 2 == 0)
            if (!isFunction[6][i]) setFunction(6, i, dark)
            if (!isFunction[i][6]) setFunction(i, 6, dark)
        }
        setFunction(size - 8, 8, true)

        // Reserve format bits
        for (i in 0 until 9) {
            if (i != 6) {
                isFunction[8][i] = true
                isFunction[i][8] = true
            }
        }
        for (i in 0 until 8) {
            isFunction[8][size - 1 - i] = true
            isFunction[size - 1 - i][8] = true
        }
        // Version info (version >= 7)
        if (version >= 7) {
            var rem = version
            for (i in 0 until 12) rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
            val vBits = (version shl 12) or rem
            for (i in 0 until 18) {
                val bit = ((vBits ushr i) and 1) == 1
                val a = size - 11 + (i % 3)
                val b = i / 3
                setFunction(a, b, bit)
                setFunction(b, a, bit)
            }
        }

        // Place data bits in zig-zag order
        var bitIndex = 0
        var col = size - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            val rows = if (upward) (size - 1 downTo 0) else (0 until size)
            for (row in rows) {
                for (dc in 0..1) {
                    val c = col - dc
                    if (!isFunction[row][c]) {
                        modules[row][c] = if (bitIndex < streamBits.size) streamBits[bitIndex++] else false
                    }
                }
            }
            upward = !upward
            col -= 2
        }

        // Apply Mask 0 ((r + c) % 2 == 0) and write format info for Level L (01) + Mask 0 (000)
        val mask = 0
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (!isFunction[r][c] && ((r + c) % 2 == 0)) {
                    modules[r][c] = !modules[r][c]
                }
            }
        }

        val data = (1 shl 3) or mask // ECC Level L = 01
        var rem = data
        for (i in 0 until 10) rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        val formatBits = ((data shl 10) or rem) xor 0x5412

        for (i in 0..5) setFormatBit(modules, i, 8, ((formatBits ushr i) and 1) == 1)
        setFormatBit(modules, 7, 8, ((formatBits ushr 6) and 1) == 1)
        setFormatBit(modules, 8, 8, ((formatBits ushr 7) and 1) == 1)
        setFormatBit(modules, 8, 7, ((formatBits ushr 8) and 1) == 1)
        for (i in 9..14) setFormatBit(modules, 8, 14 - i, ((formatBits ushr i) and 1) == 1)

        for (i in 0..7) setFormatBit(modules, 8, size - 1 - i, ((formatBits ushr i) and 1) == 1)
        for (i in 8..14) setFormatBit(modules, size - 15 + i, 8, ((formatBits ushr i) and 1) == 1)

        return modules
    }

    private fun setFormatBit(modules: Array<BooleanArray>, r: Int, c: Int, dark: Boolean) {
        modules[r][c] = dark
    }
}

@Composable
fun QrCodeCanvas(
    payload: String,
    modifier: Modifier = Modifier,
    foregroundColor: Color = Color(0xFF1C1915),
    backgroundColor: Color = Color.White,
    description: String = "رمز QR لبيانات الحاج"
) {
    val matrix = remember(payload) {
        QrCodeMatrix.encode(payload.ifBlank { "QAFILAH" })
    }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .padding(14.dp)
            .semantics { contentDescription = description }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val count = matrix.size
            val cellSize = size.width / count
            for (r in 0 until count) {
                for (c in 0 until count) {
                    if (matrix[r][c]) {
                        drawRect(
                            color = foregroundColor,
                            topLeft = Offset(c * cellSize, r * cellSize),
                            size = Size(cellSize + 0.5f, cellSize + 0.5f)
                        )
                    }
                }
            }
        }
    }
}
