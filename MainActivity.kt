package com.taygan.virtualdj

import android.app.Activity
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import java.util.Locale
import kotlin.math.*

class MainActivity : Activity() {
    private val cyan = Color.rgb(0, 220, 255)
    private val bg = Color.rgb(7, 10, 17)
    private val panel = Color.rgb(18, 25, 38)
    private val decks = arrayOf(Deck(), Deck())
    private lateinit var crossfader: SeekBar
    private lateinit var crossLabel: TextView
    private val handler = Handler(Looper.getMainLooper())
    private var cross = 50
    private var masterVolume = .85f

    data class Deck(
        var player: MediaPlayer? = null,
        var uri: Uri? = null,
        var title: String = "No track loaded",
        var cuePosition: Int = 0,
        val hotCues: IntArray = intArrayOf(-1, -1, -1, -1),
        var loopStart: Int = -1,
        var loopEnd: Int = -1,
        var bpm: Int = 120,
        var tempo: Float = 1f,
        var eq: Equalizer? = null
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        buildUi()
        handler.post(ticker)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(txt("VIRTUAL DJ  •  BY TAYGAN", 21f, Color.WHITE, true, Gravity.CENTER))
        content.addView(txt("MOBILE DJ MIXER  /  VERSION 2", 10f, cyan, true, Gravity.CENTER))
        content.addView(gap(10))
        content.addView(deckUi(0))
        content.addView(gap(10))
        content.addView(deckUi(1))
        content.addView(gap(10))
        content.addView(mixerUi())
        content.addView(gap(8))
        content.addView(txt("HOW TO MIX", 12f, cyan, true))
        content.addView(txt("Load a track on each deck. Set hot cues while a track is playing, set a loop start and end, then blend the decks with the crossfader. Tempo changes playback speed and therefore also changes pitch in this version.", 11f, Color.LTGRAY))
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun deckUi(i: Int): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), dp(10), dp(11), dp(10))
            background = rounded(panel, 15)
        }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(txt(if (i == 0) "DECK A" else "DECK B", 16f, cyan, true), LinearLayout.LayoutParams(0, -2, 1f))
        val bpm = txt("${decks[i].bpm} BPM", 12f, Color.WHITE, true)
        bpm.tag = "bpm$i"
        top.addView(bpm)
        box.addView(top)

        val title = txt(decks[i].title, 12f, Color.WHITE, false)
        title.tag = "title$i"
        title.setPadding(0, dp(6), 0, dp(6))
        box.addView(title)

        val waveform = WaveformView(this)
        waveform.tag = "wave$i"
        box.addView(waveform, LinearLayout.LayoutParams(-1, dp(48)))

        val jog = JogWheel(this, i)
        box.addView(jog, LinearLayout.LayoutParams(-1, dp(156)))
        val seek = SeekBar(this).apply {
            max = 1000
            progressTintList = android.content.res.ColorStateList.valueOf(cyan)
        }
        seek.tag = "seek$i"
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                if (user) decks[i].player?.let { if (it.duration > 0) it.seekTo(it.duration * p / 1000) }
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        box.addView(seek)
        val time = txt("00:00 / 00:00", 10f, Color.LTGRAY, false, Gravity.END)
        time.tag = "time$i"
        box.addView(time)

        val transport = LinearLayout(this).apply { gravity = Gravity.CENTER }
        transport.addView(button("LOAD") { pick(i) }, weighted())
        transport.addView(button("PLAY / PAUSE") { toggle(i) }, weighted())
        transport.addView(button("CUE") { returnCue(i) }, weighted())
        transport.addView(button("SET CUE") { setCue(i) }, weighted())
        box.addView(transport)

        box.addView(txt("HOT CUES", 10f, cyan, true))
        val pads = LinearLayout(this).apply { gravity = Gravity.CENTER }
        for (p in 0..3) {
            pads.addView(button("CUE ${p + 1}") { hotCue(i, p) }, weighted())
        }
        box.addView(pads)

        box.addView(txt("LOOP CONTROLS", 10f, cyan, true))
        val loops = LinearLayout(this).apply { gravity = Gravity.CENTER }
        loops.addView(button("IN") { loopIn(i) }, weighted())
        loops.addView(button("OUT") { loopOut(i) }, weighted())
        loops.addView(button("EXIT LOOP") { exitLoop(i) }, weighted())
        box.addView(loops)

        box.addView(txt("TEMPO  •  ${"%.0f".format((decks[i].tempo - 1f) * 100)}%", 10f, Color.LTGRAY, true).apply { tag = "tempoLabel$i" })
        val tempo = SeekBar(this).apply {
            max = 40; progress = 20
            progressTintList = android.content.res.ColorStateList.valueOf(cyan)
        }
        tempo.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                val speed = 0.8f + p / 100f
                decks[i].tempo = speed
                decks[i].player?.let { player ->
                    try { if (android.os.Build.VERSION.SDK_INT >= 23) player.playbackParams = player.playbackParams.setSpeed(speed) } catch (_: Exception) {}
                }
                findViewWithTag<TextView>("tempoLabel$i")?.text = "TEMPO  •  ${if (speed >= 1) "+" else ""}${"%.0f".format((speed - 1f) * 100)}%"
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        box.addView(tempo)

        box.addView(txt("3-BAND EQ", 10f, cyan, true))
        listOf("BASS", "MID", "TREBLE").forEachIndexed { band, label ->
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            row.addView(txt(label, 9f, Color.LTGRAY, true), LinearLayout.LayoutParams(dp(52), -2))
            val eqSeek = SeekBar(this).apply {
                max = 200; progress = 100
                progressTintList = android.content.res.ColorStateList.valueOf(cyan)
            }
            eqSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                    val eq = decks[i].eq ?: return
                    if (eq.numberOfBands > 0) {
                        val target = when (band) { 0 -> 0; 1 -> eq.numberOfBands / 2; else -> eq.numberOfBands - 1 }
                        val range = eq.bandLevelRange
                        val level = (range[0] + (range[1] - range[0]) * p / 200).toShort()
                        try { eq.setBandLevel(target.toShort(), level) } catch (_: Exception) {}
                    }
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
            row.addView(eqSeek, LinearLayout.LayoutParams(0, dp(32), 1f))
            box.addView(row)
        }
        return box
    }

    private fun mixerUi(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(Color.rgb(24, 32, 47), 15)
        }
        box.addView(txt("MASTER MIXER", 16f, Color.WHITE, true, Gravity.CENTER))
        val labels = LinearLayout(this).apply { gravity = Gravity.CENTER }
        labels.addView(txt("DECK A", 10f, cyan, true), LinearLayout.LayoutParams(0, -2, 1f))
        labels.addView(txt("CROSSFADER", 10f, Color.WHITE, true, Gravity.CENTER))
        labels.addView(txt("DECK B", 10f, cyan, true, Gravity.END), LinearLayout.LayoutParams(0, -2, 1f))
        box.addView(labels)
        crossfader = SeekBar(this).apply {
            max = 100; progress = 50
            progressTintList = android.content.res.ColorStateList.valueOf(cyan)
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
        }
        crossfader.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) { cross = p; applyVolumes() }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        box.addView(crossfader)
        crossLabel = txt("CENTER", 10f, Color.LTGRAY, true, Gravity.CENTER)
        box.addView(crossLabel)
        box.addView(txt("MASTER VOLUME", 10f, cyan, true))
        val master = SeekBar(this).apply {
            max = 100; progress = 85
            progressTintList = android.content.res.ColorStateList.valueOf(cyan)
        }
        master.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) { masterVolume = p / 100f; applyVolumes() }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        box.addView(master)
        box.addView(button("SYNC TEMPO A ↔ B") { syncTempo() })
        return box
    }

    private fun applyVolumes() {
        val a = (1f - cross / 100f) * masterVolume
        val b = (cross / 100f) * masterVolume
        decks[0].player?.setVolume(a, a)
        decks[1].player?.setVolume(b, b)
        crossLabel.text = when { cross < 45 -> "A SIDE"; cross > 55 -> "B SIDE"; else -> "CENTER" }
    }

    private fun syncTempo() {
        val a = decks[0].tempo
        val b = decks[1].tempo
        val target = if (decks[0].player?.isPlaying == true) a else b
        decks.forEach { d ->
            d.tempo = target
            try { d.player?.let { if (android.os.Build.VERSION.SDK_INT >= 23) it.playbackParams = it.playbackParams.setSpeed(target) } } catch (_: Exception) {}
        }
        Toast.makeText(this, "Playback speeds matched. This is not beat-grid synchronization.", Toast.LENGTH_SHORT).show()
    }

    private fun pick(i: Int) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "audio/*"
        }
        startActivityForResult(intent, 200 + i)
    }

    @Deprecated("Legacy result callback for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val i = requestCode - 200
        if (i !in 0..1) return
        val uri = data.data!!
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        load(i, uri)
    }

    private fun load(i: Int, uri: Uri) {
        val d = decks[i]
        try {
            d.player?.release(); d.eq?.release()
            val player = MediaPlayer()
            player.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            player.setDataSource(this, uri)
            player.setOnPreparedListener {
                d.player = player; d.uri = uri
                d.cuePosition = 0; d.hotCues.fill(-1); d.loopStart = -1; d.loopEnd = -1
                try { d.eq = Equalizer(0, player.audioSessionId).apply { enabled = true } } catch (_: Exception) {}
                findViewWithTag<TextView>("title$i")?.text = displayName(uri)
                applyVolumes()
                Toast.makeText(this, "Deck ${if (i == 0) "A" else "B"} ready", Toast.LENGTH_SHORT).show()
            }
            player.setOnCompletionListener { }
            player.prepareAsync()
        } catch (_: Exception) {
            Toast.makeText(this, "Unable to open this audio file", Toast.LENGTH_LONG).show()
        }
    }

    private fun displayName(uri: Uri): String {
        var name = "Loaded audio"
        contentResolver.query(uri, null, null, null, null)?.use {
            if (it.moveToFirst()) {
                val col = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (col >= 0) name = it.getString(col) ?: name
            }
        }
        return name
    }

    private fun toggle(i: Int) {
        val p = decks[i].player ?: return toast("Load a track first")
        try { if (p.isPlaying) p.pause() else p.start() } catch (_: Exception) {}
    }
    private fun setCue(i: Int) {
        val p = decks[i].player ?: return toast("Load a track first")
        decks[i].cuePosition = p.currentPosition
        toast("Main cue saved")
    }
    private fun returnCue(i: Int) {
        val p = decks[i].player ?: return toast("Load a track first")
        try { p.pause(); p.seekTo(decks[i].cuePosition) } catch (_: Exception) {}
    }
    private fun hotCue(i: Int, pad: Int) {
        val d = decks[i]
        val p = d.player ?: return toast("Load a track first")
        try {
            if (d.hotCues[pad] < 0) {
                d.hotCues[pad] = p.currentPosition
                toast("Hot cue ${pad + 1} saved")
            } else {
                p.seekTo(d.hotCues[pad])
                if (!p.isPlaying) p.start()
            }
        } catch (_: Exception) {}
    }
    private fun loopIn(i: Int) {
        val p = decks[i].player ?: return toast("Load a track first")
        decks[i].loopStart = p.currentPosition
        decks[i].loopEnd = -1
        toast("Loop start set")
    }
    private fun loopOut(i: Int) {
        val d = decks[i]
        val p = d.player ?: return toast("Load a track first")
        if (d.loopStart < 0 || p.currentPosition <= d.loopStart) return toast("Set IN, then OUT")
        d.loopEnd = p.currentPosition
        toast("Loop range set")
    }
    private fun exitLoop(i: Int) {
        decks[i].loopStart = -1; decks[i].loopEnd = -1
        toast("Loop cleared")
    }

    private val ticker = object : Runnable {
        override fun run() {
            for (i in 0..1) {
                val d = decks[i]
                val p = d.player ?: continue
                try {
                    if (d.loopStart >= 0 && d.loopEnd > d.loopStart && p.currentPosition >= d.loopEnd) p.seekTo(d.loopStart)
                    if (p.duration > 0) {
                        findViewWithTag<SeekBar>("seek$i")?.let { if (!it.isPressed) it.progress = p.currentPosition * 1000 / p.duration }
                        findViewWithTag<TextView>("time$i")?.text = "${clock(p.currentPosition)} / ${clock(p.duration)}"
                        (findViewWithTag<View>("wave$i") as? WaveformView)?.progress = p.currentPosition.toFloat() / p.duration
                        (findViewWithTag<View>("jog$i") as? JogWheel)?.rotationProgress = p.currentPosition.toFloat() / p.duration
                    }
                } catch (_: Exception) {}
            }
            handler.postDelayed(this, 100)
        }
    }

    private fun clock(ms: Int) = String.format(Locale.US, "%02d:%02d", ms / 60000, (ms / 1000) % 60)
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun txt(s: String, size: Float, color: Int, bold: Boolean = false, gravity: Int = Gravity.START) =
        TextView(this).apply {
            text = s; textSize = size; setTextColor(color); this.gravity = gravity
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }
    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label; textSize = 9f; isAllCaps = false; setTextColor(Color.WHITE)
        background = rounded(Color.rgb(34, 49, 68), 9)
        setPadding(dp(2), dp(2), dp(2), dp(2))
        setOnClickListener { action() }
    }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), Color.rgb(44, 65, 88))
    }
    private fun gap(h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }
    private fun weighted() = LinearLayout.LayoutParams(0, dp(40), 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    inner class WaveformView(context: android.content.Context) : View(context) {
        var progress = 0f
            set(value) { field = value; invalidate() }
        private val paint = Paint(3)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat(); val h = height.toFloat()
            paint.color = Color.rgb(9, 15, 25); canvas.drawRoundRect(0f, 0f, w, h, dp(7).toFloat(), dp(7).toFloat(), paint)
            val bars = 72
            for (n in 0 until bars) {
                val x = (n + .5f) * w / bars
                val v = .12f + ((sin(n * 12.9898) * cos(n * 3.17)).absoluteValue * .72f)
                paint.color = if (n.toFloat() / bars < progress) cyan else Color.rgb(60, 103, 132)
                canvas.drawRoundRect(x - dp(1), h / 2 - h * v / 2, x + dp(1), h / 2 + h * v / 2, dp(1).toFloat(), dp(1).toFloat(), paint)
            }
            paint.color = Color.WHITE; paint.strokeWidth = dp(1).toFloat()
            canvas.drawLine(w * progress, 0f, w * progress, h, paint)
        }
    }

    inner class JogWheel(context: android.content.Context, private val deck: Int) : View(context) {
        var rotationProgress = 0f
            set(value) { field = value; invalidate() }
        private val p = Paint(3)
        private var lastAngle = 0f
        private var dragging = false
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f; val cy = height / 2f
            val r = min(width * .23f, height * .46f)
            p.style = Paint.Style.FILL; p.color = Color.rgb(10, 14, 22)
            canvas.drawCircle(cx, cy, r + dp(7), p)
            p.color = Color.rgb(44, 58, 76); canvas.drawCircle(cx, cy, r, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = dp(2).toFloat(); p.color = cyan
            canvas.drawCircle(cx, cy, r - dp(5), p)
            p.style = Paint.Style.FILL; p.color = Color.rgb(17, 26, 39)
            canvas.drawCircle(cx, cy, r * .53f, p)
            p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; p.textSize = dp(11).toFloat(); p.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText(if (deck == 0) "A" else "B", cx, cy + dp(4), p)
            p.color = cyan; p.strokeWidth = dp(3).toFloat()
            val angle = rotationProgress * 360f - 90f
            val rad = Math.toRadians(angle.toDouble())
            canvas.drawLine(cx, cy, cx + cos(rad).toFloat() * r * .82f, cy + sin(rad).toFloat() * r * .82f, p)
            p.style = Paint.Style.FILL; p.textSize = dp(9).toFloat(); p.color = Color.LTGRAY
            canvas.drawText("TOUCH / SCRUB", cx, height - dp(5).toFloat(), p)
        }
        override fun onTouchEvent(event: MotionEvent): Boolean {
            val cx = width / 2f; val cy = height / 2f
            val angle = atan2(event.y - cy, event.x - cx)
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { lastAngle = angle; dragging = true; return true }
                MotionEvent.ACTION_MOVE -> if (dragging) {
                    var delta = angle - lastAngle
                    if (delta > PI.toFloat()) delta -= (2 * PI).toFloat()
                    if (delta < -PI.toFloat()) delta += (2 * PI).toFloat()
                    lastAngle = angle
                    val player = decks[deck].player
                    if (player != null && player.duration > 0) {
                        val step = (delta * 1800).toInt()
                        try { player.seekTo((player.currentPosition + step).coerceIn(0, player.duration)) } catch (_: Exception) {}
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { dragging = false; return true }
            }
            return true
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        decks.forEach { it.player?.release(); it.eq?.release() }
        super.onDestroy()
    }
}
