package ke.co.afyareport.whisper

import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer
import java.io.ByteArrayOutputStream
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.IntBuffer
import java.nio.channels.FileChannel
import kotlin.math.min

/** Whisper TFLite, as in WhisperGhost: log-mel front end, then signature-based decoding to tokens. */
class WhisperModel {
    private val util = WhisperUtil()
    private var interpreter: Interpreter? = null

    fun load(modelPath: String, vocabPath: String) {
        val mapped: ByteBuffer = FileInputStream(modelPath).channel.use { it.map(FileChannel.MapMode.READ_ONLY, 0, it.size()) }
        val options = Interpreter.Options()
        options.setUseXNNPACK(false)
        options.setNumThreads(Runtime.getRuntime().availableProcessors().coerceAtLeast(1))
        options.setCancellable(true)
        interpreter = Interpreter(mapped, options)
        check(util.loadFiltersAndVocab(true, vocabPath)) { "The vocabulary file could not be read." }
    }

    fun close() {
        interpreter?.let { runCatching { it.setCancelled(true) }; runCatching { it.close() } }
        interpreter = null
    }

    /** [samples] are mono 16 kHz floats in -1..1 and at most 30 seconds. [languageToken] 50259 is English. */
    @Synchronized
    fun transcribe(samples: FloatArray, languageToken: Int): String {
        val interp = interpreter ?: error("The voice model is not loaded.")
        val fixed = WhisperUtil.WHISPER_SAMPLE_RATE * WhisperUtil.WHISPER_CHUNK_SIZE
        val input = FloatArray(fixed)
        val n = min(samples.size, fixed)
        System.arraycopy(samples, 0, input, 0, n)
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val mel = util.getMelSpectrogram(input, input.size, n, cores)
        return infer(interp, mel, languageToken)
    }

    private fun infer(interp: Interpreter, mel: FloatArray, languageToken: Int): String {
        val inputTensor = interp.getInputTensor(0)
        val outputTensor = interp.getOutputTensor(0)
        val outputBuffer = TensorBuffer.createFixedSize(outputTensor.shape(), DataType.FLOAT32)

        val shape = inputTensor.shape()
        val inputBuffer = ByteBuffer.allocateDirect(shape[0] * shape[1] * shape[2] * 4).order(ByteOrder.nativeOrder())
        for (f in mel) inputBuffer.putFloat(f)

        val keys = interp.signatureKeys.toList()
        var key = "serving_default"
        if ("serving_transcribe_lang" in keys && languageToken != -1) key = "serving_transcribe_lang"
        else if ("serving_transcribe" in keys) key = "serving_transcribe"

        val inputs = interp.getSignatureInputs(key)
        val inputMap = HashMap<String, Any>()
        inputMap[inputs[0]] = inputBuffer
        if (key == "serving_transcribe_lang") {
            val lang = IntBuffer.allocate(1)
            lang.put(languageToken)
            lang.rewind()
            inputMap[inputs[1]] = lang
        }
        val outputs = interp.getSignatureOutputs(key)
        val outputMap = HashMap<String, Any>()
        outputMap[outputs[0]] = outputBuffer.buffer
        interp.runSignature(inputMap, outputMap, key)

        val eot = util.tokenEOT
        val bytes = ByteArrayOutputStream()
        for (token in outputBuffer.intArray) {
            if (token == eot) break
            if (token < eot) util.getWordFromToken(token)?.let { bytes.write(it) }
        }
        return bytes.toString("UTF-8").trim()
    }
}
