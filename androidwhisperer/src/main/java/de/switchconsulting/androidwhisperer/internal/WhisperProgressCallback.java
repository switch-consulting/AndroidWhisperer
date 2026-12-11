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

import com.sun.jna.Callback;
import com.sun.jna.Pointer;

/**
 * JNA callback interface for reporting native transcription progress.
 *
 * @author Dirk Schnelle-Walka
 */
public interface WhisperProgressCallback extends Callback {

    /**
     * Called periodically during native inference with progress percentage.
     *
     * @param progressPercent current progress percentage (0 to 100)
     * @param userData arbitrary user data pointer
     */
    void onProgress(int progressPercent, Pointer userData);
}
