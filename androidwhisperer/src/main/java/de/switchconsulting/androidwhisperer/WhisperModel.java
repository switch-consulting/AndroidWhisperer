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

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Represents a Whisper model configuration.
 * Can be used with predefined standard models (e.g. {@link #TINY}, {@link #BASE})
 * or instantiated for custom user models.
 *
 * @author Dirk Schnelle-Walka
 */
public class WhisperModel {

    /** Base URL for downloading standard Whisper ggml models from HuggingFace. */
    public static final String HUGGINGFACE_BASE_URL =
            "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-";

    private static final String[] MULTILINGUAL_LANGUAGE_TAGS = new String[] {
            "en", "zh", "de", "es", "ru", "ko", "fr", "ja", "pt", "tr",
            "pl", "ca", "nl", "ar", "sv", "it", "id", "hi", "fi", "vi",
            "he", "uk", "el", "ms", "cs", "ro", "da", "hu", "ta", "no",
            "th", "ur", "hr", "bg", "lt", "la", "mi", "ml", "cy", "sk",
            "te", "fa", "lv", "bn", "sr", "az", "sl", "kn", "et", "mk",
            "br", "eu", "is", "hy", "ne", "mn", "bs", "kk", "sq", "sw",
            "gl", "mr", "pa", "si", "km", "sn", "yo", "so", "af", "oc",
            "ka", "be", "tg", "sd", "gu", "am", "yi", "lo", "uz", "fo",
            "ht", "ps", "tk", "nn", "mt", "sa", "lb", "my", "bo", "tl",
            "mg", "as", "tt", "haw", "ln", "ha", "ba", "jw", "su", "yue"
    };

    /** Unmodifiable list containing only the English locale. */
    public static final List<Locale> ENGLISH_LOCALES =
            Collections.singletonList(Locale.ENGLISH);

    /** Unmodifiable list containing all supported multilingual locales. */
    public static final List<Locale> MULTILINGUAL_LOCALES;

    static {
        List<Locale> locales = new ArrayList<>(MULTILINGUAL_LANGUAGE_TAGS.length);
        for (String tag : MULTILINGUAL_LANGUAGE_TAGS) {
            locales.add(Locale.forLanguageTag(tag));
        }
        MULTILINGUAL_LOCALES = Collections.unmodifiableList(locales);
    }

    private static URL createUrl(String variant) {
        try {
            return URI.create(HUGGINGFACE_BASE_URL + variant + ".bin").toURL();
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid URL for variant: " + variant, e);
        }
    }

    /** Predefined multilingual Tiny model (~78 MB). */
    public static final WhisperModel TINY = new WhisperModel("tiny", "ggml-tiny.bin", createUrl("tiny"), 77691713L, MULTILINGUAL_LOCALES);
    /** Predefined English-only Tiny model (~78 MB). */
    public static final WhisperModel TINY_EN = new WhisperModel("tiny.en", "ggml-tiny.en.bin", createUrl("tiny.en"), 77704715L, ENGLISH_LOCALES);
    /** Predefined multilingual Base model (~148 MB). */
    public static final WhisperModel BASE = new WhisperModel("base", "ggml-base.bin", createUrl("base"), 147951465L, MULTILINGUAL_LOCALES);
    /** Predefined English-only Base model (~148 MB). */
    public static final WhisperModel BASE_EN = new WhisperModel("base.en", "ggml-base.en.bin", createUrl("base.en"), 147964211L, ENGLISH_LOCALES);
    /** Predefined multilingual Small model (~488 MB). */
    public static final WhisperModel SMALL = new WhisperModel("small", "ggml-small.bin", createUrl("small"), 487601967L, MULTILINGUAL_LOCALES);
    /** Predefined English-only Small model (~488 MB). */
    public static final WhisperModel SMALL_EN = new WhisperModel("small.en", "ggml-small.en.bin", createUrl("small.en"), 487614201L, ENGLISH_LOCALES);
    /** Predefined multilingual Medium model (~1.5 GB). */
    public static final WhisperModel MEDIUM = new WhisperModel("medium", "ggml-medium.bin", createUrl("medium"), 1533763059L, MULTILINGUAL_LOCALES);
    /** Predefined English-only Medium model (~1.5 GB). */
    public static final WhisperModel MEDIUM_EN = new WhisperModel("medium.en", "ggml-medium.en.bin", createUrl("medium.en"), 1533774781L, ENGLISH_LOCALES);
    /** Predefined multilingual Large model (~3.1 GB). */
    public static final WhisperModel LARGE = new WhisperModel("large", "ggml-large.bin", createUrl("large"), 3094623691L, MULTILINGUAL_LOCALES);

    private final String variant;
    private final String fileName;
    private final String downloadUrl;
    private final long downloadSize;
    private final List<Locale> supportedLocales;

    /**
     * Constructs a local Whisper model configuration.
     *
     * @param variant model variant name (e.g. "tiny", "custom-model")
     * @param fileName file name on device (e.g. "ggml-custom.bin")
     */
    public WhisperModel(@NonNull String variant, @NonNull String fileName) {
        this(variant, fileName, null, -1L, null);
    }

    /**
     * Constructs a local Whisper model configuration with supported locales.
     *
     * @param variant model variant name (e.g. "tiny", "custom-model")
     * @param fileName file name on device (e.g. "ggml-custom.bin")
     * @param supportedLocales list of supported locales, or null to auto-detect from variant
     */
    @SuppressWarnings("unused")
    public WhisperModel(@NonNull String variant, @NonNull String fileName, @Nullable List<Locale> supportedLocales) {
        this(variant, fileName, null, -1L, supportedLocales);
    }

    /**
     * Constructs a custom Whisper model configuration with an explicit download URL.
     *
     * @param variant model variant name
     * @param fileName file name on device
     * @param downloadUrl direct download URL
     */
    public WhisperModel(@NonNull String variant, @NonNull String fileName, @Nullable URL downloadUrl) {
        this(variant, fileName, downloadUrl, -1L, null);
    }

    /**
     * Constructs a custom Whisper model configuration with an explicit download URL and supported locales.
     *
     * @param variant model variant name
     * @param fileName file name on device
     * @param downloadUrl direct download URL
     * @param supportedLocales list of supported locales, or null to auto-detect from variant
     */
    @SuppressWarnings("unused")
    public WhisperModel(@NonNull String variant, @NonNull String fileName, @Nullable URL downloadUrl, @Nullable List<Locale> supportedLocales) {
        this(variant, fileName, downloadUrl, -1L, supportedLocales);
    }

    /**
     * Constructs a custom Whisper model configuration with an explicit download URL and download size.
     *
     * @param variant model variant name
     * @param fileName file name on device
     * @param downloadUrl direct download URL
     * @param downloadSize expected download size in bytes, or -1 if unknown
     */
    public WhisperModel(@NonNull String variant, @NonNull String fileName, @Nullable URL downloadUrl, long downloadSize) {
        this(variant, fileName, downloadUrl, downloadSize, null);
    }

    /**
     * Constructor accepting all configuration fields including supported locales.
     *
     * @param variant model variant name
     * @param fileName file name on device
     * @param downloadUrl direct download URL
     * @param downloadSize expected download size in bytes, or -1 if unknown
     * @param supportedLocales list of supported locales, or null to auto-detect from variant
     */
    @SuppressWarnings("ConstantConditions")
    public WhisperModel(
            @NonNull String variant,
            @NonNull String fileName,
            @Nullable URL downloadUrl,
            long downloadSize,
            @Nullable List<Locale> supportedLocales) {
        if (variant == null || variant.trim().isEmpty()) {
            throw new IllegalArgumentException("variant cannot be null or empty");
        }
        if (fileName == null || fileName.trim().isEmpty()) {
            throw new IllegalArgumentException("fileName cannot be null or empty");
        }
        this.variant = variant.trim();
        this.fileName = fileName.trim();
        this.downloadUrl = (downloadUrl != null) ? downloadUrl.toString() : null;
        this.downloadSize = downloadSize > 0 ? downloadSize : -1L;

        if (supportedLocales != null && !supportedLocales.isEmpty()) {
            List<Locale> copy = new ArrayList<>();
            for (Locale locale : supportedLocales) {
                if (locale != null) {
                    copy.add(locale);
                }
            }
            this.supportedLocales = Collections.unmodifiableList(copy);
        } else if (this.variant.toLowerCase(Locale.ROOT).endsWith(".en")) {
            this.supportedLocales = ENGLISH_LOCALES;
        } else {
            this.supportedLocales = MULTILINGUAL_LOCALES;
        }
    }

    /**
     * Returns the model variant name (e.g. "tiny", "base", "small").
     *
     * @return variant name
     */
    @NonNull
    public String getVariant() {
        return variant;
    }

    /**
     * Returns the model file name on device (e.g. "ggml-tiny.bin").
     *
     * @return file name
     */
    @NonNull
    public String getFileName() {
        return fileName;
    }

    /**
     * Returns the direct download URL string for the model file, or {@code null} if custom/local.
     *
     * @return download URL string or null
     */
    @Nullable
    public String getDownloadUrl() {
        return downloadUrl;
    }

    /**
     * Returns the expected download size of the model file in bytes, or -1 if unknown.
     *
     * @return download size in bytes, or -1 if unknown
     */
    public long getDownloadSize() {
        return downloadSize;
    }

    /**
     * Returns the list of {@link Locale}s supported by this model.
     *
     * @return unmodifiable list of supported locales
     */
    @NonNull
    public List<Locale> getSupportedLocales() {
        return supportedLocales;
    }

    /**
     * Alias for {@link #getSupportedLocales()}, returns the list of {@link Locale}s supported by this model.
     *
     * @return unmodifiable list of supported locales
     */
    @NonNull
    public List<Locale> getLocales() {
        return getSupportedLocales();
    }

    /**
     * Checks if the specified {@link Locale} (or its language) is supported by this model.
     *
     * @param locale the locale to check
     * @return true if supported, false otherwise
     */
    public boolean isLocaleSupported(@Nullable Locale locale) {
        if (locale == null) {
            return false;
        }
        String lang = locale.getLanguage();
        if (lang.isEmpty()) {
            return false;
        }
        for (Locale l : supportedLocales) {
            if (l.getLanguage().equalsIgnoreCase(lang)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks if the specified language code (e.g. "en", "de") is supported by this model.
     *
     * @param languageCode ISO language code or language tag
     * @return true if supported, false otherwise
     */
    public boolean isLanguageSupported(@Nullable String languageCode) {
        if (languageCode == null || languageCode.trim().isEmpty()) {
            return false;
        }
        return isLocaleSupported(Locale.forLanguageTag(languageCode.trim()));
    }

    /**
     * Returns the local {@link File} on the device where the model file is or will be stored.
     *
     * @param context the Android context
     * @return model file location on device storage
     */
    @NonNull
    public File getFile(@NonNull Context context) {
        return new File(ModelManager.getModelsDir(context), fileName);
    }

    /**
     * Alias for {@link #getFile(Context)}, returns the local file on the device.
     *
     * @param context the Android context
     * @return model file location on device storage
     */
    @NonNull
    public File getLocalFile(@NonNull Context context) {
        return getFile(context);
    }
}
