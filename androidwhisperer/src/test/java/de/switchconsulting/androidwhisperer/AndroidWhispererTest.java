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

package de.switchconsulting.androidwhisperer;

import androidx.annotation.NonNull;

import com.sun.jna.Pointer;

import org.junit.Test;

import de.switchconsulting.androidwhisperer.internal.WhisperBridge;
import de.switchconsulting.androidwhisperer.internal.WhisperProgressCallback;
import de.switchconsulting.androidwhisperer.internal.WhisperSegmentCallback;
import de.switchconsulting.androidwhisperer.model.SegmentResult;
import de.switchconsulting.androidwhisperer.model.TranscriptionResult;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

/**
 * Unit tests for {@link AndroidWhisperer}.
 *
 * @author Dirk Schnelle-Walka
 */
public class AndroidWhispererTest {

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    private static Object defaultProxyReturn(Object proxy, Method method, Object[] args) {
        String name = method.getName();
        switch (name) {
            case "equals" -> {
                return args != null && args.length > 0 && proxy == args[0];
            }
            case "hashCode" -> {
                return System.identityHashCode(proxy);
            }
            case "toString" -> {
                return "WhisperBridgeProxy";
            }
            default -> {
                Class<?> returnType = method.getReturnType();
                if (returnType == boolean.class || returnType == Boolean.class) {
                    return false;
                }
                if (returnType == int.class || returnType == Integer.class) {
                    return 0;
                }
                if (returnType == long.class || returnType == Long.class) {
                    return 0L;
                }
                return null;
            }
        }
    }

    @Test(expected = IllegalArgumentException.class)
    @SuppressWarnings("resource")
    public void constructor_nullBridge_throws() {
        new AndroidWhisperer(null);
    }

