// -*- c-basic-offset: 4; indent-tabs-mode: nil -*-

/*
 * Copyright (c) 2022,2023,2026, Lancaster University
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the
 *   distribution.
 *
 * * Neither the name of the copyright holder nor the names of its
 *   contributors may be used to endorse or promote products derived
 *   from this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT
 * LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR
 * A PARTICULAR PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT
 * HOLDER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL,
 * SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT
 * LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE,
 * DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY
 * THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 * OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 *
 *
 *  Author: Steven Simpson <https://github.com/simpsonst>
 */

package uk.ac.lancs.mime.body;

import java.io.IOException;
import java.io.Reader;
import java.io.StringWriter;

/**
 * Stores a potentially large character sequence.
 * 
 * @author simpsons
 */
public interface TextBody {
    /**
     * Get the body size in characters.
     * 
     * @return the body size
     */
    long size();

    /**
     * Open a new character stream of the body's content.
     * 
     * @return the new stream
     * 
     * @throws IOException if there's an error retrieving the content
     */
    Reader recover() throws IOException;

    /**
     * Get a copy of the body as a string, with a size limit. As strings
     * are immutable, the method may return the same object on multiple
     * calls.
     * 
     * @param maxSize the maximum size in characters to accept
     * 
     * @return the body as a string; or {@code null} if the body is
     * bigger than the maximum permitted size
     * 
     * @throws IOException if there's an error retrieving the content
     * 
     * @implNote The implementation calls {@link #size()} to see whether
     * it fits into the offered space. It then calls {@link #recover()}
     * to build a new string.
     */
    default String getIfSmall(int maxSize) throws IOException {
        final long sz = size();
        if (sz > maxSize) return null;
        try (StringWriter out = new StringWriter((int) sz);
             Reader in = recover()) {
            in.transferTo(out);
            return out.toString();
        }
    }

    /**
     * Specifies the maximum number of characters permitted to be
     * returned by {@link #get()}. The value is {@value}.
     */
    int MAX_STRING_SIZE = 4 * 1024;

    /**
     * Get a copy of the body as a string. As strings are immutable, the
     * method may return the same object on multiple calls.
     * 
     * @return the body as a string
     * 
     * @throws IOException if there's an error retrieving the content,
     * or if the body size is more than {@value #MAX_STRING_SIZE}
     * 
     * @implNote This implementation calls {@link #getIfSmall(int)}, and
     * throws an {@link IOException} if that returns {@code null}.
     */
    default String get() throws IOException {
        var result = getIfSmall(MAX_STRING_SIZE);
        if (result == null)
            throw new IOException("body size too great for literal: " + size());
        return result;
    }
}
