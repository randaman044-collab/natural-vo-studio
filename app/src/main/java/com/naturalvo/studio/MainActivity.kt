
package com.naturalvo.studio

import android.app.Activity
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.content.Intent
import android.widget.*
import java.io.File

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private lateinit var tts: TextToSpeech
    private lateinit var input: EditText
    private lateinit var voices: Spinner
    private lateinit var status: TextView
    private var ready = false
    private var audioFile: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this, this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            setBackgroundColor(0xFF101525.toInt())
        }

        fun label(value: String): TextView {
            return TextView(this).apply {
                text = value
                textSize = 17f
                setTextColor(0xFFFFFFFF.toInt())
                setPadding(0, 16, 0, 12)
            }
        }

        layout.addView(label("NATURAL VO STUDIO PRO"))

        input = EditText(this).apply {
            hint = "Masukkan teks narasi..."
            minLines = 5
            setTextColor(-1)
            setHintTextColor(0xFFAAAAAA.toInt())
        }
        layout.addView(input)

        layout.addView(label("Pilih suara"))
        voices = Spinner(this)
        layout.addView(voices)

        val preview = Button(this).apply {
            text = "PUTAR SUARA"
            setOnClickListener {
                if (ready && input.text.isNotBlank()) {
                    tts.speak(
                        input.text.toString(),
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "preview"
                    )
                }
            }
        }
        layout.addView(preview)

        val generate = Button(this).apply {
            text = "BUAT AUDIO WAV"
            setOnClickListener { generateAudio() }
        }
        layout.addView(generate)

        val download = Button(this).apply {
            text = "DOWNLOAD WAV"
            setOnClickListener {
                if (audioFile?.exists() == true) {
                    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "audio/wav"
                        putExtra(Intent.EXTRA_TITLE, "NaturalVOStudio.wav")
                    }
                    startActivityForResult(intent, 100)
                } else {
                    status.text = "Buat audio terlebih dahulu."
                }
            }
        }
        layout.addView(download)

        status = label("Menyiapkan mesin suara...")
        layout.addView(status)

        setContentView(ScrollView(this).apply {
            addView(layout)
        })
    }

    override fun onInit(result: Int) {
        runOnUiThread {
            if (result == TextToSpeech.SUCCESS) {
                ready = true
                val available = tts.voices
                    ?.filter {
                        it.locale.language == "id" ||
                        it.locale.language == "en"
                    }
                    ?.sortedBy { it.name }
                    ?: emptyList()

                val names = available.map {
                    "${it.name} (${it.locale.displayLanguage})"
                }

                voices.adapter = ArrayAdapter(
                    this,
                    android.R.layout.simple_spinner_dropdown_item,
                    names
                )

                status.text = "Mesin suara siap. ${available.size} suara tersedia."
                voiceList = available
            } else {
                status.text = "Mesin suara gagal diaktifkan."
            }
        }
    }

    private var voiceList = emptyList<android.speech.tts.Voice>()

    private fun generateAudio() {
        val text = input.text.toString().trim()

        if (!ready || text.isEmpty()) {
            status.text = "Isi teks dan tunggu mesin suara siap."
            return
        }

        if (voiceList.isNotEmpty()) {
            tts.voice = voiceList[voices.selectedItemPosition]
        }

        val file = File(cacheDir, "natural_vo.wav")
        audioFile = file
        status.text = "Sedang membuat audio..."

        tts.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(id: String) {}

                override fun onDone(id: String) {
                    runOnUiThread {
                        status.text = "Audio WAV selesai dibuat!"
                    }
                }

                override fun onError(id: String) {
                    runOnUiThread {
                        status.text = "Gagal membuat audio."
                    }
                }
            }
        )

        val result = tts.synthesizeToFile(
            text,
            Bundle(),
            file,
            "generate_audio"
        )

        if (result != TextToSpeech.SUCCESS) {
            status.text = "Gagal memulai proses audio."
        }
    }

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 100 &&
            resultCode == RESULT_OK &&
            data?.data != null
        ) {
            try {
                contentResolver.openOutputStream(data.data!!)?.use { output ->
                    audioFile?.inputStream()?.use { input ->
                        input.copyTo(output)
                    }
                }
                status.text = "WAV berhasil disimpan!"
            } catch (e: Exception) {
                status.text = "Gagal menyimpan file."
            }
        }
    }

    override fun onDestroy() {
        if (::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }
        super.onDestroy()
    }
}
