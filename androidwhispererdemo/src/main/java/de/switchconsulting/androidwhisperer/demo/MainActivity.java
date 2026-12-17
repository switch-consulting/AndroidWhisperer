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

import android.Manifest;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import de.switchconsulting.androidwhisperer.ModelDownloadListener;
import de.switchconsulting.androidwhisperer.ModelManager;
import de.switchconsulting.androidwhisperer.WhisperModel;
import de.switchconsulting.androidwhisperer.service.WhisperRecognitionService;
import de.switchconsulting.androidwhisperer.model.PauseSegment;
import de.switchconsulting.androidwhisperer.model.SegmentResult;
import de.switchconsulting.androidwhisperer.model.TokenResult;
import de.switchconsulting.androidwhisperer.model.TranscriptionItem;
import de.switchconsulting.androidwhisperer.model.TranscriptionResult;

/**
 * Main Activity for the AndroidWhisperer demo application demonstrating Whisper model downloading,
 * real-time audio recording, and local speech transcription with pause analysis.
 *
 * @author Dirk Schnelle-Walka
 */
public class MainActivity extends AppCompatActivity {
    private static final int REQUEST_RECORD_AUDIO_PERMISSION = 200;

    private static final WhisperModel[] AVAILABLE_MODELS = new WhisperModel[]{
            WhisperModel.TINY,
            WhisperModel.TINY_EN,
            WhisperModel.BASE,
            WhisperModel.BASE_EN,
            WhisperModel.SMALL,
            WhisperModel.SMALL_EN,
            WhisperModel.MEDIUM,
            WhisperModel.MEDIUM_EN,
            WhisperModel.LARGE
    };

    private Spinner spinnerModel;
    private Spinner spinnerLanguage;
    private TextView tvDetectedLanguage;
    private Button btnDownloadModel;
    private Button btnRemoveModel;
    private ProgressBar pbDownload;
    private TextView tvDownloadProgress;
    private Button btnRecord;
    private TextView tvStatus;
    private TextView tvResults;

    private WhisperModel selectedModel = WhisperModel.TINY;
    private Locale selectedLocale = null;
    private boolean isRecording = false;
    private SpeechRecognizer speechRecognizer;

