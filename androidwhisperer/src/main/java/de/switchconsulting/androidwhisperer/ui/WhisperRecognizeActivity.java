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

package de.switchconsulting.androidwhisperer.ui;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.util.ArrayList;
import java.util.Locale;

import de.switchconsulting.androidwhisperer.AndroidWhisperer;
import de.switchconsulting.androidwhisperer.AndroidWhispererOptions;
import de.switchconsulting.androidwhisperer.ModelDownloadListener;
import de.switchconsulting.androidwhisperer.ModelManager;
import de.switchconsulting.whisper.R;
import de.switchconsulting.androidwhisperer.WhisperExecutors;
import de.switchconsulting.androidwhisperer.WhisperModel;
import de.switchconsulting.androidwhisperer.service.WhisperRecognitionService;

/**
 * System Speech Recognition Activity supporting {@link RecognizerIntent#ACTION_RECOGNIZE_SPEECH}
 * and {@link RecognizerIntent#ACTION_WEB_SEARCH}.
 * <p>
 * Displays a voice prompt dialog UI with prompt text, real-time visualizer animation during recording,
 * triggers {@link AndroidWhisperer} speech-to-text recognition, and returns {@link #RESULT_OK} with
 * {@link RecognizerIntent#EXTRA_RESULTS}.
 * </p>
 *
 * @author Dirk Schnelle-Walka
 */
public class WhisperRecognizeActivity extends AppCompatActivity {

    private static final String TAG = "WhisperRecognizeAct";

    private TextView tvPrompt;
    private View viewVolumeRipple;
    private ImageView ivMic;
    private ProgressBar pbLoading;
    private ProgressBar pbDownloadProgress;
    private TextView tvStatus;
    private Button btnCancel;

