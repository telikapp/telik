package io.github.henry753951.airplayremote.audiooutput.protocol

/** Changes the rate of interleaved stereo PCM with a windowed-sinc kernel. Not safe for calls from two threads. */
internal class StereoResampler(private val outRate: Int) {
    private var rsHist = ShortArray(0)
    private var rsHistFrames = 0
    private var rsPos = 0.0
    private var rsRate = 0
    private var rsKernel = FloatArray(0)

    fun reset() {
        rsHist = ShortArray(0)
        rsHistFrames = 0
        rsPos = 0.0
        rsRate = 0
        rsKernel = FloatArray(0)
    }

    /** Gives [samples] (interleaved stereo, 16-bit) at the output rate. The last frames wait for the next call. */
    fun process(samples: ShortArray, rate: Int): ShortArray {
        if (rate == outRate) return samples
        if (rate <= 0) return EMPTY
        if (rate != rsRate) {
            rsRate = rate
            rsHist = ShortArray(0)
            rsHistFrames = 0
            rsPos = 0.0
            rsKernel = buildResampleKernel(rate)
        }
        if (rsKernel.isEmpty()) return EMPTY

        val step = rate.toDouble() / outRate
        val n = samples.size / 2
        if (n <= 0) return EMPTY
        val h = rsHistFrames
        val m = h + n
        // The size is in samples: two for each frame. The history adds at most one kernel of frames.
        val out = ShortArray(((m.toLong() * outRate / rate).toInt() + 2) * 2)
        var produced = 0
        while (produced < out.size) {
            val i0 = rsPos.toInt()
            if (i0 + 32 >= m) break
            val frac = rsPos - i0
            val phase = ((frac * (RS_PHASES - 1)).toInt()).coerceIn(0, RS_PHASES - 1)
            val kBase = phase * RS_TAPS
            val srcBase = i0 - 31
            var l = 0.0
            var r = 0.0
            var k = kBase
            for (t in 0 until RS_TAPS) {
                val idx = srcBase + t
                if (idx < 0 || idx >= m) {
                    k++
                    continue
                }
                val g = rsKernel[k++].toDouble()
                val s = if (idx < h) idx * 2 else (idx - h) * 2
                l += (if (idx < h) rsHist[s].toInt() else samples[s].toInt()) * g
                r += (if (idx < h) rsHist[s + 1].toInt() else samples[s + 1].toInt()) * g
            }
            out[produced++] = clamp16(l)
            out[produced++] = clamp16(r)
            rsPos += step
        }

        // 保留下一输出仍需的尾部帧（内核左侧 -31 帧 + 未消费的未来帧），丢弃已消费的帧
        val nextNeed = rsPos.toInt() - 31
        val drop = if (nextNeed > 0) minOf(nextNeed, m) else 0
        val keep = m - drop
        if (keep > 0) {
            val hist = ShortArray(keep * 2)
            for (i in 0 until keep) {
                val src = drop + i
                val s = if (src < h) src * 2 else (src - h) * 2
                hist[i * 2] = if (src < h) rsHist[s] else samples[s]
                hist[i * 2 + 1] = if (src < h) rsHist[s + 1] else samples[s + 1]
            }
            rsHist = hist
            rsHistFrames = keep
        } else {
            rsHist = ShortArray(0)
            rsHistFrames = 0
        }
        rsPos -= drop
        return out.copyOf(produced)
    }

    private fun clamp16(v: Double): Short {
        val i = when {
            v > 32767.0 -> 32767
            v < -32768.0 -> -32768
            else -> v.toInt()
        }
        return i.toShort()
    }

    /**
     * 预计算 windowed-sinc 多相内核（Blackman-Harris，64 抽头 / 256 相），
     * 相对原来的线性插值，高频衰减与混叠明显改善。
     */
    private fun buildResampleKernel(rate: Int): FloatArray {
        val outRate = outRate.toDouble()
        val inRate = rate.toDouble()
        // 截止频率取输出奈奎斯特的 0.95，归一化到输入采样率
        val cutoff = (outRate / 2.0 * 0.95) / inRate
        if (cutoff <= 0.0 || cutoff >= 0.5) return FloatArray(0)
        val table = FloatArray(RS_PHASES * RS_TAPS)
        val half = RS_TAPS / 2.0 - 0.5
        for (p in 0 until RS_PHASES) {
            val f = p / (RS_PHASES - 1.0)
            val row = p * RS_TAPS
            var sum = 0.0
            for (t in 0 until RS_TAPS) {
                val dist = (t - 31) - f
                val x = 2.0 * Math.PI * cutoff * dist
                val sinc = if (Math.abs(dist) < 1e-9) 2.0 * cutoff else Math.sin(x) / x
                val u = dist / half
                val win = if (Math.abs(u) <= 1.0) {
                    0.35875 + 0.48829 * Math.cos(Math.PI * u) +
                        0.14128 * Math.cos(2.0 * Math.PI * u) +
                        0.01168 * Math.cos(3.0 * Math.PI * u)
                } else 0.0
                val w = sinc * win
                table[row + t] = w.toFloat()
                sum += w
            }
            if (Math.abs(sum) > 1e-9) {
                val norm = 1.0 / sum
                for (t in 0 until RS_TAPS) table[row + t] = (table[row + t] * norm).toFloat()
            }
        }
        return table
    }

    private companion object {
        const val RS_TAPS = 64
        const val RS_PHASES = 256
        val EMPTY = ShortArray(0)
    }
}
