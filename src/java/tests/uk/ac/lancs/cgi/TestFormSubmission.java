// -*- c-basic-offset: 4; indent-tabs-mode: nil -*-

/*
 * Copyright (c) 2026, Lancaster University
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

package uk.ac.lancs.cgi;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import junit.framework.TestCase;
import org.junit.Test;

/**
 *
 * @author simpsons
 */
public class TestFormSubmission extends TestCase {
    private static <K, V> BiConsumer<K, V>
        populateBag(Map<? super K, List<V>> dest) {
        return (k, v) -> dest.computeIfAbsent(k, key -> new ArrayList<>())
            .add(v);
    }

    @Test
    public void testQueryParsing() {
        /* Are null inputs handled properly? */
        {
            Map<String, List<String>> params = new HashMap<>();
            FormSubmission.detectFieldsInQuery(populateBag(params), null,
                                               StandardCharsets.UTF_8);
            assertTrue("null input", params.isEmpty());
        }

        /* Can two parameters be parsed? */
        {
            Map<String, List<String>> params = new HashMap<>();
            FormSubmission.detectFieldsInQuery(populateBag(params),
                                               "hey=ho&cee=dee",
                                               StandardCharsets.UTF_8);
            assertEquals(2, params.size());
            assertTrue(params.containsKey("hey"));
            assertEquals(1, params.get("hey").size());
            assertEquals("ho", params.get("hey").get(0));
            assertTrue(params.containsKey("cee"));
            assertEquals(1, params.get("cee").size());
            assertEquals("dee", params.get("cee").get(0));
        }

        /* Can three parameters be parsed? */
        {
            Map<String, List<String>> params = new HashMap<>();
            FormSubmission.detectFieldsInQuery(populateBag(params),
                                               "hey=ho&cee=dee&dee=kak",
                                               StandardCharsets.UTF_8);
            assertEquals(3, params.size());
            assertTrue(params.containsKey("hey"));
            assertEquals(1, params.get("hey").size());
            assertEquals("ho", params.get("hey").get(0));
            assertTrue(params.containsKey("cee"));
            assertEquals(1, params.get("cee").size());
            assertEquals("dee", params.get("cee").get(0));
            assertEquals(1, params.get("dee").size());
            assertEquals("kak", params.get("dee").get(0));
        }

        /* Are null values detected? */
        {
            Map<String, List<String>> params = new HashMap<>();
            FormSubmission.detectFieldsInQuery(populateBag(params),
                                               "hey=ho&cee&dee=bad",
                                               StandardCharsets.UTF_8);
            assertEquals(3, params.size());
            assertTrue(params.containsKey("hey"));
            assertEquals(1, params.get("hey").size());
            assertEquals("ho", params.get("hey").get(0));
            assertTrue(params.containsKey(null));
            assertEquals(1, params.get(null).size());
            assertEquals("cee", params.get(null).get(0));
            assertTrue(params.containsKey("dee"));
            assertEquals(1, params.get("dee").size());
            assertEquals("bad", params.get("dee").get(0));
        }

        /* Are encoded spaces properly decoded? */
        {
            Map<String, List<String>> params = new HashMap<>();
            FormSubmission.detectFieldsInQuery(populateBag(params),
                                               "hey+ha=ho&cee=dee+doh",
                                               StandardCharsets.UTF_8);
            assertEquals(2, params.size());
            assertTrue(params.containsKey("hey ha"));
            assertEquals(1, params.get("hey ha").size());
            assertEquals("ho", params.get("hey ha").get(0));
            assertTrue(params.containsKey("cee"));
            assertEquals(1, params.get("cee").size());
            assertEquals("dee doh", params.get("cee").get(0));
        }

        /* Are percent-encodings properly decoded? */
        {
            Map<String, List<String>> params = new HashMap<>();
            FormSubmission.detectFieldsInQuery(populateBag(params),
                                               "hey%26ha=ho&cee=dee%3Ddoh"
                                                   + "&we%C3%A9=wo%23o",
                                               StandardCharsets.UTF_8);
            System.err.println(params);
            assertEquals(3, params.size());
            assertTrue(params.containsKey("hey&ha"));
            assertEquals(1, params.get("hey&ha").size());
            assertEquals("ho", params.get("hey&ha").get(0));
            assertTrue(params.containsKey("cee"));
            assertEquals(1, params.get("cee").size());
            assertEquals("dee=doh", params.get("cee").get(0));
            assertTrue(params.containsKey("weé"));
            assertEquals(1, params.get("weé").size());
            assertEquals("wo#o", params.get("weé").get(0));
        }
    }
}
