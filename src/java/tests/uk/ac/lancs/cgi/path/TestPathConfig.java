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

package uk.ac.lancs.cgi.path;

import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Collectors;
import junit.framework.TestCase;
import org.junit.Test;

/**
 *
 * @author simpsons
 */
public class TestPathConfig extends TestCase {
    private static Properties propertiesOf(String text) {
        Properties props = new Properties();
        try (var in = new StringReader(text)) {
            props.load(in);
        } catch (IOException ex) {
            throw new AssertionError("unreachable", ex);
        }
        return props;
    }

    private static Map<String, String> cgiOf(String text) {
        return propertiesOf(text).entrySet().stream().collect(Collectors
            .toMap(e -> e.getKey().toString(), e -> e.getValue().toString()));
    }

    private static final Properties CONFIG_PROPS = propertiesOf("""
        db=jdbc:default
        creds=default/creds.properties

        site1.external=https://example.org/site1
        site1.internal=http://backend.local:8000/sites/site1
        site1.db=jdbc:something1
        site1.creds=site1/creds.properties

        site2.external=https://example.org/site2
        site2.internal=http://backend.local:80/sites/yes/site2
        site2.db=jdbc:something2
        site2.creds=site2/creds.properties

        site3.external=https://example.net/site3
        site3.internal=http://backend.local/sites/no/site3

        site4.external=https://example.com/site4
        site4.internal=/sites/why/yes/site4
        site4.db=jdbc:something4
        """);

    @Test
    public void testSubproperties() {
        {
            var subs = PropertyInstances
                .copySubproperties(CONFIG_PROPS, "site1.", CONFIG_PROPS);
            assertEquals("jdbc:something1", subs.getProperty("db"));
            assertEquals("site1/creds.properties", subs.getProperty("creds"));
        }
        {
            var subs = PropertyInstances
                .copySubproperties(CONFIG_PROPS, "site2.", CONFIG_PROPS);
            assertEquals("jdbc:something2", subs.getProperty("db"));
            assertEquals("site2/creds.properties", subs.getProperty("creds"));
        }
        {
            var subs = PropertyInstances
                .copySubproperties(CONFIG_PROPS, "site3.", CONFIG_PROPS);
            assertEquals("jdbc:default", subs.getProperty("db"));
            assertEquals("default/creds.properties", subs.getProperty("creds"));
        }
        {
            var subs = PropertyInstances
                .copySubproperties(CONFIG_PROPS, "site4.", CONFIG_PROPS);
            assertEquals("jdbc:something4", subs.getProperty("db"));
            assertEquals("default/creds.properties", subs.getProperty("creds"));
        }
    }

    private static final PathConfiguration<Properties> PATH_CONFIG =
        PathConfiguration
            .detect(PropertyInstances.<Properties>start(CONFIG_PROPS)
                .mapFromProperties(p -> p).complete().build());

    private static void testRecognition(String cgiCtxt, String external,
                                        String resource, String propPfx) {
        var cgi = cgiOf(cgiCtxt);
        var pathCtxt = PATH_CONFIG.recognize(cgi);
        assertEquals(URI.create(external),
                     pathCtxt.navigator().locate("").absolute());
        if (propPfx == null)
            assertNull(pathCtxt.instance());
        else
            assertNotNull(pathCtxt.instance());
        assertEquals(resource, pathCtxt.navigator().resource());
        if (propPfx != null) assertEquals(PropertyInstances
            .copySubproperties(CONFIG_PROPS, propPfx, CONFIG_PROPS),
                                          pathCtxt.instance());
    }

    @Test
    public void testLocation() {
        {
            testRecognition("""
                SCRIPT_NAME=/sites/site1
                PATH_INFO=/a/b/c
                SERVER_PROTOCOL=HTTP/1.1
                SERVER_NAME=backend.local
                SERVER_PORT=8000
                REQUEST_SCHEME=http
                """, "https://example.org/site1", "/a/b/c", "site1.");
        }

        {
            /* When using Apache ProxyPass, PATH_INFO is not set, but is
             * appended to both SCRIPT_NAME and SCRIPT_FILENAME. */
            testRecognition("""
                SCRIPT_FILENAME=proxy:fcgi://localhost/a/b
                SCRIPT_NAME=/sites/no/site3/a/b
                SERVER_PROTOCOL=HTTP/1.1
                SERVER_NAME=backend.local
                SERVER_PORT=80
                REQUEST_SCHEME=http
                """, "https://example.net/site3", "/a/b", "site3.");
        }

        {
            testRecognition("""
                SCRIPT_FILENAME=proxy:fcgi://localhost/a/b/c/d
                SCRIPT_NAME=/sites/why/yes/site4/a/b/c/d
                SERVER_PROTOCOL=HTTP/1.1
                SERVER_NAME=backend.local
                SERVER_PORT=80
                REQUEST_SCHEME=http
                """, "https://example.com/site4", "/a/b/c/d", "site4.");
        }
    }
}
