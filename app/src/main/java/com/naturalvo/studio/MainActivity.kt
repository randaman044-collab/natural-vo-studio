
package com.naturalvo.studio

import android.app.Activity
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.content.Intent
import android.net.Uri
import android.widget.*
import java.io.File
import java.io.FileInputStream

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private lateinit var tts: TextToSpeech
    private lateinit var textInput: EditText
    private lateinit var voiceSpinner: Spinner
    private lateinit var status: TextView
    private var voices = listOf<android.speech.tts.Voice>()
    private var audioFile: File? = null
    private var initialized = false

    private val saveAudio =
        registerForActivityResult(
            android.app.ActivityResultContracts.CreateDocument("audio/wav")
        ) { uri: Uri? ->
            if (uri != null && audioFile != null) {
                try {
                    contentResolver.openOutputStream(uri)?.use { output ->
                        FileInputStream(audioFile!!).use { input ->
                            input.copyTo(output)
                        }
                    }
                    status.text = "Audio WAV berhasil disimpan!"
                } catch (e: Exception) {
                    status.text = "Gagal menyimpan: ${e.message}"
                }
            }
        }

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

        textInput = EditText(this).apply {
            hint = "Masukkan teks narasi di sini..."
            minLines = 5
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFFAAAAAA.toInt())
            setPadding(16, 16, 16, 16)
        }
        layout.addView(textInput)

        layout.addView(label("Pilih suara"))

        voiceSpinner = Spinner(this)
        layout.addView(voiceSpinner)

        val generate = Button(this).apply {
            text = "GENERATE AUDIO WAV"
            setOnClickListener { generateAudio() }
        }
        layout.addView(generate)

        val preview = Button(this).apply {
            text = "PUTAR SUARA"
            setOnClickListener {
                val text = textInput.text.toString()
                if (text.isNotBlank() && initialized) {
                    tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "preview")
                }
            }
        }
        layout.addView(preview)

        val download = Button(this).apply {
            text = "DOWNLOAD WAV"
            setOnClickListener {
                if (audioFile?.exists() == true) {
                    saveAudio.launch("NaturalVOStudio.wav")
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
                initialized = true
                voices = tts.voices
                    ?.filter { it.locale.language == "id" ||
                               it.locale.language == "en" }
                    ?.sortedBy { it.name }
                    ?: emptyList()

                val names = voices.map {
                    "${it.name} (${it.locale.displayLanguage})"
                }

                voiceSpinner.adapter = ArrayAdapter(
                    this,
                    android.R.layout.simple_spinner_dropdown_item,
                    names
                )

                status.text =
                    if (voices.isEmpty()) "Suara belum tersedia."
                    else "Mesin suara siap. ${voices.size} pilihan tersedia."
            } else {
                status.text = "Mesin TTS gagal diaktifkan."
            }
        }
    }

    private fun generateAudio() {
        val text = textInput.text.toString().trim()

        if (!initialized || text.isEmpty()) {
            status.text = "Isi teks dan tunggu mesin suara siap."
            return
        }

        if (voices.isNotEmpty()) {
            tts.voice = voices[voiceSpinner.selectedItemPosition]
        }

        val file = File(cacheDir, "natural_vo.wav")
        audioFile = file
        status.text = "Sedang membuat audio..."

        tts.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(id: String) {}

                override fun onDone(id: String) {
                    runOnUiThread {
                        status.text = "Audio selesai dibuat. Silakan download WAV."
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
            status.text = "Gagal memulai proses TTS."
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
