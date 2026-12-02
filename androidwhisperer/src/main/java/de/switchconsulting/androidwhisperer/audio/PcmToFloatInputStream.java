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
 * Wraps a PCM 16-bit signed little-endian input stream and produces
 * a 32-bit IEEE 754 floating-point little-endian input stream in the range [-1.0, 1.0].
 *
 * @author Dirk Schnelle-Walka
 */
class PcmToFloatInputStream extends InputStream {

    private final InputStream sourcePcm;
    private final byte[] floatBuffer = new byte[4];
    private int floatBufferPos = 4; // empty initially

    /**
     * Constructs a new {@code PcmToFloatInputStream} wrapping the specified source PCM stream.
     *
     * @param sourcePcm raw 16-bit PCM little-endian source stream
     */
    PcmToFloatInputStream(@NonNull InputStream sourcePcm) {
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
