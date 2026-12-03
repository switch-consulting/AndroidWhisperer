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

import static org.junit.Assert.assertEquals;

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
}
