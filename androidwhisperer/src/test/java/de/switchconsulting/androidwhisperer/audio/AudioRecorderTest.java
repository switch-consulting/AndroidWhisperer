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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

/**
 * Unit tests for {@link AudioRecorder} implementations.
 *
 * @author Dirk Schnelle-Walka
 */
public class AudioRecorderTest {

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void memoryAudioRecorder_targetIsMemory() {
        AudioRecorder recorder = new MemoryAudioRecorder();
        assertEquals(RecordTarget.MEMORY, recorder.getRecordTarget());
        assertFalse(recorder.isRecording());
        assertNull(recorder.getOutputFile());
    }

    @Test
    public void getPcmInputStream_beforeRecording_returnsEmptyStream() throws IOException {
        AudioRecorder recorder = new MemoryAudioRecorder();
        InputStream stream = recorder.getPcmInputStream();
        assertNotNull(stream);
        assertEquals(0, stream.available());
    }

    @Test
    public void getFloatInputStream_beforeRecording_returnsEmptyStream() throws IOException {
        AudioRecorder recorder = new MemoryAudioRecorder();
        InputStream stream = recorder.getFloatInputStream();
        assertNotNull(stream);
        assertEquals(-1, stream.read());
    }

    @Test
    public void fileAudioRecorder_returnsTargetFile() {
        File file = new File(temporaryFolder.getRoot(), "test.pcm");
        FileAudioRecorder recorder = new FileAudioRecorder(file);
        try {
            recorder.startRecording();
        } catch (Exception ignored) {
            // AudioRecord requires Android context / permissions in real run, but state is updated
        }
        assertEquals(RecordTarget.FILE, recorder.getRecordTarget());
        assertEquals(file, recorder.getOutputFile());
        recorder.stopRecording();
    }

    @Test
    public void wavFileAudioRecorder_returnsTargetFile() {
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

    @Test(expected = IOException.class)
    public void fileAudioRecorder_startRecording_existingFileFailsToDelete_throwsIOException() throws Exception {
        File file = temporaryFolder.newFile("test.pcm");
        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(file, "rw");
             @SuppressWarnings("unused") java.nio.channels.FileLock lock = raf.getChannel().lock()) {
            FileAudioRecorder recorder = new FileAudioRecorder(file);
            recorder.startRecording();
        }
    }
}
