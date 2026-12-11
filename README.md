# AndroidWhisperer

**AndroidWhisperer** is an Android library that provides a high-level, idiomatic Java and Kotlin API wrapping `whisper.cpp` for fast, local, on-device speech-to-text inference on Android.

## Goals & Features

- **Local & Offline Speech Recognition**: Run OpenAI's Whisper models locally on Android devices without server dependencies or cloud latency.
- **Ready-to-Use with Pre-Compiled Binaries**: Bundles pre-compiled native `whisper.cpp` engines optimized for **64-bit architectures** (`arm64-v8a` and `x86_64`). *Note: 32-bit architectures (`armeabi-v7a`, `x86`) are excluded as Whisper relies heavily on 64-bit ARM NEON/SIMD optimizations.* No native compilation or NDK is required for app developers.
- **Asynchronous Execution & Coroutines Support**: Non-blocking background transcription using `CompletableFuture` (Java) and seamless Kotlin `Coroutines` (`Dispatchers.Default`), complete with real-time segment and progress callbacks (`TranscriptionListener`).
- **Streaming Interface & Microphone Recorders**: Stream-based transcription via `InputStream` and built-in hardware `AudioRecorder` implementations (`MemoryAudioRecorder`, `FileAudioRecorder`, `WavFileAudioRecorder`) for live microphone recording.
- **Built-in Model Management**: Easily download, verify, and manage quantized GGML models ready-to-use via `ModelManager` and `WhisperModel`.
- **Language Auto-Detection**: Detect spoken languages directly from PCM sample arrays.
- **Timestamp & Pause Analysis**: Extract segment-level and token-level timestamps, as well as automatic pause/silence analysis between speech segments or tokens.
- **Audio Utilities**: Built-in WAV parser and PCM converter/resampler (`AudioUtils`) converting PCM16/float audio to 16 kHz mono float PCM required by Whisper.

---

## Installation & Setup

### Requirements

- **Android SDK API 24** (Android 7.0) or higher
- **Java 17** source/target compatibility
- **Android NDK**: *Only required if you are building the library or native C++ from source.* Regular app consumers do **not** need the NDK installed.

### Gradle Dependency

#### From Maven Central

In your `settings.gradle` (or root `build.gradle`), ensure Maven Central is declared:

```groovy
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
```

Then add the dependency to your app module's `build.gradle`:

```groovy
dependencies {
    implementation 'de.switch-consulting:androidwhisperer:0.2.0'
}
```

#### Project / Submodule Dependency

Alternatively, if including the project source directly, include the `:androidwhisperer` module in `settings.gradle`:

```groovy
include ':androidwhisperer'
```

And in your app module's `build.gradle`:

```groovy
dependencies {
    implementation project(':androidwhisperer')
}
```

---

## 1. Engine Initialization & Model Management

The library provides built-in model management via `ModelManager` and `WhisperModel` that automatically downloads, verifies, and initializes quantized GGML model binaries hosted on Hugging Face:

| Constant | Variant | Approx. Disk Size | Languages | Recommended Purpose & Performance |
| :--- | :--- | :--- | :--- | :--- |
| `WhisperModel.TINY` | `tiny` | ~75 MB | Multilingual (99+ langs) | Fastest on-device inference, minimal RAM/disk footprint; ideal for lower-end devices or quick commands. |
| `WhisperModel.TINY_EN` | `tiny.en` | ~75 MB | English only | Optimized English model with speed matching `tiny` and higher English accuracy. |
| `WhisperModel.BASE` | `base` | ~142 MB | Multilingual (99+ langs) | **Recommended default**: Great trade-off between speed, memory usage, and transcription accuracy. |
| `WhisperModel.BASE_EN` | `base.en` | ~142 MB | English only | Better English accuracy than `tiny.en` while remaining very fast on modern smartphones. |
| `WhisperModel.SMALL` | `small` | ~465 MB | Multilingual (99+ langs) | Substantially higher accuracy for complex audio, accents, and diverse vocabularies; requires more RAM and CPU/GPU. |
| `WhisperModel.SMALL_EN` | `small.en` | ~465 MB | English only | High-accuracy transcription tailored strictly for English speech. |
| `WhisperModel.MEDIUM` | `medium` | ~1.5 GB | Multilingual (99+ langs) | High accuracy; recommended only for modern flagship devices with ample RAM and storage. |
| `WhisperModel.MEDIUM_EN` | `medium.en` | ~1.5 GB | English only | English-only counterpart of `medium`. |
| `WhisperModel.LARGE` | `large` | ~2.9 GB | Multilingual (99+ langs) | Maximum Whisper accuracy; very demanding on mobile resources. |

