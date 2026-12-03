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

import java.io.OutputStream;

/**
 * An in-memory {@link OutputStream} that allows concurrent reading of written bytes from arbitrary offsets.
 *
 * @author Dirk Schnelle-Walka
 */
class MemoryBufferOutputStream extends OutputStream {

    private byte[] buf = new byte[1024];
    private int count = 0;

    MemoryBufferOutputStream() {
    }

    @Override
    public synchronized void write(int b) {
        ensureCapacity(count + 1);
        buf[count++] = (byte) b;
    }

    @Override
    public synchronized void write(@NonNull byte[] b, int off, int len) {
        if (len <= 0) {
            return;
        }
        ensureCapacity(count + len);
        System.arraycopy(b, off, buf, count, len);
        count += len;
    }

    public synchronized int read(int readOffset, @NonNull byte[] b, int off, int len) {
        if (readOffset >= count) {
            return 0;
        }
        int available = count - readOffset;
        int toRead = Math.min(len, available);
        System.arraycopy(buf, readOffset, b, off, toRead);
        return toRead;
    }

    public synchronized int size() {
        return count;
    }

    private void ensureCapacity(int minCapacity) {
        if (minCapacity > buf.length) {
            int newCapacity = Math.max(buf.length * 2, minCapacity);
            byte[] newBuf = new byte[newCapacity];
            System.arraycopy(buf, 0, newBuf, 0, count);
            buf = newBuf;
        }
    }
}
