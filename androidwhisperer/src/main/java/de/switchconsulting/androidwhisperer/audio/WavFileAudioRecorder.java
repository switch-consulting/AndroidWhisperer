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

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Audio recorder implementation targeting a physical file on disk formatted as a standard WAV file.
 *
 * @author Dirk Schnelle-Walka
 */
public class WavFileAudioRecorder extends AudioRecorder {

    private static final String TAG = "WavFileAudioRecorder";

    private File outputFile;

    /** Constructs a new WavFileAudioRecorder instance without an initial output file. */
    public WavFileAudioRecorder() {
    }

    /**
     * Constructs a new WavFileAudioRecorder instance with the specified output file.
     *
     * @param outputFile target file where WAV data will be written
     */
    public WavFileAudioRecorder(@NonNull File outputFile) {
        this.outputFile = outputFile;
    }

    /**
     * Constructs a new WavFileAudioRecorder instance with the specified directory and file name.
     *
     * @param outputDir directory to store the recorded file
     * @param fileName file name for the recorded WAV file
     */
    public WavFileAudioRecorder(@NonNull File outputDir, @NonNull String fileName) {
        this(new File(outputDir, fileName));
    }

    /** Sets the output file for recording. */
    public void setOutputFile(@Nullable File outputFile) {
        this.outputFile = outputFile;
    }

    /**
     * Starts recording audio into the specified WAV target file.
     *
     * @param outputFile target file where WAV data will be written
     * @throws IOException if AudioRecord fails to initialize or file cannot be prepared
     */
    public synchronized void startRecording(@NonNull File outputFile) throws IOException {
        setOutputFile(outputFile);
        startRecording();
    }

    /**
     * Starts recording audio into a file within the specified directory as WAV.
     *
     * @param outputDir directory to store the recorded file
     * @param fileName file name for the recorded WAV file
     * @throws IOException if AudioRecord fails to initialize or file cannot be prepared
     */
    public synchronized void startRecording(@NonNull File outputDir, @NonNull String fileName) throws IOException {
        startRecording(new File(outputDir, fileName));
    }

    /**
     * Alias for {@link #startRecording(File)} for WAV files.
     */
    public synchronized void startRecordingWav(@NonNull File outputFile) throws IOException {
        startRecording(outputFile);
    }

    /**
     * Alias for {@link #startRecording(File, String)} for WAV files.
     */
    public synchronized void startRecordingWav(@NonNull File outputDir, @NonNull String fileName) throws IOException {
        startRecording(outputDir, fileName);
    }

    @Override
    @NonNull
    protected OutputStream createOutputStream() throws IOException {
        if (outputFile == null) {
            throw new IOException("Output file not set.");
        }
        if (outputFile.exists() && !outputFile.delete()) {
            throw new IOException("Failed to delete existing output file: " + outputFile.getAbsolutePath());
        }
        FileOutputStream os = new FileOutputStream(outputFile);
        // Write placeholder 44-byte WAV header
        os.write(new byte[44]);
        return os;
    }

    @Override
    protected void onRecordingStopped() {
        if (outputFile != null && outputFile.exists()) {
            finalizeWavHeader(outputFile);
        }
    }

    private void finalizeWavHeader(File file) {
        long fileLength = file.length();
        int pcmDataLength = (int) Math.max(0, fileLength - 44);
        byte[] header = AudioUtils.buildWavHeader(pcmDataLength, SAMPLE_RATE, 1, 16);
        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(file, "rw")) {
            raf.seek(0);
            raf.write(header);
        } catch (IOException e) {
            Log.e(TAG, "Failed to write WAV header", e);
        }
    }

    @Override
    @NonNull
    public RecordTarget getRecordTarget() {
        return RecordTarget.WAV_FILE;
    }

    @Override
    @Nullable
    public File getOutputFile() {
        return outputFile;
    }

    @Override
    @NonNull
    public InputStream getInputStream() throws IOException {
        if (outputFile == null || !outputFile.exists()) {
            throw new IOException("Recorded WAV file does not exist.");
        }
        FileInputStream fis = new FileInputStream(outputFile);
        long skipped = 0;
        while (skipped < 44) {
            long s = fis.skip(44 - skipped);
            if (s <= 0) {
                if (fis.read() == -1) break;
                skipped++;
            } else {
                skipped += s;
            }
        }
        return new PcmToFloatInputStream(fis);
    }
}
