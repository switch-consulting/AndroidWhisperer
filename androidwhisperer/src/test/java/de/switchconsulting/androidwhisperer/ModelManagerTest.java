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

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * @author Dirk Schnelle-Walka
 */
public class ModelManagerTest {

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test(expected = IllegalArgumentException.class)
    @SuppressWarnings("ConstantConditions")
    public void whisperModel_throwsOnNullVariant() {
        new WhisperModel(null, "file.bin");
    }

    @Test(expected = IllegalArgumentException.class)
    public void whisperModel_throwsOnEmptyVariant() {
        new WhisperModel("   ", "file.bin");
    }

    @Test(expected = IllegalArgumentException.class)
    @SuppressWarnings("ConstantConditions")
    public void whisperModel_throwsOnNullFileName() {
        new WhisperModel("variant", null);
    }

    @Test(expected = IllegalArgumentException.class)
    @SuppressWarnings("ConstantConditions")
    public void getModelsDir_throwsOnNullContext() {
        ModelManager.getModelsDir(null);
    }

    @Test
    public void whisperModel_properties() {
        assertEquals("tiny", WhisperModel.TINY.getVariant());
        assertEquals("ggml-tiny.bin", WhisperModel.TINY.getFileName());
        assertEquals("https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin", WhisperModel.TINY.getDownloadUrl());
        assertEquals(77691713L, WhisperModel.TINY.getDownloadSize());

        assertEquals("base", WhisperModel.BASE.getVariant());
        assertEquals("ggml-base.bin", WhisperModel.BASE.getFileName());
        assertEquals("https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin", WhisperModel.BASE.getDownloadUrl());
        assertEquals(147951465L, WhisperModel.BASE.getDownloadSize());
    }

    @Test
    public void whisperModel_downloadSizes() throws Exception {
        assertEquals(77691713L, WhisperModel.TINY.getDownloadSize());
        assertEquals(77704715L, WhisperModel.TINY_EN.getDownloadSize());
        assertEquals(147951465L, WhisperModel.BASE.getDownloadSize());
        assertEquals(147964211L, WhisperModel.BASE_EN.getDownloadSize());
        assertEquals(487601967L, WhisperModel.SMALL.getDownloadSize());
        assertEquals(487614201L, WhisperModel.SMALL_EN.getDownloadSize());
        assertEquals(1533763059L, WhisperModel.MEDIUM.getDownloadSize());
        assertEquals(1533774781L, WhisperModel.MEDIUM_EN.getDownloadSize());
        assertEquals(3094623691L, WhisperModel.LARGE.getDownloadSize());

        WhisperModel customModelNoSize = new WhisperModel("custom", "file.bin", URI.create("https://example.com/file.bin").toURL());
        assertEquals(-1L, customModelNoSize.getDownloadSize());

        WhisperModel customModelWithSize = new WhisperModel("custom", "file.bin", URI.create("https://example.com/file.bin").toURL(), 12345L);
        assertEquals(12345L, customModelWithSize.getDownloadSize());
    }

    @Test
    public void whisperModel_supportedLocales() throws Exception {
        // Predefined multilingual models
        WhisperModel[] multilingualModels = new WhisperModel[] {
                WhisperModel.TINY, WhisperModel.BASE, WhisperModel.SMALL, WhisperModel.MEDIUM, WhisperModel.LARGE
        };
        for (WhisperModel m : multilingualModels) {
            List<Locale> locales = m.getSupportedLocales();
            assertNotNull(locales);
            assertEquals(100, locales.size());
            assertEquals(locales, m.getLocales());
            assertTrue(m.isLocaleSupported(Locale.GERMAN));
            assertTrue(m.isLocaleSupported(Locale.ENGLISH));
            assertTrue(m.isLanguageSupported("de"));
            assertTrue(m.isLanguageSupported("en"));
        }

        // Predefined English-only models
        WhisperModel[] englishModels = new WhisperModel[] {
                WhisperModel.TINY_EN, WhisperModel.BASE_EN, WhisperModel.SMALL_EN, WhisperModel.MEDIUM_EN
        };
        for (WhisperModel m : englishModels) {
            List<Locale> locales = m.getSupportedLocales();
            assertNotNull(locales);
            assertEquals(1, locales.size());
            assertEquals(Locale.ENGLISH, locales.get(0));
            assertTrue(m.isLocaleSupported(Locale.ENGLISH));
            assertFalse(m.isLocaleSupported(Locale.GERMAN));
            assertTrue(m.isLanguageSupported("en"));
            assertFalse(m.isLanguageSupported("de"));
        }

        // Custom model with explicit locales
        List<Locale> customLocales = Arrays.asList(Locale.GERMAN, Locale.FRENCH);
        WhisperModel customModel1 = new WhisperModel("custom-de-fr", "file.bin", customLocales);
        assertEquals(2, customModel1.getSupportedLocales().size());
        assertTrue(customModel1.isLocaleSupported(Locale.GERMAN));

        WhisperModel customModel2 = new WhisperModel("custom-url", "file.bin", URI.create("https://example.com/file.bin").toURL(), customLocales);
        assertEquals(2, customModel2.getSupportedLocales().size());

        WhisperModel customModel3 = new WhisperModel("custom-url-size", "file.bin", URI.create("https://example.com/file.bin").toURL(), 1234L, customLocales);
        assertEquals(2, customModel3.getSupportedLocales().size());

        // Custom model with auto-detected english variant
        WhisperModel customEnModel = new WhisperModel("my-model.en", "file.bin");
        assertEquals(1, customEnModel.getSupportedLocales().size());
        assertTrue(customEnModel.isLocaleSupported(Locale.ENGLISH));
        assertFalse(customEnModel.isLocaleSupported(Locale.GERMAN));
    }

