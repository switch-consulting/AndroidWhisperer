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
 * Provides stream-based accessors to retrieve recorded audio as either raw 16-bit PCM bytes
 * or 32-bit IEEE 754 floating-point audio samples at 16 kHz mono.
 * </p>
 *
 * @author Dirk Schnelle-Walka
 */
public abstract class AudioRecorder {

    private static final String TAG = "AudioRecorder";
    public static final int SAMPLE_RATE = 16_000;
    public static final int CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO;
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
        byte[] data = new byte[512];
        try {
            if (activeOutputStream != null) {
                writeToStream(activeOutputStream, data);
            }
        } catch (IOException e) {
            Log.e(TAG, "Error writing audio data", e);
        } finally {
            closeQuietly(activeOutputStream);
            activeOutputStream = null;
        }
    }

    private void writeToStream(OutputStream os, byte[] data) throws IOException {
        while (isRecording) {
            int read = audioRecord.read(data, 0, data.length);
            if (read > 0) {
                os.write(data, 0, read);
            }
        }
    }

    /**
     * Stops the audio recording.
     */
    public synchronized void stopRecording() {
        if (!isRecording) {
            return;
        }

        isRecording = false;
        if (audioRecord != null) {
            try {
                audioRecord.stop();
                audioRecord.release();
            } catch (Exception e) {
                Log.e(TAG, "Error stopping AudioRecord", e);
            }
            audioRecord = null;
        }

        if (recordingThread != null) {
            try {
                recordingThread.join();
            } catch (InterruptedException e) {
                Log.e(TAG, "Recording thread interrupted", e);
            }
            recordingThread = null;
        }

        onRecordingStopped();

        Log.d(TAG, "Recording stopped.");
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

    /** Checks whether recording is currently active. */
    public boolean isRecording() {
        return isRecording;
    }

    /** Returns the active {@link RecordTarget}. */
    @NonNull
    public abstract RecordTarget getRecordTarget();

    /**
     * Returns the output file if recorded on disk, or null if recorded in memory.
     */
    @Nullable
    public abstract File getOutputFile();

    /**
     * Returns an {@link InputStream} containing raw 16-bit signed integer PCM audio frames
     * encoded in little-endian byte order at 16,000 Hz single-channel (mono).
     *
     * @return InputStream of PCM16 audio bytes
     * @throws IOException if obtaining the stream fails
     */
    @NonNull
    public abstract InputStream getPcmInputStream() throws IOException;

    /**
     * Returns an {@link InputStream} containing 32-bit IEEE 754 floating-point audio samples
     * encoded in little-endian byte order at 16,000 Hz single-channel (mono) in the range [-1.0, 1.0].
     *
     * @return InputStream of 32-bit float audio bytes
     * @throws IOException if obtaining the stream fails
     */
    @NonNull
    public InputStream getFloatInputStream() throws IOException {
        return new PcmToFloatInputStream(getPcmInputStream());
    }

    private static void closeQuietly(OutputStream os) {
        if (os != null) {
            try {
                os.close();
            } catch (IOException ignored) {
            }
        }
    }

    /**
     * Wraps a PCM 16-bit little-endian stream and produces a 32-bit IEEE 754 float little-endian stream.
     */
    private static class PcmToFloatInputStream extends InputStream {
        private final InputStream sourcePcm;
        private final byte[] floatBuffer = new byte[4];
        private int floatBufferPos = 4; // empty initially

        PcmToFloatInputStream(InputStream sourcePcm) {
            this.sourcePcm = sourcePcm;
        }

        @Override
        public int read() throws IOException {
            if (floatBufferPos < 4) {
                return floatBuffer[floatBufferPos++] & 0xFF;
            }

            int b1 = sourcePcm.read();
            if (b1 == -1) return -1;
            int b2 = sourcePcm.read();
            if (b2 == -1) return -1;

            short sample = decodePcm16Short(b1, b2);
            float floatVal = Math.max(-1.0f, Math.min(1.0f, sample / 32768.0f));
            encodeFloatToLittleEndianBytes(floatVal, floatBuffer);

            floatBufferPos = 1;
            return floatBuffer[0] & 0xFF;
        }

        private static short decodePcm16Short(int lowByte, int highByte) {
            return (short) ((highByte << 8) | (lowByte & 0xFF));
        }

        private static void encodeFloatToLittleEndianBytes(float floatVal, byte[] targetBuffer) {
            int bits = Float.floatToIntBits(floatVal);
            targetBuffer[0] = (byte) (bits & 0xFF);
            targetBuffer[1] = (byte) ((bits >> 8) & 0xFF);
            targetBuffer[2] = (byte) ((bits >> 16) & 0xFF);
            targetBuffer[3] = (byte) ((bits >> 24) & 0xFF);
        }

        @Override
        public int read(@NonNull byte[] b, int off, int len) throws IOException {
            if (off < 0 || len < 0 || len > b.length - off) throw new IndexOutOfBoundsException();
            if (len == 0) return 0;

            int count = 0;
            while (count < len) {
                int val = read();
                if (val == -1) {
                    return count == 0 ? -1 : count;
                }
                b[off + count] = (byte) val;
                count++;
            }
            return count;
        }

        @Override
        public void close() throws IOException {
            sourcePcm.close();
            super.close();
        }
    }
}
