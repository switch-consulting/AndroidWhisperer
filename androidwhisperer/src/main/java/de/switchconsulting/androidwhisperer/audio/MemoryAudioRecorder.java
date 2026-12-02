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

package de.switchconsulting.androidwhisperer.audio;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Audio recorder implementation targeting in-memory RAM buffers (zero disk I/O).
 *
 * @author Dirk Schnelle-Walka
 */
public class MemoryAudioRecorder extends AudioRecorder {

    private ByteArrayOutputStream memoryOutputStream;

    /** Constructs a new MemoryAudioRecorder instance. */
    public MemoryAudioRecorder() {
    }

    @Override
    @NonNull
    protected OutputStream createOutputStream() {
        memoryOutputStream = new ByteArrayOutputStream();
        return memoryOutputStream;
    }

    @Override
    @NonNull
    public RecordTarget getRecordTarget() {
        return RecordTarget.MEMORY;
    }

    @Override
    @Nullable
    public File getOutputFile() {
        return null;
    }

    @Override
    @NonNull
    public InputStream getInputStream() {
        byte[] bytes = (memoryOutputStream != null) ? memoryOutputStream.toByteArray() : new byte[0];
        return new PcmToFloatInputStream(new ByteArrayInputStream(bytes));
    }
}
