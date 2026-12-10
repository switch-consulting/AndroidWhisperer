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

    @Nullable
    Pointer whisper_init_from_file(@NonNull String modelPath);
    void whisper_free(@Nullable Pointer context);

    /**
     * Executes inference. Returns zero on success.
     * tokenTimestamps enables native token alignment/timestamps.
     * language specifies the preselected language code (e.g., "en", "de"), or null/empty for auto-detect.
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
     * language specifies the preselected language code (e.g., "en", "de"), or null/empty for auto-detect.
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

    /** Returns non-zero if the model is multilingual, or zero if English-only. */
    int whisper_is_multilingual(@Nullable Pointer context);

    /** Returns language ID for specified language string, or negative value if not found. */
    int whisper_lang_id(@Nullable String lang);

    /** Returns detected language ID, or a negative value on failure. */
    int whisper_bridge_detect_language(
            @Nullable Pointer context, @NonNull float[] samples, int sampleCount);

    int whisper_full_n_segments(@Nullable Pointer context);
    long whisper_full_get_segment_t0(@Nullable Pointer context, int segmentIndex);
    long whisper_full_get_segment_t1(@Nullable Pointer context, int segmentIndex);
    @Nullable
    String whisper_full_get_segment_text(@Nullable Pointer context, int segmentIndex);

    int whisper_full_n_tokens(@Nullable Pointer context, int segmentIndex);
    long whisper_full_get_token_t0(
            @Nullable Pointer context, int segmentIndex, int tokenIndex);
    long whisper_full_get_token_t1(
            @Nullable Pointer context, int segmentIndex, int tokenIndex);
    @Nullable
    String whisper_full_get_token_text(
            @Nullable Pointer context, int segmentIndex, int tokenIndex);

    @Nullable
    String whisper_lang_str(int languageId);
}
