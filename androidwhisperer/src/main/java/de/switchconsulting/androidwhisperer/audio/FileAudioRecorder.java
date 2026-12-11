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

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Audio recorder implementation targeting a physical file on disk as raw PCM16 audio.
 *
 * @author Dirk Schnelle-Walka
 */
public class FileAudioRecorder extends AudioRecorder {

    private File outputFile;

    /** Constructs a new FileAudioRecorder instance without an initial output file. */
    public FileAudioRecorder() {
    }

    /**
     * Constructs a new FileAudioRecorder instance with the specified output file.
     *
     * @param outputFile target file where PCM data will be written
     */
    public FileAudioRecorder(@NonNull File outputFile) {
        this.outputFile = outputFile;
    }

    /**
     * Constructs a new FileAudioRecorder instance with the specified directory and file name.
     *
     * @param outputDir directory to store the recorded file
     * @param fileName file name for the recorded file
     */
    public FileAudioRecorder(@NonNull File outputDir, @NonNull String fileName) {
        this(new File(outputDir, fileName));
    }

    /**
     * Sets the output file for recording.
     *
     * @param outputFile target file where PCM data will be written
     */
    public void setOutputFile(@Nullable File outputFile) {
        this.outputFile = outputFile;
    }

    /**
     * Starts recording audio into the specified target file.
     *
     * @param outputFile target file where PCM data will be written
     * @throws IOException if AudioRecord fails to initialize or file cannot be prepared
     */
    public synchronized void startRecording(@NonNull File outputFile) throws IOException {
        setOutputFile(outputFile);
        startRecording();
    }

    /**
     * Starts recording audio into a file within the specified directory.
     *
     * @param outputDir directory to store the recorded file
     * @param fileName file name for the recorded file
     * @throws IOException if AudioRecord fails to initialize or file cannot be prepared
     */
    public synchronized void startRecording(@NonNull File outputDir, @NonNull String fileName) throws IOException {
        startRecording(new File(outputDir, fileName));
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
        return new FileOutputStream(outputFile);
    }

    @Override
    @NonNull
    public RecordTarget getRecordTarget() {
        return RecordTarget.FILE;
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
            throw new IOException("Recorded PCM file does not exist.");
        }
        return new PcmToFloatInputStream(new StreamingFileInputStream(outputFile, this));
    }
}
