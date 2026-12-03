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

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/**
 * Unit tests for {@link WavFileAudioRecorder}.
 *
 * @author Dirk Schnelle-Walka
 */
public class WavFileAudioRecorderTest {

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void returnsTargetFile() {
        File file = new File(temporaryFolder.getRoot(), "test.wav");
        WavFileAudioRecorder recorder = new WavFileAudioRecorder();
        try {
            recorder.startRecordingWav(file);
        } catch (Exception ignored) {
        }
        assertEquals(RecordTarget.WAV_FILE, recorder.getRecordTarget());
        assertEquals(file, recorder.getOutputFile());
        recorder.stopRecording();
    }

    @Test
    public void getInputStream_usableWhileRecording() throws Exception {
        File file = new File(temporaryFolder.getRoot(), "stream_test.wav");
        TestWavFileAudioRecorder recorder = new TestWavFileAudioRecorder(file);
        recorder.simulateStartRecording();

        InputStream stream = recorder.getInputStream();
        assertNotNull(stream);

        recorder.simulateWriteData(new byte[]{0x00, 0x40});

        byte[] floatBuffer = new byte[4];
        int readBytes = stream.read(floatBuffer, 0, 4);
        assertEquals(4, readBytes);

        recorder.simulateStopRecording();
        assertEquals(-1, stream.read());

        // Test post-recording getInputStream
        InputStream postStream = recorder.getInputStream();
        assertNotNull(postStream);
        assertEquals(4, postStream.read(floatBuffer, 0, 4));
        assertEquals(-1, postStream.read());
    }

    static class TestWavFileAudioRecorder extends WavFileAudioRecorder {
        private OutputStream os;
        private boolean recording = false;

        public TestWavFileAudioRecorder(File file) {
            super(file);
        }

        public void simulateStartRecording() throws IOException {
            os = createOutputStream();
            recording = true;
        }

        public void simulateWriteData(byte[] data) throws IOException {
            os.write(data);
            os.flush();
            notifyDataWritten();
        }

        public void simulateStopRecording() throws IOException {
            recording = false;
            if (os != null) os.close();
            onRecordingStopped();
            notifyDataWritten();
        }

        @Override
        public boolean isRecording() {
            return recording;
        }
    }
}