    private final ActivityResultLauncher<Intent> voiceRecognizeLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ArrayList<String> matches = result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                    if (matches != null && !matches.isEmpty()) {
                        tvResults.setText(getString(R.string.voice_intent_result, matches.get(0)));
                        tvStatus.setText(R.string.status_ready);
                    }
                } else {
                    tvStatus.setText(R.string.status_ready);
                    tvResults.setText(R.string.voice_intent_canceled);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        spinnerModel = findViewById(R.id.spinnerModel);
        spinnerLanguage = findViewById(R.id.spinnerLanguage);
        tvDetectedLanguage = findViewById(R.id.tvDetectedLanguage);
        btnDownloadModel = findViewById(R.id.btnDownloadModel);
        btnRemoveModel = findViewById(R.id.btnRemoveModel);
        pbDownload = findViewById(R.id.pbDownload);
        tvDownloadProgress = findViewById(R.id.tvDownloadProgress);
        btnRecord = findViewById(R.id.btnRecord);
        Button btnSpeechService = findViewById(R.id.btnSpeechService);
        Button btnVoiceIntent = findViewById(R.id.btnVoiceIntent);
        tvStatus = findViewById(R.id.tvStatus);
        tvResults = findViewById(R.id.tvResults);

        setupSpinner();
        setupLanguageSpinner();

        btnDownloadModel.setOnClickListener(v -> downloadSelectedModel());
        btnRemoveModel.setOnClickListener(v -> removeSelectedModel());

        btnRecord.setOnClickListener(v -> {
            if (!isRecording) {
                checkPermissionAndStartRecording();
            } else {
                stopRecordingAndTranscribe();
            }
        });

        btnSpeechService.setOnClickListener(v -> startSpeechRecognizerService());
        btnVoiceIntent.setOnClickListener(v -> startVoiceRecognizeActivity());
    }

    private void setupLanguageSpinner() {
        List<String> languages = new ArrayList<>();
        languages.add(getString(R.string.language_none));
        languages.add(getString(R.string.language_english));

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                languages
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerLanguage.setAdapter(adapter);

        spinnerLanguage.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == 1) {
                    selectedLocale = Locale.ENGLISH;
                } else {
                    selectedLocale = null;
                }
                tvDetectedLanguage.setVisibility(View.GONE);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void setupSpinner() {
        List<String> modelDisplayNames = new ArrayList<>();
        int defaultPosition = 0;

        for (int i = 0; i < AVAILABLE_MODELS.length; i++) {
            WhisperModel model = AVAILABLE_MODELS[i];
            long size = model.getDownloadSize();
            if (size > 0) {
                long sizeMb = size / (1024 * 1024);
                modelDisplayNames.add(model.getVariant() + " (" + sizeMb + " MB)");
            } else {
                modelDisplayNames.add(model.getVariant());
            }

            if (WhisperModel.TINY.equals(model)) {
                defaultPosition = i;
            }
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                modelDisplayNames
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerModel.setAdapter(adapter);

        // Tiny should be default
        spinnerModel.setSelection(defaultPosition);

        spinnerModel.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedModel = AVAILABLE_MODELS[position];
                checkAndShowModelStatus();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void checkAndShowModelStatus() {
        if (selectedModel == null) return;

        boolean isDownloaded = ModelManager.isModelDownloaded(this, selectedModel);
        boolean isDownloadedLocally = ModelManager.isModelDownloadedLocally(this, selectedModel);

        if (isDownloaded) {
            btnDownloadModel.setVisibility(View.GONE);
            pbDownload.setVisibility(View.GONE);
            tvDownloadProgress.setVisibility(View.GONE);
            btnRecord.setEnabled(true);
            tvStatus.setText(R.string.status_ready);

            if (isDownloadedLocally) {
                btnRemoveModel.setVisibility(View.VISIBLE);
                btnRemoveModel.setEnabled(true);
                btnRemoveModel.setText(getString(R.string.btn_remove_model_variant, selectedModel.getVariant()));
            } else {
                btnRemoveModel.setVisibility(View.GONE);
            }
        } else {
            btnDownloadModel.setVisibility(View.VISIBLE);
            btnDownloadModel.setEnabled(true);
            btnDownloadModel.setText(getString(R.string.btn_download_model_variant, selectedModel.getVariant()));
            btnRemoveModel.setVisibility(View.GONE);
            pbDownload.setVisibility(View.GONE);
            tvDownloadProgress.setVisibility(View.GONE);
            btnRecord.setEnabled(false);
            tvStatus.setText(getString(R.string.status_model_not_downloaded, selectedModel.getVariant()));
        }
    }

    private void removeSelectedModel() {
        if (selectedModel == null) return;

        boolean removed = ModelManager.removeModel(this, selectedModel);
        if (removed) {
            Toast.makeText(this, getString(R.string.model_removed_success, selectedModel.getVariant()), Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, getString(R.string.model_remove_failed, selectedModel.getVariant()), Toast.LENGTH_SHORT).show();
        }
        checkAndShowModelStatus();
    }

    private void downloadSelectedModel() {
        if (selectedModel == null) return;

        btnDownloadModel.setEnabled(false);
        btnRemoveModel.setEnabled(false);
        spinnerModel.setEnabled(false);
        btnRecord.setEnabled(false);

        pbDownload.setVisibility(View.VISIBLE);
        pbDownload.setIndeterminate(false);
        pbDownload.setProgress(0);

        tvDownloadProgress.setVisibility(View.VISIBLE);
        tvDownloadProgress.setText(R.string.download_starting);
        tvStatus.setText(getString(R.string.status_downloading_model, selectedModel.getVariant()));

        ModelManager.ensureModelAsync(this, selectedModel, new ModelDownloadListener() {
            @Override
            public void onProgress(long bytesDownloaded, long totalBytes) {
                runOnUiThread(() -> {
                    if (totalBytes > 0) {
                        int progress = (int) ((bytesDownloaded * 100) / totalBytes);
                        pbDownload.setIndeterminate(false);
                        pbDownload.setProgress(progress);
                        String downloadedMb = String.format(Locale.US, "%.1f MB", bytesDownloaded / (1024.0 * 1024.0));
                        String totalMb = String.format(Locale.US, "%.1f MB", totalBytes / (1024.0 * 1024.0));
                        tvDownloadProgress.setText(getString(R.string.download_progress_known, progress, downloadedMb, totalMb));
                    } else {
                        pbDownload.setIndeterminate(true);
                        String downloadedMb = String.format(Locale.US, "%.1f MB", bytesDownloaded / (1024.0 * 1024.0));
                        tvDownloadProgress.setText(getString(R.string.download_progress_unknown, downloadedMb));
                    }
                });
            }

            @Override
            public void onSuccess(@NonNull File modelFile) {
                runOnUiThread(() -> {
                    spinnerModel.setEnabled(true);
                    Toast.makeText(MainActivity.this, getString(R.string.download_model_ready, selectedModel.getVariant()), Toast.LENGTH_SHORT).show();
                    checkAndShowModelStatus();
                });
            }

            @Override
            public void onError(@NonNull Exception error) {
                runOnUiThread(() -> {
                    spinnerModel.setEnabled(true);
                    btnDownloadModel.setEnabled(true);
                    pbDownload.setVisibility(View.GONE);
                    String errorMsg = error.getMessage();
                    tvDownloadProgress.setText(getString(R.string.download_failed, errorMsg != null ? errorMsg : ""));
                    tvStatus.setText(R.string.status_download_error);
                    Toast.makeText(MainActivity.this, getString(R.string.download_model_failed, errorMsg), Toast.LENGTH_LONG).show();
                    checkAndShowModelStatus();
                });
            }
        });
    }

    private void checkPermissionAndStartRecording() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.RECORD_AUDIO},
                    REQUEST_RECORD_AUDIO_PERMISSION
            );
        } else {
            startRecording();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_RECORD_AUDIO_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startRecording();
            } else {
                Toast.makeText(this, R.string.permission_mic_required, Toast.LENGTH_LONG).show();
            }
        }
    }

    private void startRecording() {
        try {
            isRecording = true;
            spinnerModel.setEnabled(false);
            spinnerLanguage.setEnabled(false);
            btnDownloadModel.setEnabled(false);
            btnRemoveModel.setEnabled(false);
            btnRecord.setText(R.string.stop_recording);
            tvStatus.setText(R.string.status_recording);
            tvResults.setText(R.string.recording_audio_speak_now);
            tvDetectedLanguage.setVisibility(View.GONE);

            TranscriptionManager.startLiveListening(this, selectedModel, selectedLocale, createTranscriptionCallback());
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.recording_failed, e.getMessage()), Toast.LENGTH_LONG).show();
        }
    }

    private void stopRecordingAndTranscribe() {
        isRecording = false;
        btnRecord.setText(R.string.start_recording);
        tvStatus.setText(R.string.status_transcribing);
        tvResults.setText(getString(R.string.transcribing_audio_with_model, selectedModel.getVariant()));

        TranscriptionManager.stopLiveListening(createTranscriptionCallback());
    }

    private TranscriptionCallback createTranscriptionCallback() {
        return new TranscriptionCallback() {
            @Override
            public void onNewSegment(final SegmentResult segment, final String accumulatedTranscript) {
                runOnUiThread(() -> tvResults.setText(getString(R.string.live_transcription_header, selectedModel.getVariant(), accumulatedTranscript)));
            }

            @Override
            public void onProgress(final int progressPercent) {
                runOnUiThread(() -> tvStatus.setText(getString(R.string.status_transcribing_percent, progressPercent)));
            }

            @Override
            public void onLanguageDetected(final Locale locale) {
                runOnUiThread(() -> {
                    if (locale != null) {
                        tvDetectedLanguage.setText(getString(R.string.detected_language,
                                locale.getDisplayLanguage(Locale.ENGLISH),
                                locale.getLanguage()));
                        tvDetectedLanguage.setVisibility(View.VISIBLE);
                    }
                });
            }

            @Override
            public void onSuccess(final TranscriptionResult result) {
                runOnUiThread(() -> {
                    spinnerModel.setEnabled(true);
                    spinnerLanguage.setEnabled(true);
                    tvStatus.setText(R.string.status_ready);
                    StringBuilder sb = new StringBuilder();
                    sb.append("--- Transcription Text (").append(selectedModel.getVariant()).append(") ---\n");
                    sb.append(result.getText()).append("\n\n");

                    sb.append("--- Chronological Timeline (Items) ---\n");
                    List<TranscriptionItem> items = result.getItems();
                    if (!items.isEmpty()) {
                        for (TranscriptionItem item : items) {
                            if (item instanceof SegmentResult seg) {
                                sb.append("[Segment] ").append(seg.getStartMs()).append("ms - ").append(seg.getEndMs()).append("ms: ")
                                        .append(seg.getText()).append("\n");
                                for (TranscriptionItem subItem : seg.getItems()) {
                                    if (subItem instanceof TokenResult tok) {
                                        sb.append("  [Token] ").append(tok.getStartMs()).append("ms - ").append(tok.getEndMs()).append("ms: '")
                                                .append(tok.getText()).append("'\n");
                                    } else if (subItem instanceof PauseSegment pause) {
                                        sb.append("  [Pause] ").append(pause.getDurationMs()).append("ms at ").append(pause.getStartMs()).append("ms\n");
                                    }
                                }
                            } else if (item instanceof PauseSegment pause) {
                                sb.append("[Pause] ").append(pause.getDurationMs()).append("ms at ").append(pause.getStartMs()).append("ms\n");
                            }
                        }
                    } else {
                        sb.append("No items detected.\n");
                    }

                    tvResults.setText(sb.toString());
                });
            }

            @Override
            public void onError(final Exception e) {
                runOnUiThread(() -> {
                    spinnerModel.setEnabled(true);
                    spinnerLanguage.setEnabled(true);
                    tvStatus.setText(R.string.status_ready);
                    String errorMsg = e != null ? e.getMessage() : "";
                    tvResults.setText(getString(R.string.error_during_transcription, errorMsg));
                    Toast.makeText(MainActivity.this, getString(R.string.transcription_error_toast, errorMsg), Toast.LENGTH_LONG).show();
                });
            }
        };
    }

    private void startSpeechRecognizerService() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.RECORD_AUDIO},
                    REQUEST_RECORD_AUDIO_PERMISSION
            );
            return;
        }

        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(
                    this,
                    new ComponentName(this, WhisperRecognitionService.class)
            );
            speechRecognizer.setRecognitionListener(new RecognitionListener() {
                @Override
                public void onReadyForSpeech(Bundle params) {
                    tvStatus.setText(R.string.speech_recognizer_ready);
                }

                @Override
                public void onBeginningOfSpeech() {
                    tvStatus.setText(R.string.speech_recognizer_listening);
                    tvResults.setText(R.string.speech_recognizer_listening_results);
                }

                @Override
                public void onRmsChanged(float rmsdB) {
                }

                @Override
                public void onBufferReceived(byte[] buffer) {
                }

                @Override
                public void onEndOfSpeech() {
                    tvStatus.setText(R.string.speech_recognizer_processing);
                    tvResults.setText(R.string.speech_recognizer_processing_audio);
                }

                @Override
                public void onError(int error) {
                    tvStatus.setText(getString(R.string.speech_recognizer_error, error));
                    tvResults.setText(getString(R.string.speech_recognizer_error_results, error));
                }

                @Override
                public void onResults(Bundle results) {
                    tvStatus.setText(R.string.status_ready);
                    ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty()) {
                        tvResults.setText(getString(R.string.speech_recognizer_result, matches.get(0)));
                    }
                }

                @Override
                public void onPartialResults(Bundle partialResults) {
                    ArrayList<String> matches = partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty()) {
                        tvResults.setText(getString(R.string.speech_recognizer_partial, matches.get(0)));
                    }
                }

                @Override
                public void onEvent(int eventType, Bundle params) {
                }
            });
        }

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(WhisperRecognitionService.EXTRA_MODEL, selectedModel.getVariant());
        if (selectedLocale != null) {
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, selectedLocale.toLanguageTag());
        }
        speechRecognizer.startListening(intent);
    }

    private void startVoiceRecognizeActivity() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Say something for AndroidWhisperer...");
        intent.putExtra(WhisperRecognitionService.EXTRA_MODEL, selectedModel.getVariant());
        if (selectedLocale != null) {
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, selectedLocale.toLanguageTag());
        }
        voiceRecognizeLauncher.launch(intent);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
            speechRecognizer = null;
        }
    }
}
