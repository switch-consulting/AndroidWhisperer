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

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for {@link PcmToFloatInputStream}.
 *
 * @author Dirk Schnelle-Walka
 */
public class PcmToFloatInputStreamTest {

    @Test
    public void convertZeroSample_returnsZeroFloatBytes() throws IOException {
        byte[] pcm16Data = new byte[]{0x00, 0x00}; // 0 short
        try (InputStream pcmStream = new ByteArrayInputStream(pcm16Data);
             InputStream floatStream = new PcmToFloatInputStream(pcmStream)) {
            byte[] floatBytes = new byte[4];
            int read = floatStream.read(floatBytes, 0, 4);
            assertEquals(4, read);

            float floatVal = ByteBuffer.wrap(floatBytes).order(ByteOrder.LITTLE_ENDIAN).getFloat();
            assertEquals(0.0f, floatVal, 1e-6f);
        }
    }

    @Test
    public void convertMinShortSample_returnsMinusOneFloatBytes() throws IOException {
        // -32768 in 16-bit PCM little endian is 0x00, 0x80
        byte[] pcm16Data = new byte[]{0x00, (byte) 0x80};
        try (InputStream pcmStream = new ByteArrayInputStream(pcm16Data);
             InputStream floatStream = new PcmToFloatInputStream(pcmStream)) {
            byte[] floatBytes = new byte[4];
            int read = floatStream.read(floatBytes, 0, 4);
            assertEquals(4, read);

            float floatVal = ByteBuffer.wrap(floatBytes).order(ByteOrder.LITTLE_ENDIAN).getFloat();
            assertEquals(-1.0f, floatVal, 1e-6f);
        }
    }

    @Test
    public void convertMaxShortSample_returnsNearOneFloatBytes() throws IOException {
        // 32767 in 16-bit PCM little endian is 0xFF, 0x7F
        byte[] pcm16Data = new byte[]{(byte) 0xFF, 0x7F};
        try (InputStream pcmStream = new ByteArrayInputStream(pcm16Data);
             InputStream floatStream = new PcmToFloatInputStream(pcmStream)) {
            byte[] floatBytes = new byte[4];
            int read = floatStream.read(floatBytes, 0, 4);
            assertEquals(4, read);

            float floatVal = ByteBuffer.wrap(floatBytes).order(ByteOrder.LITTLE_ENDIAN).getFloat();
            assertEquals(32767.0f / 32768.0f, floatVal, 1e-6f);
        }
    }

    @Test
    public void emptyPcmStream_returnsEof() throws IOException {
        byte[] pcm16Data = new byte[0];
        try (InputStream pcmStream = new ByteArrayInputStream(pcm16Data);
             InputStream floatStream = new PcmToFloatInputStream(pcmStream)) {
            assertEquals(-1, floatStream.read());
            assertEquals(-1, floatStream.read(new byte[4], 0, 4));
        }
    }

    @Test
    public void close_closesSourceStream() throws IOException {
        TestInputStream sourceStream = new TestInputStream(new byte[]{0, 0});
        PcmToFloatInputStream floatStream = new PcmToFloatInputStream(sourceStream);
        floatStream.close();
        assertTrue(sourceStream.isClosed);
    }

    private static class TestInputStream extends ByteArrayInputStream {
        boolean isClosed = false;

        TestInputStream(byte[] buf) {
            super(buf);
        }

        @Override
        public void close() throws IOException {
            isClosed = true;
            super.close();
        }
    }
}
