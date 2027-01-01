/*
 * Copyright 2013-2014 Odysseus Software GmbH
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.telegram.messenger.audioinfo.mp3;

import org.telegram.messenger.BuildConfig;

/** The exact ID3 tag/frame unsynchronization loop, optionally fused in a
 * bounded Rust scratch call. The caller keeps the original byte array and all
 * stream/flag/codec ownership. Ordinary builds use the original Java loop. */
final class Id3Unsynchronization {
    private static final int MIN_NATIVE_BYTES = 4096;
    private static final int MAX_NATIVE_BYTES = 8 * 1024 * 1024;
    private Id3Unsynchronization() {}
    private static native int nativeCompact(byte[] bytes);

    static int compact(byte[] bytes) {
        return compact(bytes, BuildConfig.YUMI_CORE_QA_EXPERIMENT);
    }

    static int compact(byte[] bytes, boolean useRust) {
        if (useRust && bytes.length >= MIN_NATIVE_BYTES && bytes.length <= MAX_NATIVE_BYTES) {
            try {
                int n = nativeCompact(bytes);
                if (n >= 0 && n <= bytes.length) return n;
            } catch (UnsatisfiedLinkError unavailable) {
                // Missing old native archive remains compatible.
            }
        }
        return legacy(bytes);
    }

    static int legacy(byte[] bytes) {
        boolean ff = false;
        byte ffByte = (byte) 0xFF;
        int len = 0;
        for (byte b : bytes) {
            if (!ff || b != 0) {
                bytes[len++] = b;
            }
            ff = (b == ffByte);
        }
        return len;
    }
}
