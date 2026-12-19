package com.example.basschromatictuner

import android.Manifest
import android.app.Activity
import android.animation.ValueAnimator
import android.view.animation.DecelerateInterpolator
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Process
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Typeface
import kotlin.math.*

class MainActivity : Activity() {
    private lateinit var noteText: TextView
    private lateinit var hzText: TextView
    private lateinit var centsText: TextView
    private lateinit var stringText: TextView
    private lateinit var statusText: TextView
    private lateinit var startButton: Button
    private lateinit var gauge: AnalogGauge
    private lateinit var modeSpinner: Spinner
    @Volatile private var listening = false
    private var recorder: AudioRecord? = null
    private var worker: Thread? = null
    private val sampleRate = 44100
    private val green = Color.rgb(0, 235, 75)
    private val red = Color.rgb(255, 35, 45)
    private val muted = Color.rgb(170, 174, 180)
    private val panelColor = Color.rgb(18, 19, 23)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        window.statusBarColor = Color.rgb(5, 6, 8)
        window.navigationBarColor = Color.rgb(5, 6, 8)
        window.decorView.systemUiVisibility = 0
        buildUi()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, stroke: Int = Color.TRANSPARENT, radius: Int = 18): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke) }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
        text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER
        if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
        includeFontPadding = true
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(7,8,10)) }
        val scroll = ScrollView(this).apply { isFillViewport = true; overScrollMode = View.OVER_SCROLL_NEVER }
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(16), dp(12), dp(16), dp(20)) }

        val logo = ImageView(this).apply { setImageResource(R.drawable.logo_prestasi); adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER }
        page.addView(logo, LinearLayout.LayoutParams(-1, dp(105)))
        page.addView(text("TUNER BASS KROMATIK", 18f, Color.WHITE, true), LinearLayout.LayoutParams(-1, dp(34)))
        page.addView(text("PENALAAN PRESISI • DETEKSI NADA LANGSUNG", 9f, muted), LinearLayout.LayoutParams(-1, dp(22)))

        // Portrait stage banner using the user's PRESTASI MAMPET live-performance photo.
        val stageBanner = ImageView(this).apply {
            setImageResource(R.drawable.band_banner)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(Color.BLACK, Color.rgb(115, 20, 28), 16)
            clipToOutline = true
            contentDescription = "Band PRESTASI MAMPET tampil di panggung"
        }
        val bannerParams = LinearLayout.LayoutParams(-1, dp(116)).apply {
            topMargin = dp(10)
            bottomMargin = dp(8)
        }
        page.addView(stageBanner, bannerParams)

        gauge = AnalogGauge(this).apply { setCents(0f) }
        page.addView(gauge, LinearLayout.LayoutParams(-1, dp(230)))

        val readout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; background = rounded(Color.rgb(17,18,21), red, 22); setPadding(dp(10), dp(4), dp(10), dp(8)) }
        noteText = text("—", 62f, Color.WHITE, true)
        hzText = text("0,0 Hz", 24f, green, true)
        centsText = text("0 cent", 15f, muted, true)
        stringText = text("Senar: —", 13f, Color.WHITE, true)
        readout.addView(noteText); readout.addView(hzText); readout.addView(centsText); readout.addView(stringText)
        page.addView(readout, LinearLayout.LayoutParams(-1, dp(145)))

        statusText = text("Siap digunakan • Tekan MULAI TUNING", 14f, muted, true)
        page.addView(statusText, LinearLayout.LayoutParams(-1, dp(48)))

        val selectors = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = rounded(panelColor, Color.rgb(65,65,70)); setPadding(dp(12), dp(10), dp(12), dp(10)) }
        selectors.addView(text("PILIH JENIS BASS", 11f, muted, true))
        modeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                arrayOf("4 SENAR  •  E – A – D – G", "5 SENAR  •  B – E – A – D – G", "6 SENAR  •  B – E – A – D – G – C"))
        }
        selectors.addView(modeSpinner, LinearLayout.LayoutParams(-1, dp(48)))
        selectors.addView(text("Mode kromatik otomatis • Semua nada termasuk kres", 10f, muted))
        page.addView(selectors, LinearLayout.LayoutParams(-1, dp(108)))

        startButton = Button(this).apply {
            text = "●  MULAI TUNING"; textSize = 16f; setTextColor(Color.WHITE); isAllCaps = false
            background = rounded(Color.rgb(145, 8, 18), red, 28)
            setOnClickListener { if (listening) stopTuning() else startTuning() }
        }
        val btnParams = LinearLayout.LayoutParams(-1, dp(58)).apply { topMargin = dp(14) }
        page.addView(startButton, btnParams)

        val bass = ImageView(this).apply { setImageResource(R.drawable.bass_kuning); scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(Color.BLACK, Color.rgb(80,35,38), 16); clipToOutline = true; contentDescription = "Bass kuning Prestasi Mampet" }
        val bassParams = LinearLayout.LayoutParams(-1, dp(190)).apply { topMargin = dp(18) }
        page.addView(bass, bassParams)
        page.addView(text("PRESTASI MAMPET", 13f, red, true))
        page.addView(text("Putar Bass Anda dengan Presisi", 12f, muted))
        page.addView(text("A4 = 440 Hz  •  TUNER BASS", 10f, Color.GRAY))

        scroll.addView(page)
        root.addView(scroll, LinearLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    private fun startTuning() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 7); return
        }
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) { statusText.text = "Mikrofon tidak tersedia"; return }
        val bufferSize = max(minBuf * 2, 32768)
        val rec = try {
            val preferredSource = if (android.os.Build.VERSION.SDK_INT >= 24) MediaRecorder.AudioSource.UNPROCESSED else MediaRecorder.AudioSource.MIC
            val preferred = AudioRecord(preferredSource, sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufferSize)
            if (preferred.state == AudioRecord.STATE_INITIALIZED) preferred else {
                preferred.release()
                AudioRecord(MediaRecorder.AudioSource.MIC, sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufferSize)
            }
        } catch (_: Exception) {
            try { AudioRecord(MediaRecorder.AudioSource.MIC, sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufferSize) }
            catch (_: Exception) { null }
        }
        if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
            try { rec?.release() } catch (_: Exception) {}
            statusText.text = "Tidak dapat membuka mikrofon"
            return
        }
        val selectedMode = modeSpinner.selectedItemPosition
        recorder = rec; listening = true
        try { rec.startRecording() } catch (e: Exception) { listening = false; rec.release(); recorder = null; statusText.text = "Mikrofon gagal dijalankan"; return }
        startButton.text = "■  HENTIKAN TUNING"
        modeSpinner.isEnabled = false
        statusText.text = "MENDENGARKAN… PETIK SATU SENAR"
        worker = Thread {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            // 8192-sample rolling window, refreshed every 2048 samples (~46 ms).
            // This gives the low B0/E1 strings enough waveform cycles for stable detection.
            val readBuffer = ShortArray(1024)
            val ring = ShortArray(8192)
            val ordered = ShortArray(8192)
            var writeIndex = 0
            var filled = 0
            var smoothedPitch = 0.0
            var lastUiUpdate = 0L
            var lastDetectedAt = 0L
            var showingNoSignal = false
            while (listening) {
                val count = try { rec.read(readBuffer, 0, readBuffer.size) } catch (_: Exception) { -1 }
                if (count < 0) break
                if (count == 0) continue
                for (i in 0 until count) {
                    ring[writeIndex] = readBuffer[i]
                    writeIndex = (writeIndex + 1) % ring.size
                }
                filled = min(ring.size, filled + count)
                if (filled < ring.size) continue
                for (i in ring.indices) ordered[i] = ring[(writeIndex + i) % ring.size]

                val rawPitch = detectPitch(ordered, ordered.size)
                if (rawPitch !in 28.0..500.0) {
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastDetectedAt > 900L && !showingNoSignal) {
                        showingNoSignal = true
                        runOnUiThread {
                            if (listening) {
                                noteText.text = "—"
                                hzText.text = "0,00 Hz"
                                centsText.text = "0 cent"
                                stringText.text = "Senar: —"
                                gauge.setCents(0f)
                                statusText.text = "MENUNGGU NADA BASS…"
                                statusText.setTextColor(muted)
                            }
                        }
                    }
                    continue
                }
                lastDetectedAt = android.os.SystemClock.elapsedRealtime()
                showingNoSignal = false
                // Smooth small frame-to-frame fluctuations, but react immediately to a new note.
                smoothedPitch = if (smoothedPitch == 0.0 || abs(12.0 * ln(rawPitch / smoothedPitch) / ln(2.0)) > 0.7) {
                    rawPitch
                } else {
                    smoothedPitch * 0.58 + rawPitch * 0.42
                }
                val pitch = smoothedPitch
                val midi = (69.0 + 12.0 * ln(pitch / 440.0) / ln(2.0)).roundToInt()
                val target = 440.0 * 2.0.pow((midi - 69) / 12.0)
                val centsFloat = 1200.0 * ln(pitch / target) / ln(2.0)
                val cents = centsFloat.roundToInt().coerceIn(-60, 60)
                val names = arrayOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
                val name = names[(midi % 12 + 12) % 12] + (midi / 12 - 1)
                val stringInfo = nearestStringInfo(midi, selectedMode)
                val now = android.os.SystemClock.elapsedRealtime()
                if (now - lastUiUpdate >= 16L) {
                    lastUiUpdate = now
                    runOnUiThread {
                        if (!listening) return@runOnUiThread
                        noteText.text = name
                        hzText.text = String.format(java.util.Locale.US, "%.2f Hz", pitch)
                        centsText.text = String.format(java.util.Locale.US, "%+.1f cent", centsFloat)
                        stringText.text = stringInfo
                        gauge.setCents(centsFloat.toFloat())
                        statusText.text = when {
                            abs(centsFloat) <= 3.0 -> "✓  TEPAT — NADA SUDAH PAS"
                            centsFloat < 0 -> "♭  TERLALU RENDAH — KENCANGKAN SENAR"
                            else -> "♯  TERLALU TINGGI — KENDURKAN SENAR"
                        }
                        statusText.setTextColor(if (abs(centsFloat) <= 3.0) green else red)
                    }
                }
            }
        }.also { it.name = "BassPitchAnalyzer"; it.start() }
    }


    private fun nearestStringInfo(midi: Int, mode: Int): String {
        // MIDI open-string notes, ordered from the thickest to the thinnest string.
        val strings = when (mode) {
            1 -> listOf("B0" to 23, "E1" to 28, "A1" to 33, "D2" to 38, "G2" to 43)
            2 -> listOf("B0" to 23, "E1" to 28, "A1" to 33, "D2" to 38, "G2" to 43, "C3" to 48)
            else -> listOf("E1" to 28, "A1" to 33, "D2" to 38, "G2" to 43)
        }
        val match = strings.mapIndexedNotNull { index, item ->
            val fret = midi - item.second
            if (fret in 0..24) Triple(index + 1, item.first, fret) else null
        }.minByOrNull { it.third }
        return if (match == null) "Di luar jangkauan senar bass ini"
        else "Senar ${match.first} • ${match.second} • Fret ${match.third}"
    }

    /** YIN-style difference/CMNDF pitch estimator. Input is 8192 samples at 44.1 kHz;
     * pair-averaging reduces it to 4096 samples at 22.05 kHz for efficient low-note analysis.
     */
    private fun detectPitch(data: ShortArray, n: Int): Double {
        if (n < 8192) return 0.0
        val size = 4096
        val x = DoubleArray(size)
        var mean = 0.0
        for (i in 0 until size) {
            val value = (data[i * 2].toInt() + data[i * 2 + 1].toInt()) * 0.5 / 32768.0
            x[i] = value
            mean += value
        }
        mean /= size
        var energy = 0.0
        for (i in x.indices) {
            x[i] -= mean
            energy += x[i] * x[i]
        }
        val meanSquare = energy / size
        if (meanSquare < 0.00002) return 0.0

        val effectiveRate = sampleRate / 2.0
        val minLag = (effectiveRate / 500.0).toInt().coerceAtLeast(2)
        val maxLag = (effectiveRate / 28.0).toInt().coerceAtMost(size / 2)
        val difference = DoubleArray(maxLag + 1)
        for (lag in 1..maxLag) {
            var sum = 0.0
            val limit = size - maxLag
            for (i in 0 until limit) {
                val delta = x[i] - x[i + lag]
                sum += delta * delta
            }
            difference[lag] = sum
        }

        // Cumulative mean normalized difference function (YIN CMNDF).
        val normalized = DoubleArray(maxLag + 1) { 1.0 }
        var running = 0.0
        for (lag in 1..maxLag) {
            running += difference[lag]
            normalized[lag] = if (running > 1e-12) difference[lag] * lag / running else 1.0
        }

        // Select the first convincing trough to reduce octave errors from strong harmonics.
        var bestLag = -1
        val threshold = 0.16
        var lag = minLag
        while (lag < maxLag) {
            if (normalized[lag] < threshold) {
                while (lag + 1 <= maxLag && normalized[lag + 1] < normalized[lag]) lag++
                bestLag = lag
                break
            }
            lag++
        }
        if (bestLag < 0) {
            var bestValue = Double.POSITIVE_INFINITY
            for (candidate in minLag..maxLag) {
                if (normalized[candidate] < bestValue) {
                    bestValue = normalized[candidate]
                    bestLag = candidate
                }
            }
            if (bestValue > 0.30) return 0.0
        }
        if (bestLag <= minLag || bestLag >= maxLag) return 0.0

        // Parabolic interpolation improves sub-sample period estimation.
        val left = normalized[bestLag - 1]
        val center = normalized[bestLag]
        val right = normalized[bestLag + 1]
        val denominator = left - 2.0 * center + right
        val offset = if (abs(denominator) > 1e-12) 0.5 * (left - right) / denominator else 0.0
        val refinedLag = bestLag + offset.coerceIn(-0.5, 0.5)
        return effectiveRate / refinedLag
    }

    private fun stopTuning() {
        listening = false
        val old = recorder; recorder = null
        try { old?.stop() } catch (_: Exception) {}
        try { old?.release() } catch (_: Exception) {}
        startButton.text = "●  MULAI TUNING"
        modeSpinner.isEnabled = true
        statusText.text = "TUNING DIHENTIKAN"; statusText.setTextColor(muted)
        noteText.text = "—"
        hzText.text = "0,00 Hz"
        centsText.text = "0 cent"
        stringText.text = "Senar: —"
        gauge.setCents(0f)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 7 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startTuning()
        else if (requestCode == 7) statusText.text = "Izin mikrofon diperlukan untuk tuning"
    }

    override fun onDestroy() { stopTuning(); super.onDestroy() }
}