*For working Java and Kotlin code snippets, see [1. Initialize the Engine](#1-initialize-the-engine) under Code Examples below.*

---

## 2. Audio Preparation & Transcription Options

Transcription behavior, language detection, CPU threading, and pause/silence analysis can be customized using `AndroidWhispererOptions`. Audio files or raw PCM buffers are resampled and normalized to 16 kHz mono float PCM required by Whisper using `AudioUtils`.

| Option / Method | Description | Default Value |
| :--- | :--- | :--- |
| `withPauseMode(PauseMode)` | Mode for analyzing pauses/silence (`NONE`, `SEGMENT`, `TOKEN`, `BOTH`). | `PauseMode.BOTH` |
| `withSegmentPauseThresholdMs(long)` | Minimum duration in milliseconds to detect an inter-segment pause. | `300` |
| `withTokenPauseThresholdMs(long)` | Minimum duration in milliseconds to detect an inter-token pause. | `100` |
| `withLocale(Locale)` | Preselected language locale (e.g., `Locale.ENGLISH`, `Locale.GERMAN`), or `AndroidWhispererOptions.LOCALE_AUTO_DETECT` (`null`) for language auto-detection. | `AndroidWhispererOptions.LOCALE_AUTO_DETECT` (`null`) |
| `withThreads(int)` | Number of CPU threads used for native inference execution. | `4` |
| `withStrategy(SamplingStrategy)` | Sampling strategy (`SamplingStrategy.GREEDY` for fast decoding, `SamplingStrategy.BEAM_SEARCH` for higher accuracy). | `SamplingStrategy.GREEDY` |
| `withTranslate(boolean)` | Whether to translate spoken audio in any supported language directly into English text. | `false` |

*For working Java and Kotlin code snippets, see [2. Audio Preparation & Transcription (WAV / Samples / Bytes)](#2-audio-preparation--transcription-wav--samples--bytes) under Code Examples below.*

---

## 3. Real-Time Streaming Audio & AudioRecorder

AndroidWhisperer provides a streaming audio interface that allows transcribing audio directly from an `InputStream` on-the-fly or in real time, avoiding the need to buffer complete WAV files into memory upfront.

### How the Streaming Interface Works

When calling `whisperer.transcribe(InputStream)` or `whisperer.transcribeAsync(InputStream)`, audio data is continuously read from the stream as 32-bit float PCM samples.

Under the hood, the library uses specialized stream implementations for live recording:
- **`StreamingFileInputStream`**: Used by file-backed recorders to stream audio from a physical file as it is being written.
- **`StreamingMemoryInputStream`**: Used by in-memory recorders to stream audio from a dynamic RAM buffer as it is captured.

While `AudioRecorder` is actively recording (`isRecording() == true`), these input streams wait for new audio data captured from the microphone thread. Whenever new PCM samples are written, the recorder notifies waiting stream readers (`notifyDataWritten()`), piping audio into the native transcription engine. When recording stops (`recorder.stopRecording()`), the stream drains all remaining bytes and signals end-of-file (`-1`).

### AudioRecorder Functionality & Implementations

The `AudioRecorder` abstract base class handles Android hardware microphone capture using `android.media.AudioRecord`, pre-configured specifically for Whisper:
- **Sample Rate**: 16,000 Hz (`AudioRecorder.SAMPLE_RATE`)
- **Channel Configuration**: Mono (`AudioFormat.CHANNEL_IN_MONO`)
- **Audio Format**: 16-bit linear PCM (`AudioFormat.ENCODING_PCM_16BIT`)

The library includes three concrete `AudioRecorder` implementations:

| Recorder Class | Output Target | Description & Best Use Case |
| :--- | :--- | :--- |
| `MemoryAudioRecorder` | In-memory RAM buffer | Captures audio directly into memory (`MemoryBufferOutputStream`) with zero disk I/O. Ideal for low-latency live speech capture and privacy-conscious apps. |
| `FileAudioRecorder` | Raw PCM file on disk | Writes raw 16-bit PCM audio directly to a specified `File`. Useful when storing raw PCM data for custom processing. |
| `WavFileAudioRecorder` | Standard WAV file on disk | Writes a standard RIFF WAV file with a 44-byte header automatically finalized when recording stops (`startRecordingWav(...)`). Best when audio files must be saved and played back later. |

Calling `recorder.getInputStream()` on any `AudioRecorder` instance returns an `InputStream` emitting 32-bit IEEE float PCM samples normalized to `[-1.0, 1.0]` at 16 kHz mono, ready to be passed directly to `whisperer.transcribe(...)` or `whisperer.transcribeAsync(...)`.

*For working Java and Kotlin code snippets, see [3. Real-Time Streaming Audio & AudioRecorder](#3-real-time-streaming-audio--audiorecorder) under Code Examples below.*

---

## Code Examples

### 1. Initialize the Engine

<details>
<summary><b>Java Example</b></summary>

```java
import de.switchconsulting.androidwhisperer.AndroidWhisperer;
import de.switchconsulting.androidwhisperer.ModelManager;
import de.switchconsulting.androidwhisperer.ModelDownloadListener;
import de.switchconsulting.androidwhisperer.WhisperModel;
import java.io.File;

AndroidWhisperer whisperer = new AndroidWhisperer();

// Asynchronously download or ensure a model (e.g. WhisperModel.BASE or WhisperModel.TINY)
ModelManager.ensureModelAsync(context, WhisperModel.BASE, new ModelDownloadListener() {
    @Override
    public void onSuccess(File modelFile) {
        // Model file is downloaded and ready for use
        whisperer.init(context, WhisperModel.BASE);
    }

    @Override
    public void onProgress(long bytesDownloaded, long totalBytes) {
        // Download progress updates
    }

    @Override
    public void onError(Exception error) {
        // Handle error
    }
});
```

</details>

<details>
<summary><b>Kotlin Example</b></summary>

```kotlin
import android.content.Context
import de.switchconsulting.androidwhisperer.AndroidWhisperer
import de.switchconsulting.androidwhisperer.ModelDownloadListener
import de.switchconsulting.androidwhisperer.ModelManager
import de.switchconsulting.androidwhisperer.WhisperModel
import java.io.File
import suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

val whisperer = AndroidWhisperer()

// Option A: Callback-based model download
ModelManager.ensureModelAsync(context, WhisperModel.BASE, object : ModelDownloadListener {
    override fun onSuccess(modelFile: File) {
        // Initialize native engine when model file is ready
        whisperer.init(context, WhisperModel.BASE)
    }

    override fun onProgress(bytesDownloaded: Long, totalBytes: Long) {
        val progress = if (totalBytes > 0) (bytesDownloaded * 100 / totalBytes).toInt() else 0
        println("Download progress: $progress%")
    }

    override fun onError(error: Exception) {
        error.printStackTrace()
    }
})

// Option B: Coroutine Suspending Function (Idiomatic Kotlin)
suspend fun ensureModel(context: Context, model: WhisperModel): File =
    suspendCancellableCoroutine { continuation ->
        ModelManager.ensureModelAsync(context, model, object : ModelDownloadListener {
            override fun onSuccess(modelFile: File) = continuation.resume(modelFile)
            override fun onProgress(bytesDownloaded: Long, totalBytes: Long) {}
            override fun onError(error: Exception) = continuation.resumeWithException(error)
        })
    }
```

</details>

### 2. Audio Preparation & Transcription (WAV / Samples / Bytes)

<details>
<summary><b>Java Example</b></summary>

```java
import de.switchconsulting.androidwhisperer.AndroidWhispererOptions;
import de.switchconsulting.androidwhisperer.PauseMode;
import de.switchconsulting.androidwhisperer.audio.AudioUtils;
import de.switchconsulting.androidwhisperer.model.TranscriptionResult;
import de.switchconsulting.androidwhisperer.model.SegmentResult;
import de.switchconsulting.androidwhisperer.model.PauseSegment;
import java.io.File;
import java.io.InputStream;
import java.util.Locale;

// Load a 16-bit WAV file or convert raw PCM16 bytes
float[] samples = AudioUtils.readWav(new File("/path/to/audio.wav"));

// Transcribe from InputStream or byte[] (WAV or raw PCM16)
InputStream inputStream = ...;
TranscriptionResult streamResult = whisperer.transcribe(inputStream);

byte[] pcmOrWavBytes = ...;
TranscriptionResult bytesResult = whisperer.transcribe(pcmOrWavBytes);

// Synchronous Transcribe with float samples
TranscriptionResult result = whisperer.transcribe(samples);
Locale language = result.getLanguage(); // java.util.Locale (or null if none)
System.out.println("Language: " + language);
System.out.println("Text: " + result.getText());

// Transcribe with custom options using fluent chaining
AndroidWhispererOptions options = AndroidWhispererOptions.defaults()
    .withPauseMode(PauseMode.BOTH)
    .withSegmentPauseThresholdMs(300)
    .withTokenPauseThresholdMs(100)
    .withLocale(Locale.ENGLISH);

TranscriptionResult resultWithOptions = whisperer.transcribe(pcmOrWavBytes, options);

// Asynchronous Transcribe (CompletableFuture) with InputStream or byte[]
whisperer.transcribeAsync(inputStream).thenAccept(asyncResult -> {
    System.out.println("Async Text: " + asyncResult.getText());
}).exceptionally(ex -> {
    ex.printStackTrace();
    return null;
});

// Access segment-level details & detected pauses
for (SegmentResult segment : result.getSegments()) {
    System.out.println(String.format("[%d ms - %d ms]: %s",
            segment.getStartMs(), segment.getEndMs(), segment.getText()));
}

// Language auto-detection
String lang = whisperer.detectLanguage(samples);

// Cleanup
whisperer.close();
```

</details>

<details>
<summary><b>Kotlin Example</b></summary>

```kotlin
import de.switchconsulting.androidwhisperer.AndroidWhispererOptions
import de.switchconsulting.androidwhisperer.audio.AudioUtils
import de.switchconsulting.androidwhisperer.PauseMode
import de.switchconsulting.androidwhisperer.model.PauseSegment
import java.io.File
import java.util.Locale

// Load WAV audio (automatically resampled & normalized to 16 kHz mono float)
val samples = AudioUtils.readWav(File("/path/to/audio.wav"))

// Or convert raw PCM bytes from an AudioRecord buffer:
// val samples = AudioUtils.fromPcm16(pcmBytes, sampleRate = 44100, channels = 2)

// Run transcription (best called on a background thread/coroutine dispatcher)
val result = whisperer.transcribe(samples)

// Transcribe with custom options using fluent chaining
val options = AndroidWhispererOptions.defaults()
    .withPauseMode(PauseMode.BOTH)
    .withSegmentPauseThresholdMs(300)
    .withTokenPauseThresholdMs(100)
    .withLocale(Locale.ENGLISH)

val resultWithOptions = whisperer.transcribe(samples, options)

println("Detected Language: ${result.language}")
println("Full Text: ${result.text}")

// Inspect segments with timestamps
result.segments.forEach { segment ->
    println("[${segment.startMs} ms - ${segment.endMs} ms]: ${segment.text}")
}

// Inspect silence/pause intervals from items
result.items.filterIsInstance<PauseSegment>().forEach { pause ->
    println("Pause of ${pause.durationMs} ms at ${pause.startMs} ms")
}

// Detect language standalone
val detectedLang = whisperer.detectLanguage(samples)
println("Detected language: $detectedLang")

// Always close the engine when done to free native memory
whisperer.close()
```

</details>

### 3. Real-Time Streaming Audio & AudioRecorder

<details>
<summary><b>Java Streaming Example</b></summary>

```java
import de.switchconsulting.androidwhisperer.AndroidWhisperer;
import de.switchconsulting.androidwhisperer.TranscriptionListener;
import de.switchconsulting.androidwhisperer.TranscriptionException;
import de.switchconsulting.androidwhisperer.audio.AudioRecorder;
import de.switchconsulting.androidwhisperer.audio.MemoryAudioRecorder;
import de.switchconsulting.androidwhisperer.model.SegmentResult;
import java.io.InputStream;

// 1. Instantiate an AudioRecorder (e.g. MemoryAudioRecorder for in-memory buffer)
AudioRecorder recorder = new MemoryAudioRecorder();

// 2. Start recording microphone audio
recorder.startRecording();

// 3. (Optional) Register a listener for real-time segment feedback
whisperer.addListener(new TranscriptionListener() {
    @Override
    public void onNewSegment(SegmentResult segment, String accumulatedTranscript) {
        System.out.println("Live segment: " + segment.getText());
        System.out.println("Accumulated text: " + accumulatedTranscript);
    }

    @Override
    public void onProgress(int progressPercent) {
        System.out.println("Progress: " + progressPercent + "%");
    }

    @Override
    public void onError(TranscriptionException exception) {
        exception.printStackTrace();
    }
});

// 4. Stop recording when user finishes speaking
recorder.stopRecording();

// 5. Obtain the streaming InputStream from the recorder
InputStream audioStream = recorder.getInputStream();

// 6. Transcribe the audio stream asynchronously
whisperer.transcribeAsync(audioStream)
    .thenAccept(result -> {
        System.out.println("Streaming transcript: " + result.getText());
    })
    .exceptionally(ex -> {
        ex.printStackTrace();
        return null;
    });
```

</details>

<details>
<summary><b>Kotlin Streaming Example</b></summary>

```kotlin
import de.switchconsulting.androidwhisperer.AndroidWhisperer
import de.switchconsulting.androidwhisperer.TranscriptionListener
import de.switchconsulting.androidwhisperer.TranscriptionException
import de.switchconsulting.androidwhisperer.audio.MemoryAudioRecorder
import de.switchconsulting.androidwhisperer.model.SegmentResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// 1. Instantiate an AudioRecorder (e.g., MemoryAudioRecorder or WavFileAudioRecorder)
val recorder = MemoryAudioRecorder()

// 2. Start recording microphone audio
recorder.startRecording()

// 3. (Optional) Register a listener for real-time segment updates
whisperer.addListener(object : TranscriptionListener {
    override fun onNewSegment(segment: SegmentResult, accumulatedTranscript: String) {
        println("Live segment: ${segment.text}")
        println("Current transcript: $accumulatedTranscript")
    }

    override fun onProgress(progressPercent: Int) {
        println("Progress: $progressPercent%")
    }

    override fun onError(exception: TranscriptionException) {
        exception.printStackTrace()
    }
})

// 4. Stop recording when user finishes speaking
recorder.stopRecording()

// 5. Obtain the streaming InputStream
val audioStream = recorder.getInputStream()

// 6. Transcribe the streaming input (offloaded to background thread/coroutine)
val result = withContext(Dispatchers.Default) {
    whisperer.transcribe(audioStream)
}
println("Final Transcript: ${result.text}")
```

</details>

---

## Upstream Synchronization

This project includes `whisper.cpp` as a Git submodule located at `androidwhisperer/src/main/cpp/whisper.cpp`.

To initialize and update `whisper.cpp` to the latest upstream release:

```bash
git submodule update --init --remote androidwhisperer/src/main/cpp/whisper.cpp
```

Or checkout a specific tag:

```bash
cd androidwhisperer/src/main/cpp/whisper.cpp
git checkout v1.7.1
```

---

## License & Third-Party Notices

**AndroidWhisperer** is released under the [MIT License](LICENSE).

### Third-Party Libraries & Licenses

- **`whisper.cpp`**: MIT License (Copyright © The ggml authors). Included as a Git submodule at `androidwhisperer/src/main/cpp/whisper.cpp`.
- **OpenAI Whisper**: MIT License (Copyright © OpenAI).
- **Java Native Access (JNA)**: Apache License 2.0 / LGPL v2.1.
