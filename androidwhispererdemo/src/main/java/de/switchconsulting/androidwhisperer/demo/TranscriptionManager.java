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

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONException;

import java.io.InputStream;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import de.switchconsulting.androidwhisperer.AndroidWhisperer;
import de.switchconsulting.androidwhisperer.AndroidWhispererOptions;
import de.switchconsulting.androidwhisperer.ModelManager;
import de.switchconsulting.androidwhisperer.PauseMode;
import de.switchconsulting.androidwhisperer.TranscriptionException;
import de.switchconsulting.androidwhisperer.TranscriptionListener;
import de.switchconsulting.androidwhisperer.WhisperExecutors;
import de.switchconsulting.androidwhisperer.WhisperModel;
import de.switchconsulting.androidwhisperer.WhisperModelNotAvailable;
import de.switchconsulting.androidwhisperer.model.SegmentResult;
import de.switchconsulting.androidwhisperer.model.TranscriptionResult;

/**
 * Helper manager in the demo app to handle asynchronous background transcription requests and live microphone listening.
 *
 * @author Dirk Schnelle-Walka
 */
public class TranscriptionManager {
    private static final String TAG = "TranscriptionManager";

    private static AndroidWhisperer activeWhisperer;

    /**
     * Starts live microphone listening and recording using the specified model and locale.
     *
     * @param context the Android context
     * @param model the Whisper model
     * @param locale optional target language locale or null for auto-detect
     * @param callback the callback listener
     */
    public static synchronized void startLiveListening(
            @NonNull final Context context,
            @Nullable final WhisperModel model,
            @Nullable final Locale locale,
            @Nullable final TranscriptionCallback callback) {
        WhisperModel selectedModel = (model != null) ? model : WhisperModel.TINY;
        if (!ModelManager.isModelAvailable(context, selectedModel)) {
            if (callback != null) {
                callback.onError(new WhisperModelNotAvailable("Whisper model '" + selectedModel.getVariant() + "' is not available."));
            }
            return;
        }

        if (activeWhisperer != null) {
            try {
                activeWhisperer.close();
            } catch (Exception ignored) {
            }
            activeWhisperer = null;
        }

        CompletableFuture.runAsync(() -> {
            try {
                AndroidWhisperer whisperer = new AndroidWhisperer();
                if (callback != null) {
                    attachListener(whisperer, callback);
                }
                whisperer.init(context, selectedModel);

                AndroidWhispererOptions options = AndroidWhispererOptions.defaults()
                        .withPauseMode(PauseMode.BOTH)
                        .withSegmentPauseThresholdMs(300)
                        .withTokenPauseThresholdMs(100)
                        .withLocale(locale);

                whisperer.startListening(options);
                synchronized (TranscriptionManager.class) {
                    activeWhisperer = whisperer;
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onError(e);
                }
            }
        }, WhisperExecutors.getDefaultExecutor());
    }

    /**
     * Stops live microphone listening and transcribes the recorded audio.
     *
     * @param callback the callback listener
     */
    public static synchronized void stopLiveListening(@Nullable final TranscriptionCallback callback) {
        AndroidWhisperer whispererToStop = activeWhisperer;
        activeWhisperer = null;

        if (whispererToStop == null) {
            if (callback != null) {
                callback.onError(new IllegalStateException("No active recording session"));
            }
            return;
        }

        whispererToStop.stopListening().whenComplete((result, throwable) -> {
            try {
                handleCompletion(result, throwable, callback);
            } finally {
                try {
                    whispererToStop.close();
                } catch (Exception ignored) {
                }
            }
        });
    }

    /**
     * Transcribes audio stream using default Tiny model and auto language detection.
     *
     * @param context the Android context
     * @param audioStream the audio input stream
     * @param callback the callback listener
     */
    @SuppressWarnings("unused")
    public static void transcribeAudio(final Context context, final InputStream audioStream, final TranscriptionCallback callback) {
        transcribeAudio(context, WhisperModel.TINY, null, audioStream, callback);
    }

    /**
     * Transcribes audio stream using specified model and auto language detection.
     *
     * @param context the Android context
     * @param model the Whisper model
     * @param audioStream the audio input stream
     * @param callback the callback listener
     */
    @SuppressWarnings("unused")
    public static void transcribeAudio(final Context context, final WhisperModel model, final InputStream audioStream, final TranscriptionCallback callback) {
        transcribeAudio(context, model, null, audioStream, callback);
    }

    /**
     * Transcribes audio stream using specified model and locale.
     *
     * @param context the Android context
     * @param model the Whisper model
     * @param locale optional target language locale or null for auto-detect
     * @param audioStream the audio input stream
     * @param callback the callback listener
     */
    public static void transcribeAudio(final Context context, final WhisperModel model, final Locale locale, final InputStream audioStream, final TranscriptionCallback callback) {
        WhisperModel selectedModel = (model != null) ? model : WhisperModel.TINY;
        if (!ModelManager.isModelAvailable(context, selectedModel)) {
            if (callback != null) {
                callback.onError(new WhisperModelNotAvailable("Whisper model '" + selectedModel.getVariant() + "' is not available."));
            }
            return;
        }

        CompletableFuture.supplyAsync(() -> {
            try (AndroidWhisperer whisperer = new AndroidWhisperer();
                 InputStream stream = audioStream) {
                if (callback != null) {
                    attachListener(whisperer, callback);
                }
                whisperer.init(context, selectedModel);

                AndroidWhispererOptions options = AndroidWhispererOptions.defaults()
                        .withPauseMode(PauseMode.BOTH)
                        .withSegmentPauseThresholdMs(300)
                        .withTokenPauseThresholdMs(100)
                        .withLocale(locale);
                return whisperer.transcribe(stream, options);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }).whenComplete((result, throwable) -> handleCompletion(result, throwable, callback));
    }

    private static void attachListener(AndroidWhisperer whisperer, TranscriptionCallback callback) {
        whisperer.addListener(new TranscriptionListener() {
            @Override
            public void onNewSegment(@NonNull SegmentResult segment, @NonNull String accumulatedTranscript) {
                try {
                    Log.d(TAG, "New segment JSON: " + segment.toJSON());
                } catch (JSONException e) {
                    Log.e(TAG, "Failed to serialize segment to JSON", e);
                }
                callback.onNewSegment(segment, accumulatedTranscript);
            }

            @Override
            public void onProgress(int progressPercent) {
                callback.onProgress(progressPercent);
            }

            @Override
            public void onError(@NonNull TranscriptionException exception) {
                callback.onError(exception);
            }

            @Override
            public void onLanguageDetected(@NonNull Locale detectedLocale) {
                callback.onLanguageDetected(detectedLocale);
            }

            @Override
            public void onTranscriptionCompleted(@NonNull TranscriptionResult result) {
                try {
                    Log.d(TAG, "Transcription result JSON: " + result.toJSON());
                } catch (JSONException e) {
                    Log.e(TAG, "Failed to serialize transcription result to JSON", e);
                }
                callback.onTranscriptionCompleted(result);
            }
        });
    }

    private static void handleCompletion(TranscriptionResult result, Throwable throwable, TranscriptionCallback callback) {
        if (throwable != null) {
            Throwable cause = throwable.getCause() != null ? throwable.getCause() : throwable;
            Log.e(TAG, "Transcription failed", cause);
            if (callback != null) {
                callback.onError(cause instanceof Exception ? (Exception) cause : new Exception(cause));
            }
        } else {
            if (callback != null) {
                callback.onSuccess(result);
            }
        }
    }
}
