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

import com.sun.jna.Pointer;
import de.switchconsulting.androidwhisperer.internal.WhisperBridge;

/**
 * Reusable cleanup action state for native whisper contexts via {@link java.lang.ref.Cleaner}.
 *
 * @author Dirk Schnelle-Walka
 */
final class WhisperCleanerState implements Runnable {
    private final WhisperBridge nativeApi;
    Pointer context;

    /**
     * Constructs a new cleaner state holding the native bridge and native context pointer.
     *
     * @param nativeApi the native bridge implementation
     * @param context native context pointer to be released
     */
    WhisperCleanerState(WhisperBridge nativeApi, Pointer context) {
        this.nativeApi = nativeApi;
        this.context = context;
    }

    /**
     * Executes native context cleanup by calling {@link WhisperBridge#whisper_free(Pointer)}.
     */
    @Override
    public void run() {
        Pointer ptr = context;
        context = null;
        if (ptr != null && Pointer.nativeValue(ptr) != 0) {
            try {
                nativeApi.whisper_free(ptr);
            } catch (Throwable ignored) {
            }
        }
    }
}
