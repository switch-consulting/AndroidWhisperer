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

/**
 * Destination target for recorded audio.
 *
 * @author Dirk Schnelle-Walka
 */
public enum RecordTarget {
    /** Audio is recorded directly into an in-memory RAM byte array (zero disk I/O). */
    MEMORY,
    /** Audio is recorded into a physical File on disk as raw PCM16. */
    FILE,
    /** Audio is recorded into a physical File on disk as a standard WAV file. */
    WAV_FILE
}
