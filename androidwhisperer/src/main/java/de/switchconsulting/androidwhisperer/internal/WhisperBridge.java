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

package de.switchconsulting.androidwhisperer.internal;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

/**
 * Stable, project-owned C ABI.
 *
 * The bridge owns the native whisper_full_params structure and calls
 * whisper_full_default_params() and whisper_full() internally.
 *
 * @author Dirk Schnelle-Walka
 */
public interface WhisperBridge extends Library {

    WhisperBridge INSTANCE = Holder.INSTANCE;

    class Holder {
        private static final WhisperBridge INSTANCE = load();

        private static WhisperBridge load() {
            try {
                return Native.load("whisper", WhisperBridge.class);
            } catch (Throwable t) {
                return null;
            }
        }
    }

    /**
     * Initializes a native whisper context from a model file path.
     *
     * @param modelPath path to the model file on device storage
     * @return pointer to native whisper context, or null if initialization failed
     */
    @Nullable
    Pointer whisper_init_from_file(@NonNull String modelPath);

    /**
     * Frees the specified native whisper context pointer.
     *
     * @param context native whisper context pointer
     */
    void whisper_free(@Nullable Pointer context);

    /**
     * Executes inference. Returns zero on success.
     *
     * @param context native whisper context pointer
     * @param samples audio float samples at 16 kHz mono
     * @param sampleCount total sample count
     * @param tokenTimestamps non-zero to enable native token alignment/timestamps
     * @param language preselected language code (e.g. "en", "de") or null for auto-detect
     * @param nThreads number of threads for execution
     * @param strategy sampling strategy (0 = greedy, 1 = beam search)
     * @param translate non-zero to translate to English, 0 otherwise
     * @return status code (0 on success, non-zero on failure)
     */
    int whisper_bridge_transcribe(
            @Nullable Pointer context,
            @NonNull float[] samples,
            int sampleCount,
            int tokenTimestamps,
            @Nullable String language,
            int nThreads,
            int strategy,
            int translate);

    /**
     * Executes inference with incremental segment and progress callbacks.
     *
     * @param context native whisper context pointer
     * @param samples audio float samples at 16 kHz mono
     * @param sampleCount total sample count
     * @param tokenTimestamps non-zero to enable native token alignment/timestamps
     * @param language preselected language code (e.g. "en", "de") or null for auto-detect
     * @param nThreads number of threads for execution
     * @param strategy sampling strategy (0 = greedy, 1 = beam search)
     * @param translate non-zero to translate to English, 0 otherwise
     * @param segmentCallback segment decoding callback listener or null
     * @param progressCallback progress callback listener or null
     * @param userData arbitrary user data pointer passed to callbacks
     * @return status code (0 on success, non-zero on failure)
     */
    int whisper_bridge_transcribe_with_callback(
            @Nullable Pointer context,
            @NonNull float[] samples,
            int sampleCount,
            int tokenTimestamps,
            @Nullable String language,
            int nThreads,
            int strategy,
            int translate,
            @Nullable WhisperSegmentCallback segmentCallback,
            @Nullable WhisperProgressCallback progressCallback,
            @Nullable Pointer userData);

    /**
     * Checks if the model is multilingual.
     *
     * @param context native whisper context pointer
     * @return non-zero if multilingual, zero if English-only
     */
    int whisper_is_multilingual(@Nullable Pointer context);

    /**
     * Returns the language ID for the specified language ISO code string.
     *
     * @param lang language code string (e.g. "en", "de")
     * @return language ID, or negative value if not found
     */
    int whisper_lang_id(@Nullable String lang);

    /**
     * Detects language from audio samples.
     *
     * @param context native whisper context pointer
     * @param samples audio float samples at 16 kHz mono
     * @param sampleCount total sample count
     * @return detected language ID, or negative value on failure
     */
    int whisper_bridge_detect_language(
            @Nullable Pointer context, @NonNull float[] samples, int sampleCount);

    /**
     * Returns the total number of decoded speech segments.
     *
     * @param context native whisper context pointer
     * @return total segment count
     */
    int whisper_full_n_segments(@Nullable Pointer context);

    /**
     * Returns the start timestamp of a segment in native centiseconds (1 tick = 10 ms).
     *
     * @param context native whisper context pointer
     * @param segmentIndex zero-based segment index
     * @return start timestamp in centiseconds
     */
    long whisper_full_get_segment_t0(@Nullable Pointer context, int segmentIndex);

    /**
     * Returns the end timestamp of a segment in native centiseconds (1 tick = 10 ms).
     *
     * @param context native whisper context pointer
     * @param segmentIndex zero-based segment index
     * @return end timestamp in centiseconds
     */
    long whisper_full_get_segment_t1(@Nullable Pointer context, int segmentIndex);

    /**
     * Returns the decoded text string of a segment.
     *
     * @param context native whisper context pointer
     * @param segmentIndex zero-based segment index
     * @return segment text string, or null
     */
    @Nullable
    String whisper_full_get_segment_text(@Nullable Pointer context, int segmentIndex);

    /**
     * Returns the number of tokens decoded within a segment.
     *
     * @param context native whisper context pointer
     * @param segmentIndex zero-based segment index
     * @return token count within segment
     */
    int whisper_full_n_tokens(@Nullable Pointer context, int segmentIndex);

    /**
     * Returns the start timestamp of a token in native centiseconds (1 tick = 10 ms).
     *
     * @param context native whisper context pointer
     * @param segmentIndex zero-based segment index
     * @param tokenIndex zero-based token index within segment
     * @return start timestamp in centiseconds
     */
    long whisper_full_get_token_t0(
            @Nullable Pointer context, int segmentIndex, int tokenIndex);

    /**
     * Returns the end timestamp of a token in native centiseconds (1 tick = 10 ms).
     *
     * @param context native whisper context pointer
     * @param segmentIndex zero-based segment index
     * @param tokenIndex zero-based token index within segment
     * @return end timestamp in centiseconds
     */
    long whisper_full_get_token_t1(
            @Nullable Pointer context, int segmentIndex, int tokenIndex);

    /**
     * Returns the text string of a token within a segment.
     *
     * @param context native whisper context pointer
     * @param segmentIndex zero-based segment index
     * @param tokenIndex zero-based token index within segment
     * @return token text string, or null
     */
    @Nullable
    String whisper_full_get_token_text(
            @Nullable Pointer context, int segmentIndex, int tokenIndex);

    /**
     * Returns the language string corresponding to a language ID.
     *
     * @param languageId language ID
     * @return ISO language code string, or null
     */
    @Nullable
    String whisper_lang_str(int languageId);
}