    private AndroidWhisperer whisperer;
    private WhisperModel selectedModel = WhisperModel.TINY;
    private Locale selectedLocale;
    private boolean isListening = false;
    private ObjectAnimator pulseAnimator;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    prepareModelAndStartListening();
                } else {
                    Log.w(TAG, "Audio recording permission denied");
                    Toast.makeText(this, R.string.whisper_status_error, Toast.LENGTH_SHORT).show();
                    setResult(RESULT_CANCELED);
                    finish();
                }
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_whisper_recognize);

        tvPrompt = findViewById(R.id.tvPrompt);
        viewVolumeRipple = findViewById(R.id.viewVolumeRipple);
        ivMic = findViewById(R.id.ivMic);
        pbLoading = findViewById(R.id.pbLoading);
        pbDownloadProgress = findViewById(R.id.pbDownloadProgress);
        tvStatus = findViewById(R.id.tvStatus);
        btnCancel = findViewById(R.id.btnCancel);

        parseIntentData();
        setupUiInteractions();

        checkPermissionAndStart();
    }

    private void parseIntentData() {
        Intent intent = getIntent();
        if (intent != null) {
            String prompt = intent.getStringExtra(RecognizerIntent.EXTRA_PROMPT);
            if (prompt != null && !prompt.trim().isEmpty()) {
                tvPrompt.setText(prompt);
            } else {
                tvPrompt.setText(R.string.whisper_prompt_default);
            }

            String language = intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE);
            if (language == null) {
                language = intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL);
            }
            if (language != null && !language.trim().isEmpty()) {
                selectedLocale = Locale.forLanguageTag(language);
            }

            String modelExtra = intent.getStringExtra(WhisperRecognitionService.EXTRA_MODEL);
            selectedModel = resolveModel(modelExtra);
        }
    }

    private void setupUiInteractions() {
        ivMic.setOnClickListener(v -> {
            if (isListening) {
                stopListeningAndTranscribe();
            }
        });

        btnCancel.setOnClickListener(v -> cancelAndFinish());
    }

    private void checkPermissionAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            prepareModelAndStartListening();
        } else {
            requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    private void prepareModelAndStartListening() {
        if (ModelManager.isModelDownloaded(this, selectedModel)) {
            startListening();
        } else {
            downloadModelAndStartListening();
        }
    }

    private void downloadModelAndStartListening() {
        pbDownloadProgress.setVisibility(View.VISIBLE);
        pbDownloadProgress.setIndeterminate(false);
        pbDownloadProgress.setProgress(0);
        tvStatus.setText(getString(R.string.whisper_status_downloading, 0));

        ModelManager.ensureModelAsync(this, selectedModel, new ModelDownloadListener() {
            @Override
            public void onProgress(long bytesDownloaded, long totalBytes) {
                runOnUiThread(() -> {
                    if (totalBytes > 0) {
                        int progress = (int) ((bytesDownloaded * 100) / totalBytes);
                        pbDownloadProgress.setIndeterminate(false);
                        pbDownloadProgress.setProgress(progress);
                        tvStatus.setText(getString(R.string.whisper_status_downloading, progress));
                    } else {
                        pbDownloadProgress.setIndeterminate(true);
                    }
                });
            }

            @Override
            public void onSuccess(@NonNull File modelFile) {
                runOnUiThread(() -> {
                    pbDownloadProgress.setVisibility(View.GONE);
                    startListening();
                });
            }

            @Override
            public void onError(@NonNull Exception error) {
                runOnUiThread(() -> {
                    Log.e(TAG, "Model download failed", error);
                    pbDownloadProgress.setVisibility(View.GONE);
                    tvStatus.setText(getString(R.string.whisper_status_error, error.getMessage()));
                    setResult(RESULT_CANCELED);
                    finish();
                });
            }
        });
    }

    private void startListening() {
        tvStatus.setText(R.string.whisper_status_listening);
        startRipplePulseAnimation();

        WhisperExecutors.getDefaultExecutor().execute(() -> {
            try {
                if (whisperer == null) {
                    whisperer = new AndroidWhisperer();
                }
                whisperer.init(getApplicationContext(), selectedModel);

                AndroidWhispererOptions options = AndroidWhispererOptions.defaults()
                        .withLocale(selectedLocale);

                whisperer.startListening(options);
                runOnUiThread(() -> isListening = true);
            } catch (Exception e) {
                Log.e(TAG, "Failed to start listening", e);
                runOnUiThread(() -> {
                    tvStatus.setText(getString(R.string.whisper_status_error, e.getMessage()));
                    setResult(RESULT_CANCELED);
                    finish();
                });
            }
        });
    }

    private void stopListeningAndTranscribe() {
        if (!isListening || whisperer == null) {
            return;
        }

        isListening = false;
        stopRipplePulseAnimation();

        ivMic.setVisibility(View.GONE);
        pbLoading.setVisibility(View.VISIBLE);
        tvStatus.setText(R.string.whisper_status_processing);
        btnCancel.setEnabled(false);

        whisperer.stopListening().whenComplete((result, throwable) -> runOnUiThread(() -> {
            if (throwable != null) {
                Log.e(TAG, "Transcription failed", throwable);
                Toast.makeText(this, getString(R.string.whisper_status_error, throwable.getMessage()), Toast.LENGTH_SHORT).show();
                setResult(RESULT_CANCELED);
            } else {
                String text = result.getText().trim();
                if (text.isEmpty()) {
                    tvStatus.setText(R.string.whisper_status_no_match);
                    setResult(RESULT_CANCELED);
                } else {
                    Intent data = new Intent();
                    ArrayList<String> matches = new ArrayList<>();
                    matches.add(text);
                    data.putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, matches);
                    data.putExtra(RecognizerIntent.EXTRA_CONFIDENCE_SCORES, new float[]{1.0f});
                    setResult(RESULT_OK, data);
                }
            }
            cleanupAndFinish();
        }));
    }

    private void startRipplePulseAnimation() {
        if (pulseAnimator == null) {
            PropertyValuesHolder scaleX = PropertyValuesHolder.ofFloat(View.SCALE_X, 1.0f, 1.35f);
            PropertyValuesHolder scaleY = PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.0f, 1.35f);
            PropertyValuesHolder alpha = PropertyValuesHolder.ofFloat(View.ALPHA, 0.8f, 0.2f);

            pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(viewVolumeRipple, scaleX, scaleY, alpha);
            pulseAnimator.setDuration(900);
            pulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
            pulseAnimator.setRepeatMode(ValueAnimator.REVERSE);
        }
        pulseAnimator.start();
    }

    private void stopRipplePulseAnimation() {
        if (pulseAnimator != null && pulseAnimator.isRunning()) {
            pulseAnimator.cancel();
        }
        viewVolumeRipple.setScaleX(1.0f);
        viewVolumeRipple.setScaleY(1.0f);
        viewVolumeRipple.setAlpha(1.0f);
    }

    private void cancelAndFinish() {
        if (isListening && whisperer != null) {
            try {
                whisperer.cancelListening();
            } catch (Exception ignored) {
            }
        }
        setResult(RESULT_CANCELED);
        cleanupAndFinish();
    }

    private void cleanupAndFinish() {
        stopRipplePulseAnimation();
        if (whisperer != null) {
            try {
                whisperer.close();
            } catch (Exception ignored) {
            }
            whisperer = null;
        }
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cleanupAndFinish();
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
