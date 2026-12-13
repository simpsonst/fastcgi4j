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

package uk.ac.lancs.cgi.path;

import java.util.Collection;
import java.util.HashSet;
import java.util.Properties;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import uk.ac.lancs.cgi.path.inst.Detector;
import uk.ac.lancs.cgi.path.inst.Repository;

/**
 * Provides static methods for detecting service instance configuration
 * from Java properties.
 * 
 * @author simpsons
 */
public final class PropertyInstances {
    /**
     * Create a function to generate instance contexts from a subset of
     * prefixed properties. The function is usable with
     * {@link #from(Properties, String, Function)}. Given an instance
     * name <samp>foo</samp>, it will apply the given prefix (say)
     * <samp>pfx.</samp> and the fixed suffix <samp>.</samp> to yield
     * <samp>pfx.foo.</samp>. Then it will extract sub-properties with
     * that prefix from the given properties, and pass these to the
     * given function, whose result is returned.
     *
     * @param <C> the context type
     *
     * @param props the source properties
     *
     * @param prefix the prefix to filter properties, and to be removed
     * from the resultant properties' names
     *
     * @param backup properties used to back up generated
     * sub-properties; or {@code null} if not required
     *
     * @param instanceMap a means to create contexts from properties
     *
     * @return the requested function
     */
    public static <C> Function<String, C>
        instanceMapFromSubproperties(Properties props, String prefix,
                                     Properties backup,
                                     Function<? super Properties,
                                              C> instanceMap) {
        return t -> instanceMap
            .apply(copySubproperties(props, prefix + t + ".", backup));
    }

    /**
     * Generate a subset of properties with a common prefix. The prefix
     * is removed, so if the prefix is <samp>foo.</samp>, and the source
     * properties include <samp>foo.bar.baz</samp>, the result will
     * contain <samp>bar.baz</samp> with the same value.
     *
     * <p>
     * A new {@link Properties} object is created (not merely a view of
     * the source properties), copying only fields matching the given
     * prefix.
     *
     * @param props the source properties
     *
     * @param prefix the prefix to filter properties, and to be removed
     * from the resultant properties' names
     *
     * @param backup properties used to back up the generated ones; or
     * {@code null} if not required
     *
     * @return the sub-properties
     */
    public static Properties copySubproperties(Properties props, String prefix,
                                               Properties backup) {
        final int len = prefix.length();
        Properties result = new Properties(backup);
        for (String inKey : props.stringPropertyNames()) {
            if (!inKey.startsWith(prefix)) continue;
            String value = props.getProperty(inKey);
            String outKey = inKey.substring(len);
            result.setProperty(outKey, value);
        }
        return result;
    }

    private PropertyInstances() {}

    /**
     * Get a detector of instances embedded in prefixed properties.
     * 
     * <p>
     * When the resulting detector is invoked, every property with a
     * name matching
     * <samp><var>prefix</var><var>instance</var>.external</samp>
     * specifies an external URI prefix for <var>instance</var>. A
     * corresponding property called
     * <samp><var>prefix</var><var>instance</var>.internal</samp>
     * specifies an internal URI prefix for the instance. Either prefix
     * can be omitted to default to the other.
     * 
     * Each distinct <var>instance</var> string is mapped to the
     * application-specified instance type through
     * <samp>instanceMap</samp>. The resulting object, the external
     * prefix and the internal prefix form the arguments to a call to
     * {@link Repository#instance(Object, String, String)} when the
     * detector is invoked.
     * 
     * <p>
     * For example, with an empty prefix and the following properties:
     * 
     * <pre class="java-props">
     * apache.internal=http://localhost/test
     * apache.external=https://example.com/apache
     * nginx.internal=http://localhost:8000/test
     * nginx.external=https://example.com/nginx
     * </pre>
     * 
     * &hellip;invoking the detector with {@code repo} will cause the
     * following invocations:
     * 
     * <pre class="java">
     * repo.instance(instanceMap.apply("apache"),
     *               "https://example.com/apache",
     *               "http://localhost/test");
     * repo.instance(instanceMap.apply("nginx"),
     *               "https://example.com/nginx",
     *               "http://localhost:8000/test");
     * </pre>
     * 
     * @param <C> the instance type
     * 
     * @param props container of the properties
     * 
     * @param prefix prefix of property names to match
     * 
     * @param instanceMap a mapping from extracted instance name to
     * context
     * 
     * @throws NullPointerException if the mapping returns {@code null}
     * 
     * @return the requested detector
     * 
     * @constructor
     */
    public static <C> Detector<C>
        from(Properties props, String prefix,
             Function<? super String, C> instanceMap) {
        return (repository) -> {
            Pattern pat = Pattern.compile("^" + Pattern.quote(prefix) + "(.*)"
                + "\\.(internal|external)$");
            Collection<String> done = new HashSet<>();
            for (var k : props.stringPropertyNames()) {
                Matcher m = pat.matcher(k);
                if (!m.matches()) continue;
                String name = m.group(1);
                if (done.contains(name)) continue;
                done.add(name);
                final String exv, inv;
                switch (m.group(2)) {
                case "internal":
                    var exk = prefix + name + ".external";
                    inv = props.getProperty(k);
                    exv = props.getProperty(exk, inv);
                    break;

                case "external":
                    var ink = prefix + name + ".internal";
                    exv = props.getProperty(k);
                    inv = props.getProperty(ink, exv);
                    break;

                default:
                    throw new AssertionError("unreachable: " + m.group(2));
                }
                repository.instance(instanceMap.apply(name), exv, inv);
            }
        };
    }

