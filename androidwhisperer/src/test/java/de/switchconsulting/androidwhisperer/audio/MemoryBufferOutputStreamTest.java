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

import java.io.IOException;

import static org.junit.Assert.assertEquals;

/**
 * Unit tests for {@link MemoryBufferOutputStream}.
 *
 * @author Dirk Schnelle-Walka
 */
public class MemoryBufferOutputStreamTest {

    @Test
    public void writeAndReadFromBuffer() throws IOException {
        MemoryBufferOutputStream out = new MemoryBufferOutputStream();
        assertEquals(0, out.size());

        byte[] input = new byte[]{1, 2, 3, 4, 5};
        out.write(input);
        assertEquals(5, out.size());

        byte[] readBuffer = new byte[3];
        int readCount = out.read(0, readBuffer, 0, 3);
        assertEquals(3, readCount);
        assertEquals(1, readBuffer[0]);
        assertEquals(2, readBuffer[1]);
        assertEquals(3, readBuffer[2]);

        readCount = out.read(3, readBuffer, 0, 3);
        assertEquals(2, readCount);
        assertEquals(4, readBuffer[0]);
        assertEquals(5, readBuffer[1]);

        readCount = out.read(5, readBuffer, 0, 3);
        assertEquals(0, readCount);
    }

    @Test
    public void bufferExpandsCapacityOnLargeWrites() throws IOException {
        MemoryBufferOutputStream out = new MemoryBufferOutputStream();
        byte[] largeChunk = new byte[2048];
        for (int i = 0; i < largeChunk.length; i++) {
            largeChunk[i] = (byte) (i % 128);
        }
        out.write(largeChunk);
        assertEquals(2048, out.size());

        byte[] readBack = new byte[2048];
        int readCount = out.read(0, readBack, 0, 2048);
        assertEquals(2048, readCount);
        assertEquals(largeChunk[100], readBack[100]);
    }
}
