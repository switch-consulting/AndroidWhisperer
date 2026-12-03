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
import java.io.InputStream;
import java.io.OutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

/**
 * Unit tests for {@link MemoryAudioRecorder}.
 *
 * @author Dirk Schnelle-Walka
 */
public class MemoryAudioRecorderTest {

    @Test
    public void targetIsMemory() {
        AudioRecorder recorder = new MemoryAudioRecorder();
        assertEquals(RecordTarget.MEMORY, recorder.getRecordTarget());
        assertFalse(recorder.isRecording());
        assertNull(recorder.getOutputFile());
    }

    @Test
    public void getInputStream_beforeRecording_returnsEmptyStream() throws IOException {
        AudioRecorder recorder = new MemoryAudioRecorder();
        InputStream stream = recorder.getInputStream();
        assertNotNull(stream);
        assertEquals(-1, stream.read());
    }

    @Test
    public void getInputStream_usableWhileRecording() throws Exception {
        TestMemoryAudioRecorder recorder = new TestMemoryAudioRecorder();
        recorder.simulateStartRecording();

        InputStream stream = recorder.getInputStream();
        assertNotNull(stream);

        recorder.simulateWriteData(new byte[]{0x00, 0x40});

        byte[] floatBuffer = new byte[4];
        int readBytes = stream.read(floatBuffer, 0, 4);
        assertEquals(4, readBytes);

        recorder.simulateWriteData(new byte[]{0x00, 0x20});
        readBytes = stream.read(floatBuffer, 0, 4);
        assertEquals(4, readBytes);

        recorder.simulateStopRecording();
        assertEquals(-1, stream.read());
    }

    static class TestMemoryAudioRecorder extends MemoryAudioRecorder {
        private OutputStream os;
        private boolean recording = false;

        public void simulateStartRecording() {
            os = createOutputStream();
            recording = true;
        }

        public void simulateWriteData(byte[] data) throws IOException {
            os.write(data);
            notifyDataWritten();
        }

        public void simulateStopRecording() {
            recording = false;
            notifyDataWritten();
        }

        @Override
        public boolean isRecording() {
            return recording;
        }
    }
}
