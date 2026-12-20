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

package uk.ac.lancs.cgi.path.inst;

/**
 * Accumulates defined instances of a service.
 *
 * @author simpsons
 */
@FunctionalInterface
public interface Repository<C> {
    /**
     * Specify an instance of the service.
     * 
     * <p>
     * Note that the provided strings are taken to be URI
     * <em>prefixes</em>, not URIs, i.e., the virtual path is not
     * treated as a mere <em>lexical</em> prefix. In other words, to
     * match an incoming request, the next character if present must be
     * a forward slash. Provided prefixes are normalized by removing a
     * trailing slash, so <samp>http://example.org/script/name/</samp>
     * is converted to <samp>http://example.org/script/name</samp>, for
     * example.
     * 
     * @see uk.ac.lancs.cgi.path
     *
     * @param context the instance context
     *
     * @param externalService the external service identifier
     *
     * @param internalService the internal service identifier
     *
     * @throws NullPointerException if the instance context is
     * {@code null}
     */
    void instance(C context, String externalService, String internalService);
}
