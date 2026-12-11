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

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * An {@link InputStream} wrapper around {@link FileInputStream} that waits for more data to be written
 * while the associated {@link AudioRecorder} is recording.
 *
 * @author Dirk Schnelle-Walka
 */
class StreamingFileInputStream extends InputStream {

    private final FileInputStream fis;
    private final AudioRecorder recorder;

    /**
     * Constructs a new StreamingFileInputStream for the given file and recorder.
     *
     * @param file target file being written
     * @param recorder audio recorder instance generating the audio data
     * @throws IOException if the file input stream cannot be opened
     */
    StreamingFileInputStream(@NonNull File file, @NonNull AudioRecorder recorder) throws IOException {
        this.fis = new FileInputStream(file);
        this.recorder = recorder;
    }

    @Override
    public int read() throws IOException {
        byte[] b = new byte[1];
        int n = read(b, 0, 1);
        return (n == 1) ? (b[0] & 0xFF) : -1;
    }

    @Override
    public int read(@NonNull byte[] b, int off, int len) throws IOException {
        if (off < 0 || len < 0 || len > b.length - off) {
            throw new IndexOutOfBoundsException();
        }
        if (len == 0) {
            return 0;
        }

        while (true) {
            int count = fis.read(b, off, len);
            if (count > 0) {
                return count;
            }

            synchronized (recorder) {
                if (!recorder.isRecording()) {
                    return fis.read(b, off, len);
                }
                try {
                    recorder.wait(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Streaming file read interrupted", e);
                }
            }
        }
    }

    @Override
    public void close() throws IOException {
        fis.close();
        super.close();
    }
}