    @Test(expected = UnsupportedOperationException.class)
    public void whisperModel_supportedLocales_unmodifiable() {
        WhisperModel.TINY.getSupportedLocales().add(Locale.ENGLISH);
    }

    @Test
    public void modelDownloadListener_onProgressCallback() {
        java.util.concurrent.atomic.AtomicLong downloadedBytes = new java.util.concurrent.atomic.AtomicLong(-1);
        java.util.concurrent.atomic.AtomicLong totalBytesVal = new java.util.concurrent.atomic.AtomicLong(-1);

        ModelDownloadListener listener = new ModelDownloadListener() {
            @Override
            public void onProgress(long bytesDownloaded, long totalBytes) {
                downloadedBytes.set(bytesDownloaded);
                totalBytesVal.set(totalBytes);
            }

            @Override
            public void onSuccess(@NonNull File modelFile) {}

            @Override
            public void onError(@NonNull Exception error) {}
        };

        listener.onProgress(1000L, 5000L);
        assertEquals(1000L, downloadedBytes.get());
        assertEquals(5000L, totalBytesVal.get());
    }

    @Test
    public void customWhisperModel_instantiation() throws Exception {
        WhisperModel customModel = new WhisperModel("custom", "ggml-custom.bin", URI.create("https://example.com/ggml-custom.bin").toURL());

        assertEquals("custom", customModel.getVariant());
        assertEquals("ggml-custom.bin", customModel.getFileName());
        assertEquals("https://example.com/ggml-custom.bin", customModel.getDownloadUrl());
        assertNotNull(customModel.getLocalFile(new android.content.ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return temporaryFolder.getRoot();
            }
        }));
    }

    @Test(expected = IOException.class)
    public void modelManager_ensureModel_throwsIOExceptionOnFailedDownload() throws Exception {
        android.content.Context mockContext = new android.content.ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return temporaryFolder.getRoot();
            }
        };
        WhisperModel nonExistentModel = new WhisperModel("nonexistent-variant", "ggml-nonexistent.bin", URI.create("http://invalid.domain.that.does.not.exist.local/model.bin").toURL());
        ModelManager.ensureModel(mockContext, nonExistentModel);
    }

    @Test
    public void modelManager_ensureModel_returnsExistingLocalFile() throws Exception {
        android.content.Context mockContext = new android.content.ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return temporaryFolder.getRoot();
            }
        };

        File modelsDir = ModelManager.getModelsDir(mockContext);
        File localModel = new File(modelsDir, "ggml-local.bin");
        try (FileOutputStream out = new FileOutputStream(localModel)) {
            out.write("fake model data".getBytes());
        }

        WhisperModel model = new WhisperModel("local", "ggml-local.bin", URI.create("https://example.com/unused").toURL());
        assertTrue(ModelManager.isModelAvailable(mockContext, model));

        File result = ModelManager.ensureModel(mockContext, model);
        assertEquals(localModel.getAbsolutePath(), result.getAbsolutePath());
    }

    @Test
    public void modelManager_isModelAvailable_returnsFalseForNullContextOrModel() {
        assertFalse(ModelManager.isModelAvailable(null, WhisperModel.BASE));
        assertFalse(ModelManager.isModelAvailable(null, null));
        android.content.Context mockContext = new android.content.ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return temporaryFolder.getRoot();
            }
        };
        assertFalse(ModelManager.isModelAvailable(mockContext, null));
    }

    @Test
    public void modelManager_isModelAvailable_returnsTrueForModelWithDownloadUrl() {
        android.content.Context mockContext = new android.content.ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return temporaryFolder.getRoot();
            }
        };
        assertTrue(ModelManager.isModelAvailable(mockContext, WhisperModel.BASE));
    }

    @Test(expected = NullPointerException.class)
    @SuppressWarnings("ConstantConditions")
    public void initModelFromFile_throwsOnNullFile() {
        de.switchconsulting.androidwhisperer.internal.WhisperBridge dummyBridge =
                (de.switchconsulting.androidwhisperer.internal.WhisperBridge)
                        java.lang.reflect.Proxy.newProxyInstance(
                                de.switchconsulting.androidwhisperer.internal.WhisperBridge.class.getClassLoader(),
                                new Class<?>[]{de.switchconsulting.androidwhisperer.internal.WhisperBridge.class},
                                ModelManagerTest::defaultProxyReturn);

        try (AndroidWhisperer whisperer = new AndroidWhisperer(dummyBridge)) {
            whisperer.initModelFromFile(null);
        }
    }

    private static Object defaultProxyReturn(Object proxy, java.lang.reflect.Method method, Object[] args) {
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

    @Test(expected = IOException.class)
    public void downloadModelFromUrl_throwsOnInvalidHost() throws Exception {
        File targetFile = new File(temporaryFolder.getRoot(), "invalid.bin");
        ModelManager.downloadModelFromUrl("http://invalid.domain.that.does.not.exist.local/model.bin", targetFile);
    }

    @Test
    public void ensureModelAsync_callsOnSuccessForExistingLocalFile() throws Exception {
        android.content.Context mockContext = new android.content.ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return temporaryFolder.getRoot();
            }
        };

        File modelsDir = ModelManager.getModelsDir(mockContext);
        File localModel = new File(modelsDir, "ggml-local-async.bin");
        try (FileOutputStream out = new FileOutputStream(localModel)) {
            out.write("fake model data".getBytes());
        }

        WhisperModel model = new WhisperModel("local-async", "ggml-local-async.bin", URI.create("https://example.com/unused").toURL());
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicReference<File> resultFile = new java.util.concurrent.atomic.AtomicReference<>();

        ModelManager.ensureModelAsync(mockContext, model, new ModelDownloadListener() {
            @Override
            public void onSuccess(@NonNull File modelFile) {
                resultFile.set(modelFile);
                latch.countDown();
            }

            @Override
            public void onError(@NonNull Exception error) {
                latch.countDown();
            }
        });

        assertTrue(latch.await(5, java.util.concurrent.TimeUnit.SECONDS));
        assertNotNull(resultFile.get());
        assertEquals(localModel.getAbsolutePath(), resultFile.get().getAbsolutePath());
    }

    @Test
    public void ensureModelAsync_callsOnErrorOnDownloadFailure() throws Exception {
        android.content.Context mockContext = new android.content.ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return temporaryFolder.getRoot();
            }
        };

        WhisperModel nonExistentModel = new WhisperModel("invalid-host-model", "ggml-invalid.bin", URI.create("http://invalid.domain.that.does.not.exist.local/model.bin").toURL());
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicReference<Exception> resultError = new java.util.concurrent.atomic.AtomicReference<>();

        ModelManager.ensureModelAsync(mockContext, nonExistentModel, new ModelDownloadListener() {
            @Override
            public void onSuccess(@NonNull File modelFile) {
                latch.countDown();
            }

            @Override
            public void onError(@NonNull Exception error) {
                resultError.set(error);
                latch.countDown();
            }
        });

        assertTrue(latch.await(5, java.util.concurrent.TimeUnit.SECONDS));
        assertNotNull(resultError.get());
    }

    @Test
    public void downloadModelAsync_callsOnErrorOnFailure() throws Exception {
        android.content.Context mockContext = new android.content.ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return temporaryFolder.getRoot();
            }
        };

        WhisperModel invalidModel = new WhisperModel("invalid-host", "ggml-invalid2.bin", URI.create("http://invalid.domain.that.does.not.exist.local/model.bin").toURL());
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicReference<Exception> resultError = new java.util.concurrent.atomic.AtomicReference<>();

        ModelManager.downloadModelAsync(mockContext, invalidModel, new ModelDownloadListener() {
            @Override
            public void onSuccess(@NonNull File modelFile) {
                latch.countDown();
            }

            @Override
            public void onError(@NonNull Exception error) {
                resultError.set(error);
                latch.countDown();
            }
        });

        assertTrue(latch.await(5, java.util.concurrent.TimeUnit.SECONDS));
        assertNotNull(resultError.get());
    }

    @Test
    public void removeModel_returnsTrueWhenFileExistsAndIsDeleted() throws Exception {
        android.content.Context mockContext = new android.content.ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return temporaryFolder.getRoot();
            }
        };

        File modelsDir = ModelManager.getModelsDir(mockContext);
        File localModel = new File(modelsDir, "ggml-to-delete.bin");
        try (FileOutputStream out = new FileOutputStream(localModel)) {
            out.write("fake model data".getBytes());
        }

        WhisperModel model = new WhisperModel("to-delete", "ggml-to-delete.bin", URI.create("https://example.com/unused").toURL());
        assertTrue(ModelManager.isModelDownloadedLocally(mockContext, model));
        assertTrue(localModel.exists());

        boolean removed = ModelManager.removeModel(mockContext, model);
        assertTrue(removed);
        assertFalse(localModel.exists());
        assertFalse(ModelManager.isModelDownloadedLocally(mockContext, model));
    }

    @Test
    public void removeModel_returnsFalseWhenFileDoesNotExist() throws Exception {
        android.content.Context mockContext = new android.content.ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return temporaryFolder.getRoot();
            }
        };

        WhisperModel model = new WhisperModel("nonexistent", "ggml-nonexistent-file.bin", URI.create("https://example.com/unused").toURL());
        assertFalse(ModelManager.isModelDownloadedLocally(mockContext, model));

        boolean removed = ModelManager.removeModel(mockContext, model);
        assertFalse(removed);
    }

    @Test
    public void removeModel_returnsFalseForNullContextOrModel() {
        assertFalse(ModelManager.removeModel(null, WhisperModel.BASE));
        android.content.Context mockContext = new android.content.ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return temporaryFolder.getRoot();
            }
        };
        assertFalse(ModelManager.removeModel(mockContext, (WhisperModel) null));
        assertFalse(ModelManager.removeModel(null, (WhisperModel) null));
        assertFalse(ModelManager.removeModel(null, "some-file.bin"));
        assertFalse(ModelManager.removeModel(mockContext, (String) null));
        assertFalse(ModelManager.removeModel(mockContext, "   "));
        assertFalse(ModelManager.isModelDownloadedLocally(null, WhisperModel.BASE));
        assertFalse(ModelManager.isModelDownloadedLocally(mockContext, null));
    }

    @Test
    public void removeModelByFileName_deletesFile() throws Exception {
        android.content.Context mockContext = new android.content.ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return temporaryFolder.getRoot();
            }
        };

        File modelsDir = ModelManager.getModelsDir(mockContext);
        File localModel = new File(modelsDir, "ggml-by-filename.bin");
        try (FileOutputStream out = new FileOutputStream(localModel)) {
            out.write("fake model data".getBytes());
        }

        assertTrue(localModel.exists());
        boolean removed = ModelManager.removeModel(mockContext, "ggml-by-filename.bin");
        assertTrue(removed);
        assertFalse(localModel.exists());
    }

    @Test
    public void removeModelFile_deletesFile() throws Exception {
        File fileToDelete = temporaryFolder.newFile("test-remove-file.bin");
        assertTrue(fileToDelete.exists());

        boolean removed = ModelManager.removeModelFile(fileToDelete);
        assertTrue(removed);
        assertFalse(fileToDelete.exists());

        assertFalse(ModelManager.removeModelFile(null));
        assertFalse(ModelManager.removeModelFile(fileToDelete));
    }

    @Test
    public void deleteModel_aliasWorks() throws Exception {
        android.content.Context mockContext = new android.content.ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return temporaryFolder.getRoot();
            }
        };

        File modelsDir = ModelManager.getModelsDir(mockContext);
        File localModel = new File(modelsDir, "ggml-alias-delete.bin");
        try (FileOutputStream out = new FileOutputStream(localModel)) {
            out.write("fake model data".getBytes());
        }

        WhisperModel model = new WhisperModel("alias-delete", "ggml-alias-delete.bin", URI.create("https://example.com/unused").toURL());
        assertTrue(ModelManager.deleteModel(mockContext, model));
        assertFalse(localModel.exists());
    }

    @Test
    public void ensureModelAsync_withCustomExecutor() throws Exception {
        android.content.Context mockContext = new android.content.ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return temporaryFolder.getRoot();
            }
        };

        File modelsDir = ModelManager.getModelsDir(mockContext);
        File localModel = new File(modelsDir, "ggml-custom-exec.bin");
        try (FileOutputStream out = new FileOutputStream(localModel)) {
            out.write("fake model data".getBytes());
        }

        WhisperModel model = new WhisperModel("custom-exec", "ggml-custom-exec.bin", URI.create("https://example.com/unused").toURL());
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicBoolean executedOnCustom = new java.util.concurrent.atomic.AtomicBoolean(false);

        java.util.concurrent.Executor customExecutor = command -> {
            executedOnCustom.set(true);
            command.run();
        };

        ModelManager.ensureModelAsync(mockContext, model, customExecutor, new ModelDownloadListener() {
            @Override
            public void onSuccess(@NonNull File modelFile) {
                latch.countDown();
            }

            @Override
            public void onError(@NonNull Exception error) {
                latch.countDown();
            }
        });

        assertTrue(latch.await(5, java.util.concurrent.TimeUnit.SECONDS));
        assertTrue(executedOnCustom.get());
    }
}
