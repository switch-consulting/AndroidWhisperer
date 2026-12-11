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

    /**
     * Sets the output file for recording.
     *
     * @param outputFile target file where WAV data will be written
     */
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
     *
     * @param outputFile target file where WAV data will be written
     * @throws IOException if AudioRecord fails to initialize or file cannot be prepared
     */
    public synchronized void startRecordingWav(@NonNull File outputFile) throws IOException {
        startRecording(outputFile);
    }

    /**
     * Alias for {@link #startRecording(File, String)} for WAV files.
     *
     * @param outputDir directory to store the recorded file
     * @param fileName file name for the recorded WAV file
     * @throws IOException if AudioRecord fails to initialize or file cannot be prepared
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
        byte[] header = buildWavHeader(pcmDataLength);
        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(file, "rw")) {
            raf.seek(0);
            raf.write(header);
        } catch (IOException e) {
            Log.e(TAG, "Failed to write WAV header", e);
        }
    }

    private static byte[] buildWavHeader(int pcmDataLength) {
        int totalDataLen = pcmDataLength + 36;

        byte[] header = new byte[44];
        header[0] = 'R';
        header[1] = 'I';
        header[2] = 'F';
        header[3] = 'F';
        header[4] = (byte) (totalDataLen & 0xff);
        header[5] = (byte) ((totalDataLen >> 8) & 0xff);
        header[6] = (byte) ((totalDataLen >> 16) & 0xff);
        header[7] = (byte) ((totalDataLen >> 24) & 0xff);
        header[8] = 'W';
        header[9] = 'A';
        header[10] = 'V';
        header[11] = 'E';
        header[12] = 'f';
        header[13] = 'm';
        header[14] = 't';
        header[15] = ' ';
        header[16] = 16;
        header[17] = 0;
        header[18] = 0;
        header[19] = 0; // Subchunk1Size = 16
        header[20] = 1;
        header[21] = 0; // AudioFormat = 1 (PCM)
        header[22] = 1;
        header[23] = 0; // Channels = 1 (mono)
        header[24] = (byte) 0x80;
        header[25] = 0x3E;
        header[26] = 0;
        header[27] = 0; // SampleRate = 16000
        header[28] = 0;
        header[29] = 0x7D;
        header[30] = 0;
        header[31] = 0; // ByteRate = 32000
        header[32] = 2;
        header[33] = 0; // BlockAlign = 2 (1 channel * 2 bytes/sample)
        header[34] = 16;
        header[35] = 0; // BitsPerSample = 16
        header[36] = 'd';
        header[37] = 'a';
        header[38] = 't';
        header[39] = 'a';
        header[40] = (byte) (pcmDataLength & 0xff);
        header[41] = (byte) ((pcmDataLength >> 8) & 0xff);
        header[42] = (byte) ((pcmDataLength >> 16) & 0xff);
        header[43] = (byte) ((pcmDataLength >> 24) & 0xff);
        return header;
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
        InputStream fis = new StreamingFileInputStream(outputFile, this);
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