    @Test
    public void detectLanguage_success() {
        WhisperBridge initBridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_lang_str" -> "en";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(initBridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            String lang = w.detectLanguage(new float[]{0.1f, 0.2f});
            assertEquals("en", lang);
        }
    }

    @Test
    public void transcribe_successWithPauses() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_full_n_segments" -> 1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "Hello world";
                    case "whisper_full_n_tokens" -> 2;
                    case "whisper_full_get_token_t0" -> ((int) args[2]) == 0 ? 0L : 60L;
                    case "whisper_full_get_token_t1" -> ((int) args[2]) == 0 ? 30L : 90L;
                    case "whisper_full_get_token_text" -> ((int) args[2]) == 0 ? " Hello" : " world";
                    case "whisper_lang_str" -> "en";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            TranscriptionResult result = w.transcribe(new float[]{0.1f}, AndroidWhispererOptions.defaults());
            assertNotNull(result);
            assertEquals("Hello world", result.getText());
            assertEquals(Locale.ENGLISH, result.getLanguage());
            assertEquals(1, result.getSegments().size());
        }
    }

    @Test
    public void transcribe_withListener_invokesCallbacks() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_bridge_transcribe_with_callback" -> {
                        WhisperSegmentCallback segCb = (WhisperSegmentCallback) args[8];
                        WhisperProgressCallback progCb = (WhisperProgressCallback) args[9];
                        if (segCb != null) {
                            segCb.onNewSegment(0, "Incremental text", 0L, 500L, null);
                        }
                        if (progCb != null) {
                            progCb.onProgress(50, null);
                        }
                        yield 0;
                    }
                    case "whisper_full_n_segments" -> 1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 50L;
                    case "whisper_full_get_segment_text" -> "Incremental text";
                    case "whisper_lang_str" -> "en";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        AtomicBoolean segmentCalled = new AtomicBoolean(false);
        AtomicInteger lastProgress = new AtomicInteger(0);
        AtomicReference<Locale> detectedLocaleRef = new AtomicReference<>();

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            w.addListener(new TranscriptionListener() {
                @Override
                public void onNewSegment(@NonNull SegmentResult segment, @NonNull String accumulatedTranscript) {
                    segmentCalled.set(true);
                    assertEquals("Incremental text", segment.getText());
                    assertEquals("Incremental text", accumulatedTranscript);
                }

                @Override
                public void onProgress(int progressPercent) {
                    lastProgress.set(progressPercent);
                }

                @Override
                public void onError(@NonNull TranscriptionException exception) {
                    fail("Unexpected transcription error: " + exception.getMessage());
                }

                @Override
                public void onLanguageDetected(@NonNull Locale locale) {
                    detectedLocaleRef.set(locale);
                }
            });

            TranscriptionResult result = w.transcribe(new float[]{0.1f});
            assertNotNull(result);
            assertTrue(segmentCalled.get());
            assertEquals(50, lastProgress.get());
            assertEquals(Locale.ENGLISH, detectedLocaleRef.get());
        }
    }

    @Test
    public void transcribe_nativeFailure_throws() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_bridge_detect_language", "whisper_bridge_transcribe" -> -1;
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            w.transcribe(new float[]{0.1f});
            fail("Expected TranscriptionException");
        } catch (TranscriptionException e) {
            assertEquals("Whisper inference failed with code -1", e.getMessage());
        }
    }

    @Test
    public void transcribe_nativeFailure_notifiesListenerOnError() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_bridge_detect_language", "whisper_bridge_transcribe_with_callback" -> -1;
                    default -> defaultProxyReturn(proxy, method, args);
                });

        AtomicBoolean errorCalled = new AtomicBoolean(false);

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            w.addListener(new TranscriptionListener() {
                @Override
                public void onNewSegment(@NonNull SegmentResult segment, @NonNull String accumulatedTranscript) {
                }

                @Override
                public void onProgress(int progressPercent) {
                }

                @Override
                public void onError(@NonNull TranscriptionException exception) {
                    errorCalled.set(true);
                    assertEquals("Whisper inference failed with code -1", exception.getMessage());
                }
            });

            w.transcribe(new float[]{0.1f});
            fail("Expected TranscriptionException");
        } catch (TranscriptionException e) {
            assertEquals("Whisper inference failed with code -1", e.getMessage());
            assertTrue(errorCalled.get());
        }
    }

    @Test
    public void transcribe_preselectedLanguage_multilingualModel_success() {
        AtomicReference<String> passedLanguage = new AtomicReference<>();
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_is_multilingual", "whisper_full_n_segments" -> 1;
                    case "whisper_lang_id" -> "de".equals(args[0]) ? 2 : -1;
                    case "whisper_bridge_transcribe" -> {
                        passedLanguage.set((String) args[4]);
                        yield 0;
                    }
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "Hallo Welt";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            AndroidWhispererOptions options = AndroidWhispererOptions.defaults()
                    .withPauseMode(PauseMode.BOTH)
                    .withSegmentPauseThresholdMs(300)
                    .withTokenPauseThresholdMs(100)
                    .withLocale(Locale.GERMAN);
            TranscriptionResult result = w.transcribe(new float[]{0.1f}, options);
            assertNotNull(result);
            assertEquals("Hallo Welt", result.getText());
            assertEquals(Locale.GERMAN, result.getLanguage());
            assertEquals("de", passedLanguage.get());
        }
    }

    @Test
    public void transcribe_preselectedLanguage_englishOnlyModel_englishAllowed() {
        AtomicReference<String> passedLanguage = new AtomicReference<>();
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_is_multilingual" -> 0;
                    case "whisper_bridge_transcribe" -> {
                        passedLanguage.set((String) args[4]);
                        yield 0;
                    }
                    case "whisper_full_n_segments" -> 1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "Hello world";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            AndroidWhispererOptions options = AndroidWhispererOptions.defaults()
                    .withPauseMode(PauseMode.BOTH)
                    .withSegmentPauseThresholdMs(300)
                    .withTokenPauseThresholdMs(100)
                    .withLocale(Locale.ENGLISH);
            TranscriptionResult result = w.transcribe(new float[]{0.1f}, options);
            assertNotNull(result);
            assertEquals(Locale.ENGLISH, result.getLanguage());
            assertEquals("en", passedLanguage.get());
        }
    }

    @Test
    public void transcribe_preselectedLanguage_englishOnlyModel_nonEnglishThrowsException() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_is_multilingual" -> 0; // English only
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            AndroidWhispererOptions options = AndroidWhispererOptions.defaults()
                    .withPauseMode(PauseMode.BOTH)
                    .withSegmentPauseThresholdMs(300)
                    .withTokenPauseThresholdMs(100)
                    .withLocale(Locale.GERMAN);
            w.transcribe(new float[]{0.1f}, options);
            fail("Expected LanguageNotSupportedException");
        } catch (LanguageNotSupportedException e) {
            assertEquals(Locale.GERMAN, e.getLocale());
            assertNotNull(e.getMessage());
            assertTrue(e.getMessage().contains("Language not supported"));
        }
    }

    @Test
    public void transcribe_preselectedLanguage_multilingualModel_unsupportedLanguageThrowsException() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_is_multilingual" -> 1;
                    case "whisper_lang_id" -> -1; // Unsupported
                    default -> defaultProxyReturn(proxy, method, args);
                });

        Locale unsupportedLocale = new Locale("xyz");
        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            AndroidWhispererOptions options = AndroidWhispererOptions.defaults()
                    .withPauseMode(PauseMode.BOTH)
                    .withSegmentPauseThresholdMs(300)
                    .withTokenPauseThresholdMs(100)
                    .withLocale(unsupportedLocale);
            w.transcribe(new float[]{0.1f}, options);
            fail("Expected LanguageNotSupportedException");
        } catch (LanguageNotSupportedException e) {
            assertEquals(unsupportedLocale, e.getLocale());
            assertNotNull(e.getMessage());
            assertTrue(e.getMessage().contains("Language not supported"));
        }
    }

    @Test
    public void transcribe_preselectedLanguage_emptyLanguageCode_throwsException() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_is_multilingual" -> 1;
                    default -> defaultProxyReturn(proxy, method, args);
                });

        Locale emptyLocale = new Locale("");
        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            AndroidWhispererOptions options = AndroidWhispererOptions.defaults()
                    .withPauseMode(PauseMode.BOTH)
                    .withSegmentPauseThresholdMs(300)
                    .withTokenPauseThresholdMs(100)
                    .withLocale(emptyLocale);
            w.transcribe(new float[]{0.1f}, options);
            fail("Expected LanguageNotSupportedException");
        } catch (LanguageNotSupportedException e) {
            assertEquals(emptyLocale, e.getLocale());
            assertNotNull(e.getMessage());
            assertTrue(e.getMessage().contains("Language not supported"));
        }
    }

    @Test
    public void transcribe_preselectedLanguage_notifiesListenerOnError() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_is_multilingual" -> 0; // English only
                    default -> defaultProxyReturn(proxy, method, args);
                });

        AtomicBoolean listenerNotified = new AtomicBoolean(false);

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            w.addListener(new TranscriptionListener() {
                @Override
                public void onNewSegment(@NonNull SegmentResult segment, @NonNull String accumulatedTranscript) {
                }

                @Override
                public void onProgress(int progressPercent) {
                }

                @Override
                public void onError(@NonNull TranscriptionException exception) {
                    listenerNotified.set(true);
                    assertTrue(exception instanceof LanguageNotSupportedException);
                    assertEquals(Locale.GERMAN, ((LanguageNotSupportedException) exception).getLocale());
                }
            });

            AndroidWhispererOptions options = AndroidWhispererOptions.defaults()
                    .withPauseMode(PauseMode.BOTH)
                    .withSegmentPauseThresholdMs(300)
                    .withTokenPauseThresholdMs(100)
                    .withLocale(Locale.GERMAN);
            w.transcribe(new float[]{0.1f}, options);
            fail("Expected LanguageNotSupportedException");
        } catch (LanguageNotSupportedException e) {
            assertTrue(listenerNotified.get());
        }
    }

    @Test
    public void transcribe_preselectedLanguage_usesLoadedWhisperModelDirectly() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_is_multilingual" -> 1;
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("ggml-tiny.bin"));
            // German is supported by multilingual model
            AndroidWhispererOptions germanOpts = AndroidWhispererOptions.defaults()
                    .withPauseMode(PauseMode.BOTH)
                    .withSegmentPauseThresholdMs(300)
                    .withTokenPauseThresholdMs(100)
                    .withLocale(Locale.GERMAN);
            assertNotNull(w.transcribe(new float[]{0.1f}, germanOpts));
        }
    }

    @Test
    public void transcribe_predefinedLanguage_doesNotNotifyLanguageDetected() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_is_multilingual" -> 1;
                    case "whisper_lang_id" -> "de".equals(args[0]) ? 2 : -1;
                    default -> defaultProxyReturn(proxy, method, args);
                });

        AtomicBoolean languageDetectedCalled = new AtomicBoolean(false);

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            w.addListener(new TranscriptionListener() {
                @Override
                public void onNewSegment(@NonNull SegmentResult segment, @NonNull String accumulatedTranscript) {
                }

                @Override
                public void onProgress(int progressPercent) {
                }

                @Override
                public void onError(@NonNull TranscriptionException exception) {
                }

                @Override
                public void onLanguageDetected(@NonNull Locale locale) {
                    languageDetectedCalled.set(true);
                }
            });

            AndroidWhispererOptions options = AndroidWhispererOptions.defaults()
                    .withPauseMode(PauseMode.BOTH)
                    .withSegmentPauseThresholdMs(300)
                    .withTokenPauseThresholdMs(100)
                    .withLocale(Locale.GERMAN);
            TranscriptionResult result = w.transcribe(new float[]{0.1f}, options);
            assertNotNull(result);
            assertFalse(languageDetectedCalled.get());
        }
    }

    @Test
    public void transcribeAsync_success() throws Exception {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_full_n_segments" -> 1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "Async hello";
                    case "whisper_lang_str" -> "en";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            TranscriptionResult result = w.transcribeAsync(new float[]{0.1f}).get();
            assertNotNull(result);
            assertEquals("Async hello", result.getText());
        }
    }

    @Test
    public void transcribeAsync_withCustomExecutor() throws Exception {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_full_n_segments" -> 1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "Custom Executor hello";
                    case "whisper_lang_str" -> "en";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            java.util.concurrent.atomic.AtomicBoolean executedOnCustom = new java.util.concurrent.atomic.AtomicBoolean(false);
            java.util.concurrent.Executor customExecutor = command -> {
                executedOnCustom.set(true);
                command.run();
            };

            TranscriptionResult result = w.transcribeAsync(new float[]{0.1f}, customExecutor).get();
            assertNotNull(result);
            assertEquals("Custom Executor hello", result.getText());
            assertTrue(executedOnCustom.get());
        }
    }

    @Test
    public void transcribeAsync_stream_success() throws Exception {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_full_n_segments", "whisper_is_multilingual" -> 1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "Async stream hello";
                    case "whisper_lang_str" -> "en";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            byte[] pcmData = new byte[320]; // 160 PCM16 samples
            java.io.ByteArrayInputStream in = new java.io.ByteArrayInputStream(pcmData);
            TranscriptionResult result = w.transcribeAsync(in).get();
            assertNotNull(result);
            assertEquals("Async stream hello", result.getText());
        }
    }

    @Test
    public void transcribeAsync_stream_withCustomExecutor() throws Exception {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_full_n_segments", "whisper_is_multilingual" -> 1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "Custom Executor stream hello";
                    case "whisper_lang_str" -> "en";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            java.util.concurrent.atomic.AtomicBoolean executedOnCustom = new java.util.concurrent.atomic.AtomicBoolean(false);
            java.util.concurrent.Executor customExecutor = command -> {
                executedOnCustom.set(true);
                command.run();
            };

            byte[] pcmData = new byte[320];
            java.io.ByteArrayInputStream in = new java.io.ByteArrayInputStream(pcmData);
            TranscriptionResult result = w.transcribeAsync(in, customExecutor).get();
            assertNotNull(result);
            assertEquals("Custom Executor stream hello", result.getText());
            assertTrue(executedOnCustom.get());
        }
    }

    @Test
    public void transcribe_byteArray_wavBytes_success() throws Exception {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_full_n_segments", "whisper_is_multilingual" -> 1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "ByteArray WAV hello";
                    case "whisper_lang_str" -> "en";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            byte[] wavBytes = de.switchconsulting.androidwhisperer.audio.AudioUtils.buildWavHeader(320, 16000, 1, 16);
            byte[] fullBytes = new byte[wavBytes.length + 320];
            System.arraycopy(wavBytes, 0, fullBytes, 0, wavBytes.length);

            TranscriptionResult result = w.transcribe(fullBytes);
            assertNotNull(result);
            assertEquals("ByteArray WAV hello", result.getText());
        }
    }

    @Test
    public void transcribe_byteArray_pcmBytes_success() throws Exception {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_full_n_segments", "whisper_is_multilingual" -> 1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "ByteArray PCM hello";
                    case "whisper_lang_str" -> "en";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            byte[] pcmData = new byte[320];
            TranscriptionResult result = w.transcribe(pcmData);
            assertNotNull(result);
            assertEquals("ByteArray PCM hello", result.getText());
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void transcribe_byteArray_null_throws() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            byte[] nullBytes = null;
            w.transcribe(nullBytes);
        }
    }

    @Test
    public void transcribe_byteArray_empty_returnsEmptyResult() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            TranscriptionResult result = w.transcribe(new byte[0]);
            assertNotNull(result);
            assertEquals("", result.getText());
            assertTrue(result.getSegments().isEmpty());
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void transcribe_inputStream_null_throws() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            InputStream nullStream = null;
            w.transcribe(nullStream);
        }
    }

    @Test
    public void transcribe_inputStream_empty_returnsEmptyResult() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            java.io.ByteArrayInputStream emptyStream = new java.io.ByteArrayInputStream(new byte[0]);
            TranscriptionResult result = w.transcribe(emptyStream);
            assertNotNull(result);
            assertEquals("", result.getText());
            assertTrue(result.getSegments().isEmpty());
        }
    }

    @Test
    public void transcribeAsync_byteArray_success() throws Exception {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_full_n_segments", "whisper_is_multilingual" -> 1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "Async byte array hello";
                    case "whisper_lang_str" -> "en";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            byte[] pcmData = new byte[320];
            TranscriptionResult result = w.transcribeAsync(pcmData).get();
            assertNotNull(result);
            assertEquals("Async byte array hello", result.getText());
        }
    }

    @Test
    public void transcribeAsync_byteArray_withExecutor() throws Exception {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_full_n_segments", "whisper_is_multilingual" -> 1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "Custom Executor byte array hello";
                    case "whisper_lang_str" -> "en";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            java.util.concurrent.atomic.AtomicBoolean executedOnCustom = new java.util.concurrent.atomic.AtomicBoolean(false);
            java.util.concurrent.Executor customExecutor = command -> {
                executedOnCustom.set(true);
                command.run();
            };

            byte[] pcmData = new byte[320];
            TranscriptionResult result = w.transcribeAsync(pcmData, customExecutor).get();
            assertNotNull(result);
            assertEquals("Custom Executor byte array hello", result.getText());
            assertTrue(executedOnCustom.get());
        }
    }

    @Test
    public void transcribeAsync_byteArray_withOptions() throws Exception {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_full_n_segments", "whisper_is_multilingual" -> 1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "Async bytes options hello";
                    case "whisper_lang_str" -> "en";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            byte[] pcmData = new byte[320];
            AndroidWhispererOptions options = AndroidWhispererOptions.defaults();
            TranscriptionResult result = w.transcribeAsync(pcmData, options).get();
            assertNotNull(result);
            assertEquals("Async bytes options hello", result.getText());
        }
    }

    @Test
    public void transcribeAsync_stream_withOptions() throws Exception {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_full_n_segments", "whisper_is_multilingual" -> 1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "Async stream options hello";
                    case "whisper_lang_str" -> "en";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            byte[] pcmData = new byte[320];
            InputStream stream = new java.io.ByteArrayInputStream(pcmData);
            AndroidWhispererOptions options = AndroidWhispererOptions.defaults();
            TranscriptionResult result = w.transcribeAsync(stream, options).get();
            assertNotNull(result);
            assertEquals("Async stream options hello", result.getText());
        }
    }

    @Test
    public void lifecycle_closedEngine_throws() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                AndroidWhispererTest::defaultProxyReturn);

        AndroidWhisperer w = new AndroidWhisperer(bridge);
        w.close();
        w.release();

        try {
            w.initModelFromFile(new File("dummy.bin"));
            fail("Expected IllegalStateException");
        } catch (IllegalStateException e) {
            assertEquals("Engine is closed", e.getMessage());
        }
    }

    @Test
    public void close_invokesWhisperFree() {
        AtomicInteger freeCount = new AtomicInteger(0);
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(1234L);
                    case "whisper_free" -> {
                        freeCount.incrementAndGet();
                        yield null;
                    }
                    default -> defaultProxyReturn(proxy, method, args);
                });

        AndroidWhisperer w = new AndroidWhisperer(bridge);
        w.initModelFromFile(new File("dummy.bin"));
        w.close();
        assertEquals(1, freeCount.get());

        // Calling close again should not double free
        w.close();
        assertEquals(1, freeCount.get());
    }

    @Test
    public void initModel_replacesAndFreesPreviousContextOnce() {
        AtomicInteger freeCount = new AtomicInteger(0);
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(1234L);
                    case "whisper_free" -> {
                        freeCount.incrementAndGet();
                        yield null;
                    }
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("model1.bin"));
            assertEquals(0, freeCount.get());
            w.initModelFromFile(new File("model2.bin"));
            assertEquals(1, freeCount.get());
        }
        assertEquals(2, freeCount.get());
    }

    @Test
    public void transcribe_withTranslationEnabled_setsTranslatedLanguageToEnglish() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_is_multilingual", "whisper_full_n_segments" -> 1;
                    case "whisper_lang_id" -> "de".equals(args[0]) ? 2 : -1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "Hello";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            AndroidWhispererOptions options = AndroidWhispererOptions.defaults()
                    .withLocale(Locale.GERMAN)
                    .withTranslate(true);
            TranscriptionResult result = w.transcribe(new float[]{0.1f}, options);
            assertNotNull(result);
            assertEquals(Locale.GERMAN, result.getLanguage());
            assertEquals(Locale.ENGLISH, result.getTranslatedLanguage());
        }
    }

    @Test
    public void transcribe_withTranslationDisabled_setsTranslatedLanguageToNull() {
        WhisperBridge bridge = (WhisperBridge) Proxy.newProxyInstance(
                WhisperBridge.class.getClassLoader(),
                new Class<?>[]{WhisperBridge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "whisper_init_from_file" -> new Pointer(999L);
                    case "whisper_is_multilingual", "whisper_full_n_segments" -> 1;
                    case "whisper_lang_id" -> "de".equals(args[0]) ? 2 : -1;
                    case "whisper_full_get_segment_t0" -> 0L;
                    case "whisper_full_get_segment_t1" -> 100L;
                    case "whisper_full_get_segment_text" -> "Hallo";
                    default -> defaultProxyReturn(proxy, method, args);
                });

        try (AndroidWhisperer w = new AndroidWhisperer(bridge)) {
            w.initModelFromFile(new File("dummy.bin"));
            AndroidWhispererOptions options = AndroidWhispererOptions.defaults()
                    .withLocale(Locale.GERMAN)
                    .withTranslate(false);
            TranscriptionResult result = w.transcribe(new float[]{0.1f}, options);
            assertNotNull(result);
            assertEquals(Locale.GERMAN, result.getLanguage());
            assertNull(result.getTranslatedLanguage());
        }
    }
}
