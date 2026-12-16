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

import org.junit.Test;

import de.switchconsulting.androidwhisperer.WhisperModel;

import java.lang.reflect.Method;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/**
 * Unit tests for {@link WhisperRecognitionService}.
 *
 * @author Dirk Schnelle-Walka
 */
public class WhisperRecognitionServiceTest {

    @Test
    public void extraModelConstant_matchesExpectedKey() {
        assertEquals("de.switchconsulting.androidwhisperer.EXTRA_MODEL", WhisperRecognitionService.EXTRA_MODEL);
    }

    @Test
    public void serviceCanBeInstantiated() {
        WhisperRecognitionService service = new WhisperRecognitionService();
        assertNotNull(service);
    }

    @Test
    public void resolveModel_resolvesPredefinedVariantsCorrectly() throws Exception {
        Method resolveModelMethod = WhisperRecognitionService.class.getDeclaredMethod("resolveModel", String.class);
        resolveModelMethod.setAccessible(true);

        assertEquals(WhisperModel.TINY, resolveModelMethod.invoke(null, (Object) null));
        assertEquals(WhisperModel.TINY, resolveModelMethod.invoke(null, ""));
        assertEquals(WhisperModel.TINY, resolveModelMethod.invoke(null, "tiny"));
        assertEquals(WhisperModel.TINY_EN, resolveModelMethod.invoke(null, "tiny.en"));
        assertEquals(WhisperModel.TINY_EN, resolveModelMethod.invoke(null, "tiny_en"));
        assertEquals(WhisperModel.BASE, resolveModelMethod.invoke(null, "base"));
        assertEquals(WhisperModel.BASE_EN, resolveModelMethod.invoke(null, "base.en"));
        assertEquals(WhisperModel.SMALL, resolveModelMethod.invoke(null, "small"));
        assertEquals(WhisperModel.SMALL_EN, resolveModelMethod.invoke(null, "small.en"));
        assertEquals(WhisperModel.MEDIUM, resolveModelMethod.invoke(null, "medium"));
        assertEquals(WhisperModel.MEDIUM_EN, resolveModelMethod.invoke(null, "medium.en"));
        assertEquals(WhisperModel.LARGE, resolveModelMethod.invoke(null, "large"));
        assertEquals(WhisperModel.TINY, resolveModelMethod.invoke(null, "unknown_variant_fallback"));
    }
}
