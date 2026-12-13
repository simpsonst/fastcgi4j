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

package uk.ac.lancs.fastcgi;

import java.io.IOException;
import java.io.InputStream;

/**
 * Presents the context of a FastCGI session to an application in a role
 * which receives a request body.
 *
 * @author simpsons
 */
public interface BodySession extends Session {
    /**
     * Determine whether a request trailer is to be expected. This
     * allows an application to determine whether a claim by the
     * protocol to provide a trailer (as implied by the HTTP field
     * <samp>{@value "%s" uk.ac.lancs.http.FieldNames#TRAILER}</samp>,
     * for example) is likely to be honoured by the interface, without
     * having to wait for the complete request body.
     * 
     * @return {@code true} if a request trailer is to be expected;
     * {@code false} otherwise
     * 
     * @implNote By default, {@code false} is returned.
     * 
     * @see FieldBodySession#requestTrailer()
     * 
     * @see uk.ac.lancs.fastcgi.http.HttpResponderSession#requestTrailer()
     */
    default boolean requestTrailerExpected() {
        return false;
    }

    /**
     * Get the stream for reading the request body.
     * 
     * @return the input stream providing the request body
     * 
     * @throws IOException if an I/O error occurs in obtaining the
     * request body
     */
    InputStream in() throws IOException;
}
