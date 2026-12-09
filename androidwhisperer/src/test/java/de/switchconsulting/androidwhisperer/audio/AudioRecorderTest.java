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

import android.media.AudioFormat;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for {@link AudioRecorder} base configuration and constants.
 *
 * @author Dirk Schnelle-Walka
 */
public class AudioRecorderTest {

    @Test
    public void constantsMatchExpectedWhisperValues() {
        assertEquals(16_000, AudioRecorder.SAMPLE_RATE);
        assertEquals(AudioFormat.CHANNEL_IN_MONO, AudioRecorder.CHANNEL_CONFIG);
        assertEquals(AudioFormat.ENCODING_PCM_16BIT, AudioRecorder.AUDIO_FORMAT);
    }

    @Test(timeout = 2000)
    public void stopRecording_withActiveWorkerThread_joinsWithoutDeadlock() {
        TestThreadAudioRecorder recorder = new TestThreadAudioRecorder();
        recorder.startMockRecording();
        assertTrue(recorder.isRecording());

        recorder.stopRecording();
        assertFalse(recorder.isRecording());
    }

    static class TestThreadAudioRecorder extends AudioRecorder {
        private final ByteArrayOutputStream bos = new ByteArrayOutputStream();

        public void startMockRecording() {
            Thread thread = new Thread(() -> {
                while (isRecording()) {
                    notifyDataWritten();
                    try {
                        Thread.sleep(10);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
                notifyDataWritten();
            });

            try {
                java.lang.reflect.Field isRecordingField = AudioRecorder.class.getDeclaredField("isRecording");
                isRecordingField.setAccessible(true);
                isRecordingField.set(this, true);

                java.lang.reflect.Field recordingThreadField = AudioRecorder.class.getDeclaredField("recordingThread");
                recordingThreadField.setAccessible(true);
                recordingThreadField.set(this, thread);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            thread.start();
        }

        @Override
        @androidx.annotation.NonNull
        protected OutputStream createOutputStream() {
            return bos;
        }

        @Override
        @androidx.annotation.NonNull
        public RecordTarget getRecordTarget() {
            return RecordTarget.MEMORY;
        }

        @Override
        public File getOutputFile() {
            return null;
        }

        @Override
        @androidx.annotation.NonNull
        public InputStream getInputStream() {
            return new ByteArrayInputStream(bos.toByteArray());
        }
    }
}