private class AnalogGauge(context: android.content.Context) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cents = 0f
    private var needleAnimator: ValueAnimator? = null
    private val green = Color.rgb(0,235,75)
    private val red = Color.rgb(255,35,45)
    fun setCents(value: Float) {
        val target = value.coerceIn(-50f, 50f)
        needleAnimator?.cancel()
        needleAnimator = ValueAnimator.ofFloat(cents, target).apply {
            duration = 45L
            interpolator = DecelerateInterpolator()
            addUpdateListener { animation ->
                cents = animation.animatedValue as Float
                postInvalidateOnAnimation()
            }
            start()
        }
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat(); val cx = w/2f; val cy = h*0.83f
        val radius = min(w*0.44f, h*0.79f)
        p.style = Paint.Style.STROKE; p.strokeWidth =  dp(12).toFloat(); p.strokeCap = Paint.Cap.ROUND
        p.color = Color.rgb(48,48,52); canvas.drawArc(cx-radius, cy-radius, cx+radius, cy+radius, 200f, 140f, false,p)
        for (i in 0..50) {
            val angle = 200f + i*2.8f
            val rad = Math.toRadians(angle.toDouble())
            val inner = radius - if (i%5==0) dp(24) else dp(15)
            val outer = radius - dp(2)
            p.color = if (i in 22..28) green else if (i < 10 || i > 40) red else Color.LTGRAY
            p.strokeWidth = if (i%5==0) dp(2.2f) else dp(1f).toFloat()
            canvas.drawLine(cx+cos(rad).toFloat()*inner, cy+sin(rad).toFloat()*inner, cx+cos(rad).toFloat()*outer, cy+sin(rad).toFloat()*outer,p)
        }
        p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.create("sans-serif",Typeface.BOLD); p.textSize = dp(15).toFloat(); p.color = Color.WHITE
        for (v in listOf(-50,-30,-10,0,10,30,50)) {
            val angle = Math.toRadians((200.0 + (v+50)*1.4))
            val rr = radius-dp(42)
            canvas.drawText(if(v>0) "+$v" else "$v", cx+cos(angle).toFloat()*rr, cy+sin(angle).toFloat()*rr+dp(5),p)
        }
        val needleAngle = Math.toRadians((200.0 + (cents.toDouble()+50.0)*1.4))
        val tipX = cx+cos(needleAngle).toFloat()*(radius-dp(31)); val tipY=cy+sin(needleAngle).toFloat()*(radius-dp(31))
        p.color = Color.rgb(220,225,230); p.strokeWidth = dp(4).toFloat(); p.strokeCap=Paint.Cap.ROUND
        canvas.drawLine(cx,cy,tipX,tipY,p)
        p.color = Color.BLACK; canvas.drawCircle(cx,cy,dp(18).toFloat(),p)
        p.color = green; p.style=Paint.Style.STROKE; p.strokeWidth=dp(3).toFloat(); canvas.drawCircle(cx,cy,dp(18).toFloat(),p)
        p.style=Paint.Style.FILL
    }
    private fun dp(v: Int)= (v*resources.displayMetrics.density).toFloat()
    private fun dp(v: Float)= (v*resources.displayMetrics.density)
}
