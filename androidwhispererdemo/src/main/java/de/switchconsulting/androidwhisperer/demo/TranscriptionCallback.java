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

package de.switchconsulting.androidwhisperer.demo;

import java.util.Locale;

import de.switchconsulting.androidwhisperer.model.SegmentResult;
import de.switchconsulting.androidwhisperer.model.TranscriptionResult;

/**
 * Callback interface for receiving transcription lifecycle events in the demo app.
 *
 * @author Dirk Schnelle-Walka
 */
public interface TranscriptionCallback {

    /**
     * Called when a new segment is decoded.
     *
     * @param segment the decoded segment result
     * @param accumulatedTranscript the full accumulated transcript text
     */
    void onNewSegment(SegmentResult segment, String accumulatedTranscript);

    /**
     * Called periodically with overall progress percentage.
     *
     * @param progressPercent progress percentage (0-100)
     */
    void onProgress(int progressPercent);

    /**
     * Called when transcription succeeds with the final result.
     *
     * @param result the complete transcription result
     */
    void onSuccess(TranscriptionResult result);

    /**
     * Called when an error occurs during transcription.
     *
     * @param e exception detailing the error
     */
    void onError(Exception e);

    /**
     * Called when language auto-detection identifies the spoken language.
     *
     * @param locale the detected language locale
     */
    default void onLanguageDetected(Locale locale) {}

    /**
     * Called when transcription is completed successfully.
     *
     * @param result the complete transcription result
     */
    default void onTranscriptionCompleted(TranscriptionResult result) {
        onSuccess(result);
    }
}