    /**
     * Get a detector of instances embedded in prefixed properties,
     * using adjacent properties as configuration.
     * 
     * <p>
     * Every property with a name matching
     * <samp><var>prefix</var><var>instance</var>.external</samp>
     * specifies an external URI prefix for <var>instance</var>. A
     * corresponding property called
     * <samp><var>prefix</var><var>instance</var>.internal</samp>
     * specifies an internal URI prefix for the instance. Either prefix
     * can be omitted to default to the other.
     * 
     * <p>
     * When a detector returned by this method is invoked, for each
     * distinct <var>instance</var> string, properties with the prefix
     * <samp><var>prefix</var><var>instance</var>.</samp> are then
     * extracted, and passed to <samp>instanceMapFromProps</samp> with
     * that prefix stripped. The resulting object, the external prefix
     * and the internal prefix form the arguments to a call to
     * {@link Repository#instance(Object, String, String)}.
     * 
     * <p>
     * For example, with an empty prefix and the following properties
     * (also used as back-up):
     * 
     * <pre class="java-props">
     * apache.internal=http://localhost/test
     * apache.external=https://example.com/apache
     * apache.db.conf=/etc/myapp.d/apache.properties
     * apache.db.creds=/etc/myapp.d/secrets/apache.properties
     * nginx.internal=http://localhost:8000/test
     * nginx.external=https://example.com/nginx
     * nginx.db.conf=/etc/myapp.d/nginx.properties
     * nginx.db.creds=/etc/myapp.d/secrets/nginx.properties
     * statics=https://statics.example.com/
     * </pre>
     * 
     * &hellip;invoking the detector with {@code repo} will result in
     * the creation of two instance contexts:
     * 
     * <table summary="This table describes two instances of a service
     * derived from a single set of Java properties.">
     * <thead>
     * <tr>
     * <th scope="col">Instance property</th>
     * <th scope="col">Instance <samp>apache</samp></th>
     * <th scope="col">Instance <samp>nginx</samp></th>
     * </tr>
     * </thead>
     * 
     * <tbody>
     * <tr>
     * <th scope="row">external service URI prefix</th>
     * <td><samp>https://example.com/apache</samp></td>
     * <td><samp>https://example.com/nginx</samp></td>
     * </tr>
     * 
     * <tr>
     * <th scope="row">internal service URI prefix</th>
     * <td><samp>http://localhost/test</samp></td>
     * <td><samp>http://localhost:8000/test</samp></td>
     * </tr>
     * 
     * <tr>
     * <th scope="row">context configuration</th>
     * <td><pre class="java-props">
     * db.conf=/etc/myapp.d/apache.properties
     * db.creds=/etc/myapp.d/secrets/apache.properties
     * statics=https://statics.example.com/
     * </pre></td>
     * <td><pre class="java-props">
     * db.conf=/etc/myapp.d/nginx.properties
     * db.creds=/etc/myapp.d/secrets/nginx.properties
     * statics=https://statics.example.com/
     * </pre></td>
     * </tr>
     * </tbody>
     * </table>
     * 
     * <p>
     * With a {@link PathConfiguration} built from such a configuration,
     * if <samp>https://example.com/apache/x/y/z</samp> is invoked, the
     * CGI parameters will indicate that the internal service is
     * <samp>http://localhost/test</samp>, and that the application
     * resource is <samp>/x/y/z</samp>. Passing them to
     * {@link PathConfiguration#recognize(java.util.Map)} will yield a
     * {@link PathContext} yielding the <samp>apache</samp> context and
     * a {@link Navigator} ({@code nav}, say). <code class=
     * "java">nav.{@linkplain Navigator#locate(String) locate}("").{@linkplain PathReference#absolute() absolute}()</code>
     * will return <samp>https://example.com/apache</samp>, so the
     * application knows where it is. <code class=
     * "java">nav.{@linkplain Navigator#resourceElements() resourceElements}()</code>
     * will provide the virtual path components <samp>x</samp>,
     * <samp>y</samp> and <samp>z</samp>.
     * 
     * @param <C> the context type
     * 
     * @param props container of the properties
     * 
     * @param prefix prefix of property names to match
     * 
     * @param backup properties used to back up generated
     * sub-properties; or {@code null} if not required
     * 
     * @param instanceMap a means to create contexts from properties
     * 
     * @return the requested detector
     * 
     * @constructor
     */
    public static <C> Detector<C>
        fromAdjacent(Properties props, String prefix, Properties backup,
                     Function<? super Properties, C> instanceMap) {
        return from(props, prefix,
                    instanceMapFromSubproperties(props, prefix, backup,
                                                 instanceMap));
    }
}
