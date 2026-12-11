/*
 * Copyright 2026 Switch Consulting (https://switch-consulting.de/)
 *
 * Licensed under the MIT License (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://opensource.org/licenses/MIT
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package de.switchconsulting.androidwhisperer.audio;

import android.annotation.SuppressLint;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Abstract general-purpose Android audio recorder supporting various output targets
 * (e.g., in-memory RAM buffers, raw PCM disk files, or standard WAV files).
 * <p>
 * Provides stream-based access to retrieve recorded audio as 32-bit IEEE 754 floating-point
 * audio samples at 16 kHz mono suitable for Whisper.
 * </p>
 *
 * @author Dirk Schnelle-Walka
 */
public abstract class AudioRecorder {

    private static final String TAG = "AudioRecorder";
    /** Standard audio sample rate required by Whisper (16,000 Hz). */
    public static final int SAMPLE_RATE = 16_000;
    /** Mono channel input configuration. */
    public static final int CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO;
    /** 16-bit PCM linear encoding. */
    public static final int AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT;

    private AudioRecord audioRecord;
    private Thread recordingThread;
    private volatile boolean isRecording = false;
    private OutputStream activeOutputStream;

    /** Constructs a new AudioRecorder instance. */
    protected AudioRecorder() {
    }

    /**
     * Starts recording audio to the target configured in the concrete implementation.
     *
     * @throws IOException if AudioRecord fails to initialize or output target cannot be prepared
     */
    @SuppressLint({"MissingPermission", "ResultOfMethodCallIgnored"})
    public synchronized void startRecording() throws IOException {
        if (isRecording) {
            return;
        }

        activeOutputStream = createOutputStream();

        int bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT);
        if (bufferSize == AudioRecord.ERROR || bufferSize == AudioRecord.ERROR_BAD_VALUE) {
            bufferSize = SAMPLE_RATE * 2;
        }

        audioRecord = new AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSize * 2
        );

        if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
            closeQuietly(activeOutputStream);
            activeOutputStream = null;
            throw new IOException("AudioRecord initialization failed.");
        }

        audioRecord.startRecording();
        isRecording = true;

        recordingThread = new Thread(this::writeAudioData, "AudioRecorder Thread");
        recordingThread.start();
        Log.d(TAG, "Recording started (Target: " + getRecordTarget() + ").");
    }

    private void writeAudioData() {
        OutputStream os = activeOutputStream;
        byte[] data = new byte[512];
        try {
            if (os != null) {
                writeToStream(os, data);
            }
        } catch (IOException e) {
            Log.e(TAG, "Error writing audio data", e);
        } finally {
            closeQuietly(os);
            synchronized (this) {
                if (activeOutputStream == os) {
                    activeOutputStream = null;
                }
            }
            notifyDataWritten();
        }
    }

    private void writeToStream(OutputStream os, byte[] data) throws IOException {
        AudioRecord rec = audioRecord;
        while (isRecording && rec != null) {
            int read = rec.read(data, 0, data.length);
            if (read > 0) {
                os.write(data, 0, read);
                notifyDataWritten();
            }
        }
    }

    /**
     * Stops the audio recording.
     */
    public void stopRecording() {
        AudioRecord recordToStop;
        Thread threadToJoin;

        synchronized (this) {
            if (!isRecording) {
                return;
            }

            isRecording = false;
            notifyDataWritten();

            recordToStop = audioRecord;
            audioRecord = null;
            threadToJoin = recordingThread;
            recordingThread = null;
        }

        if (recordToStop != null) {
            try {
                recordToStop.stop();
                recordToStop.release();
            } catch (Exception e) {
                Log.e(TAG, "Error stopping AudioRecord", e);
            }
        }

        if (threadToJoin != null) {
            try {
                threadToJoin.join();
            } catch (InterruptedException e) {
                Log.e(TAG, "Recording thread interrupted", e);
                Thread.currentThread().interrupt();
            }
        }

        onRecordingStopped();

        Log.d(TAG, "Recording stopped.");
    }

    /**
     * Notifies threads waiting on this recorder that audio data has been written or recording state changed.
     */
    protected synchronized void notifyDataWritten() {
        notifyAll();
    }

    /**
     * Creates and returns the {@link OutputStream} where recorded audio data will be written.
     * Called during {@link #startRecording()}.
     *
     * @return OutputStream to receive audio bytes
     * @throws IOException if the output stream cannot be initialized
     */
    @NonNull
    protected abstract OutputStream createOutputStream() throws IOException;

    /**
     * Hook called after recording has stopped and thread joined.
     * Subclasses may override this to perform post-processing (e.g., finalizing WAV headers).
     */
    protected void onRecordingStopped() {
    }

    /**
     * Checks whether recording is currently active.
     *
     * @return true if recording is active, false otherwise
     */
    public boolean isRecording() {
        return isRecording;
    }

    /**
     * Returns the active {@link RecordTarget}.
     *
     * @return record target enum
     */
    @NonNull
    public abstract RecordTarget getRecordTarget();

    /**
     * Returns the output file if recorded on disk, or null if recorded in memory.
     *
     * @return output file or null
     */
    @Nullable
    public abstract File getOutputFile();

    /**
     * Returns an {@link InputStream} containing 32-bit IEEE 754 floating-point audio samples
     * encoded in little-endian byte order at 16,000 Hz single-channel (mono) in the range [-1.0, 1.0].
     *
     * @return InputStream of 32-bit float audio bytes
     * @throws IOException if obtaining the stream fails
     */
    @NonNull
    public abstract InputStream getInputStream() throws IOException;

    private static void closeQuietly(OutputStream os) {
        if (os != null) {
            try {
                os.close();
            } catch (IOException ignored) {
            }
        }
    }
}
