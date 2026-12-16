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

package de.switchconsulting.androidwhisperer.service;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.RemoteException;
import android.speech.RecognitionService;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import de.switchconsulting.androidwhisperer.AndroidWhisperer;
import de.switchconsulting.androidwhisperer.AndroidWhispererOptions;
import de.switchconsulting.androidwhisperer.TranscriptionException;
import de.switchconsulting.androidwhisperer.TranscriptionListener;
import de.switchconsulting.androidwhisperer.WhisperModel;
import de.switchconsulting.androidwhisperer.WhisperModelNotAvailable;
import de.switchconsulting.androidwhisperer.model.SegmentResult;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Implementation of Android's {@link RecognitionService} powered solely by {@link AndroidWhisperer}.
 * Enables application clients to use {@link SpeechRecognizer#createSpeechRecognizer}
 * programmatically for local, on-device Whisper speech-to-text recognition without launching a UI.
 *
 * @author Dirk Schnelle-Walka
 */
public class WhisperRecognitionService extends RecognitionService {

    private static final String TAG = "WhisperRecognitionSvc";

    /**
     * Optional custom Intent extra to specify the {@link WhisperModel} variant (e.g. "TINY", "BASE", "SMALL").
     */
    public static final String EXTRA_MODEL = "de.switchconsulting.androidwhisperer.EXTRA_MODEL";

    private AndroidWhisperer whisperer;
    private Callback activeListener;

    @Override
    public void onCreate() {
        super.onCreate();
        whisperer = new AndroidWhisperer();
    }

    @Override
    protected void onStartListening(Intent recognizerIntent, Callback listener) {
        if (checkCallingOrSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            sendError(listener, SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS);
            return;
        }

        synchronized (this) {
            if (whisperer.isListening()) {
                sendError(listener, SpeechRecognizer.ERROR_RECOGNIZER_BUSY);
                return;
            }
            activeListener = listener;
        }

        String language = null;
        WhisperModel model = WhisperModel.TINY;
        boolean partialResults = false;

        if (recognizerIntent != null) {
            language = recognizerIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE);
            if (language == null) {
                language = recognizerIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL);
            }
            String modelExtra = recognizerIntent.getStringExtra(EXTRA_MODEL);
            model = resolveModel(modelExtra);
            partialResults = recognizerIntent.getBooleanExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        }

        try {
            whisperer.init(getApplicationContext(), model);

            if (partialResults) {
                whisperer.addListener(new TranscriptionListener() {
                    @Override
                    public void onNewSegment(@NonNull SegmentResult segment, @NonNull String accumulatedTranscript) {
                        Bundle bundle = new Bundle();
                        ArrayList<String> partialList = new ArrayList<>();
                        partialList.add(accumulatedTranscript);
                        bundle.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, partialList);
                        try {
                            listener.partialResults(bundle);
                        } catch (RemoteException e) {
                            Log.e(TAG, "Failed to send partialResults callback to listener", e);
                        }
                    }

                    @Override
                    public void onProgress(int progressPercent) {
                    }

                    @Override
                    public void onError(@NonNull TranscriptionException exception) {
                    }
                });
            }

            Locale locale = (language != null && !language.trim().isEmpty()) ? Locale.forLanguageTag(language) : null;
            AndroidWhispererOptions options = AndroidWhispererOptions.defaults().withLocale(locale);

            whisperer.startListening(options);

            try {
                listener.readyForSpeech(new Bundle());
                listener.beginningOfSpeech();
            } catch (RemoteException e) {
                Log.e(TAG, "Failed to send initial callbacks to listener", e);
            }
        } catch (WhisperModelNotAvailable e) {
            Log.e(TAG, "Whisper model not available", e);
            sendError(listener, SpeechRecognizer.ERROR_SERVER);
        } catch (Exception e) {
            Log.e(TAG, "Failed to start listening with AndroidWhisperer", e);
            sendError(listener, SpeechRecognizer.ERROR_AUDIO);
        }
    }

    @Override
    protected void onStopListening(Callback listener) {
        synchronized (this) {
            if (activeListener != listener) {
                return;
            }
        }

        try {
            listener.endOfSpeech();
        } catch (RemoteException e) {
            Log.e(TAG, "Failed to send endOfSpeech callback to listener", e);
        }

        whisperer.stopListening().whenComplete((result, throwable) -> {
            if (throwable != null) {
                Log.e(TAG, "Transcription failed", throwable);
                sendError(listener, SpeechRecognizer.ERROR_SERVER);
            } else {
                String transcript = result.getText();
                if (transcript.trim().isEmpty()) {
                    sendError(listener, SpeechRecognizer.ERROR_NO_MATCH);
                } else {
                    Bundle resultsBundle = new Bundle();
                    ArrayList<String> recognitionResults = new ArrayList<>();
                    recognitionResults.add(transcript.trim());
                    resultsBundle.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, recognitionResults);
                    try {
                        listener.results(resultsBundle);
                    } catch (RemoteException e) {
                        Log.e(TAG, "Failed to send results callback to listener", e);
                    }
                }
            }
            synchronized (this) {
                activeListener = null;
            }
        });
    }

    @Override
    protected void onCancel(Callback listener) {
        synchronized (this) {
            if (whisperer != null) {
                whisperer.cancelListening();
            }
            activeListener = null;
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (whisperer != null) {
            whisperer.close();
            whisperer = null;
        }
    }

    private void sendError(@NonNull Callback listener, int errorCode) {
        try {
            listener.error(errorCode);
        } catch (RemoteException e) {
            Log.e(TAG, "Failed to send error code " + errorCode + " to listener", e);
        }
    }

    private static WhisperModel resolveModel(@Nullable String modelExtra) {
        if (modelExtra == null || modelExtra.trim().isEmpty()) {
            return WhisperModel.TINY;
        }
        String name = modelExtra.trim().toLowerCase(Locale.ROOT);
        return switch (name) {
            case "tiny.en", "tiny_en" -> WhisperModel.TINY_EN;
            case "base" -> WhisperModel.BASE;
            case "base.en", "base_en" -> WhisperModel.BASE_EN;
            case "small" -> WhisperModel.SMALL;
            case "small.en", "small_en" -> WhisperModel.SMALL_EN;
            case "medium" -> WhisperModel.MEDIUM;
            case "medium.en", "medium_en" -> WhisperModel.MEDIUM_EN;
            case "large" -> WhisperModel.LARGE;
            default -> WhisperModel.TINY;
        };
    }
}
