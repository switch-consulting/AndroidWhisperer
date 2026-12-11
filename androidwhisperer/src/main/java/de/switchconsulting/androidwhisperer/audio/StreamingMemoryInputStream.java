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

import java.io.IOException;
import java.io.InputStream;

/**
 * An {@link InputStream} wrapper that reads from {@link MemoryBufferOutputStream}
 * and waits for more data to be written while the associated {@link AudioRecorder} is recording.
 *
 * @author Dirk Schnelle-Walka
 */
class StreamingMemoryInputStream extends InputStream {

    private final MemoryBufferOutputStream buffer;
    private final AudioRecorder recorder;
    private int readOffset = 0;

    /**
     * Constructs a new StreamingMemoryInputStream for the given buffer and recorder.
     *
     * @param buffer in-memory output stream buffer
     * @param recorder audio recorder instance generating the audio data
     */
    StreamingMemoryInputStream(@NonNull MemoryBufferOutputStream buffer,
                              @NonNull AudioRecorder recorder) {
        this.buffer = buffer;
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
            int count = buffer.read(readOffset, b, off, len);
            if (count > 0) {
                readOffset += count;
                return count;
            }

            synchronized (recorder) {
                if (!recorder.isRecording()) {
                    int finalCount = buffer.read(readOffset, b, off, len);
                    if (finalCount > 0) {
                        readOffset += finalCount;
                        return finalCount;
                    }
                    return -1;
                }
                try {
                    recorder.wait(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Streaming memory read interrupted", e);
                }
            }
        }
    }
}
