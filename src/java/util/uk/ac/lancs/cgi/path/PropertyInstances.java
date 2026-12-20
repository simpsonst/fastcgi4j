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

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import uk.ac.lancs.cgi.path.inst.Detector;
import uk.ac.lancs.cgi.path.inst.Repository;

/**
 * Detects service instance configuration from Java properties. The
 * starting point is a set of <dfn>service properties</dfn> passed to
 * {@link #start(Properties)}. The resulting builder can be modified in
 * stages, ending with a call to {@link #build()} that yields a
 * {@link Detector}, which initiates a process of <dfn>instance
 * derivation</dfn> that can then be used to set up
 * {@linkplain PathConfiguration path-based instance configuration}.
 * 
 * <p>
 * During instance derivation, the service properties are scanned for
 * those whose names have the following forms:
 * 
 * <pre>
 * <var>service-prefix</var><var>instance-key</var>.external<var>variant</var>
 * <var>service-prefix</var><var>instance-key</var>.internal<var>variant</var>
 * </pre>
 * 
 * <p>
 * The <dfn>service prefix</dfn> can be set to restrict the search
 * space, but is often the default empty string. It can be set by
 * {@link #prefix(String)}.
 * 
 * <p>
 * The <dfn>instance keys</dfn> are discovered by instance derivation.
 * The component <var>variant</var> is a <dfn>variant identifier</dfn>
 * made up of zero or more elements prefixed with a dot (<samp>.</samp>
 * or U+002E). The values of these properties are
 * {@linkplain uk.ac.lancs.cgi.path internal or external service
 * identifiers}.
 * 
 * <p>
 * Each distinct instance key is used to generate a
 * {@linkplain uk.ac.lancs.cgi.path service context}, using either a
 * function accepting the plain string, set through
 * {@link #map(Function)}, or a function accepting properties, set
 * through {@link #mapFromProperties(Function)}. In the latter case, the
 * supplied properties are extracted from <dfn>context properties</dfn>,
 * using the instance key combined with a <dfn>context prefix</dfn>. By
 * default, these are the same as the service properties and prefix, but
 * can be overridden with {@link Contexts#properties(Properties)}.
 * Context properties of the form:
 * 
 * <pre>
 * <var>context-prefix</var><var>instance-key</var>.<var>name</var>
 * </pre>
 * 
 * <p>
 * &hellip;are selected and renamed to <samp><var>name</var></samp> are
 * passed to the supplied function.
 * 
 * <p>
 * For each distinct instance key and the generated service context, a
 * set of internal-external service identifier pairings (<dfn>service
 * mappings</dfn>) is determined. For each internal service identifier,
 * an external service identifier is chosen whose variant identifier
 * <var>variant</var> is a non-strict prefix of the internal service
 * identifier's variant identifier. For example,
 * <samp>external.foo</samp> is matched with
 * <samp>internal.foo.bar.baz</samp> if <samp>external.foo.bar</samp>
 * and <samp>external.foo.bar.baz</samp> are absent. For any unused
 * external identifier, an identical internal one is assumed.
 * 
 * <p>
 * Each service context is submitted with each of its service mappings
 * to the {@link Repository} supplied when the detector is invoked. A
 * single service context may be used for several service mappings.
 * 
 * <p>
 * For example, with an empty prefix and the following properties:
 * 
 * <pre class="java-props">
 * apache.internal=http://localhost/test
 * apache.internal.port=http://localhost:80/test
 * apache.external=https://example.com/apache
 * nginx.internal=http://localhost:8000/test
 * nginx.external=https://example.com/nginx
 * </pre>
 * 
 * <p>
 * &hellip;the following instance keys and service mappings are derived:
 * 
 * <table summary="This table shows how the service properties yield
 * tuples of instance key, external service identifier and internal
 * service identifier.">
 * <thead>
 * <tr>
 * <th rowspan="2">instance key</th>
 * <th colspan="2">service identifier</th>
 * </tr>
 * <tr>
 * <th>external</th>
 * <th>internal</th>
 * </tr>
 * </thead>
 * 
 * <tbody>
 * <tr>
 * <th scope="row" rowspan="2"><samp>apache</samp></th>
 * <td><samp>https://example.com/apache</samp></td>
 * <td><samp>http://localhost/test</samp></td>
 * </tr>
 * 
 * <tr>
 * <td><samp>https://example.com/apache</samp></td>
 * <td><samp>http://localhost:80/test</samp></td>
 * </tr>
 * 
 * <tr>
 * <th scope="row"><samp>nginx</samp></th>
 * <td><samp>https://example.com/nginx</samp></td>
 * <td><samp>http://localhost:8000/test</samp></td>
 * </tr>
 * </tbody>
 * </table>
 * 
 * <p>
 * The two <samp>apache</samp> mappings will share the same service
 * context.
 * 
 * <p>
 * When service contexts are derived from the following properties:
 * 
 * <pre class="java-props">
 * apache.db.conf=/etc/myapp.d/apache.properties
 * nginx.db.conf=/etc/myapp.d/nginx.properties
 * nginx.db.creds=/etc/myapp.d/secrets/nginx.properties
 * </pre>
 * 
 * <p>
 * &hellip;along with some defaults:
 * 
 * <pre class="java-props">
 * statics.base=https://statics.example.com/
 * db.creds=/etc/myapp.d/secrets/db.properties
 * </pre>
 * 
 * <p>
 * &hellip;and using an empty context prefix, the following sets of
 * properties are passed to the instance map specified by
 * {@link #mapFromProperties(Function)}:
 * 
 * <table summary="This table describes two instances of a service
 * derived from a single set of Java properties.">
 * <thead>
 * <tr>
 * <th scope="col">instance key</th>
 * <th scope="col">configuration properties</th>
 * </tr>
 * </thead>
 * 
 * <tbody>
 * <tr>
 * <td>instance <samp>apache</samp></td>
 * <td><pre class="java-props">
 * db.conf=/etc/myapp.d/apache.properties
 * db.creds=/etc/myapp.d/secrets/db.properties
 * statics.base=https://statics.example.com/
 * </pre></td>
 * </tr>
 * 
 * <tr>
 * <td>instance <samp>nginx</samp></td>
 * <td><pre class="java-props">
 * db.conf=/etc/myapp.d/nginx.properties
 * db.creds=/etc/myapp.d/secrets/nginx.properties
 * statics.base=https://statics.example.com/
 * </pre></td>
 * </tr>
 * </tbody>
 * </table>
 * 
 * <p>
 * The typical use case is to lump all service and context properties
 * together:
 * 
 * <pre class="java-props">
 * apache.internal=http://localhost/test
 * apache.internal.port=http://localhost:80/test
 * apache.external=https://example.com/apache
 * apache.db.conf=/etc/myapp.d/apache.properties
 * nginx.internal=http://localhost:8000/test
 * nginx.external=https://example.com/nginx
 * nginx.db.conf=/etc/myapp.d/nginx.properties
 * nginx.db.creds=/etc/myapp.d/secrets/nginx.properties
 * </pre>
 * 
 * <p>
 * &hellip;and then to create service contexts from them:
 * 
 * <pre class="java">
 * // constructor arguments
 * Properties props;
 * Path home;
 * 
 * var insts =
 *     PropertyInstances.&lt;MyAppCtxt&gt;start(props)
 *                      .mapFromProperties(p -> new MyAppCtxt(p, home))
 *                      .complete()
 *                      .build();
 * // Now use insts to create a PathConfiguration.
 * </pre>
 * 
 * @see PathConfiguration
 *
 * @param <C> the service context type
 * 
 * @author simpsons
 */
public final class PropertyInstances<C> {
    private final Properties serviceProps;

    private String servicePrefix = "";

    private Function<? super String, C> instanceMap;

    private PropertyInstances(Properties serviceProps) {
        this.serviceProps = serviceProps;
    }

    /**
     * Start building a detector based on Java properties.
     * 
     * @param <C> the service context type
     * 
     * @param props the properties defining instance keys and service
     * identifiers
     * 
     * @return a builder for creating a detector based on Java
     * properties
     * 
     * @throws NullPointerException if the argument is {@code null}
     * 
     * @constructor
     */
    public static <C> PropertyInstances<C> start(Properties props) {
        Objects.requireNonNull(props, "service properties");
        return new PropertyInstances<>(props);
    }

    /**
     * Set the service prefix.
     * 
     * @param prefix the new service prefix
     * 
     * @return this object
     * 
     * @throws NullPointerException if the prefix is {@code null}
     */
    public PropertyInstances<C> prefix(String prefix) {
        Objects.requireNonNull(prefix, "service prefix");
        this.servicePrefix = prefix;
        return this;
    }

    /**
     * Make a detector from the current setting.
     * 
     * @return the requested detector
     * 
     * @throws NullPointerException if {@link #map(Function)} has not
     * been called
     */
    public Detector<C> build() {
        Objects.requireNonNull(instanceMap, "instance map");
        class Combination {
            final Map<String, Map<List<String>, String>> srvs = new HashMap<>();

            void set(String side, String altText, String srv) {
                List<String> alt = Arrays.asList(DOT_SEP.split(altText));
                srvs.computeIfAbsent(side, k -> new HashMap<>()).put(alt, srv);
            }

            void apply(Repository<? super C> repo, C ctxt) {
                /* Make sure we have both sides, even if empty. */
                var exts =
                    srvs.computeIfAbsent("external", k -> new HashMap<>());
                var ints =
                    srvs.computeIfAbsent("internal", k -> new HashMap<>());

                /* Get all the external alt keys. As we use them, we'll
                 * remove from this set. At the end, any unused ones
                 * will be treated as having an implicit internal alt
                 * key. */
                Map<List<String>, String> unusedExts = new HashMap<>();
                unusedExts.putAll(exts);

                for (var intEnt : ints.entrySet()) {
                    var alt = intEnt.getKey();
                    var intSrv = intEnt.getValue();

                    /* Look for an external service corresponding to
                     * this internal. Use the same alternative key, but
                     * remove a trailing element on failure. */
                    String extSrv;
                    while ((extSrv = exts.get(alt)) == null && !alt.isEmpty())
                        alt = alt.subList(0, alt.size() - 1);

                    /* Use the internal service as its own external as a
                     * last resort. Otherwise, mark the external
                     * alternative as used. */
                    if (extSrv == null)
                        extSrv = intSrv;
                    else
                        unusedExts.remove(alt);

                    repo.instance(ctxt, extSrv, intSrv);
                }

                /* Any unused external service is its own internal. */
                for (var ext : unusedExts.values())
                    repo.instance(ctxt, ext, ext);
            }
        }

        /* Make sure we use the current settings, not anything altered
         * later. */
        var servicePrefix = this.servicePrefix;
        var serviceProps = this.serviceProps;
        var instanceMap = this.instanceMap;

        return (repository) -> {
            /* Combinations of internal and external service identifiers
             * are indexed by instance name. */
            Map<String, Combination> combs = new HashMap<>();
            Pattern pat = Pattern.compile("^" + Pattern.quote(servicePrefix)
                + "((?:[^.]+)(?:\\.[^.]+)*)" + "\\.(internal|external)"
                + "((?:\\.[^.]+)*)$");
            for (var propKey : serviceProps.stringPropertyNames()) {
                Matcher m = pat.matcher(propKey);
                if (!m.matches()) continue;
                String name = m.group(1);
                String side = m.group(2);
                String alt = m.group(3);
                String srv = serviceProps.getProperty(propKey);
                combs.computeIfAbsent(name, k -> new Combination())
                    .set(side, alt, srv);
            }

            for (var instEnt : combs.entrySet()) {
                var name = instEnt.getKey();
                var ctxt = instanceMap.apply(name);
                instEnt.getValue().apply(repository, ctxt);
            }
        };
    }

    /**
     * Specify how to construct a service context from an instance key.
     * This method is called indirectly by {@link Contexts#complete()}.
     * 
     * @param instanceMap the function converting an instance key into a
     * service context
     * 
     * @return this object
     */
    public PropertyInstances<C> map(Function<? super String, C> instanceMap) {
        this.instanceMap = instanceMap;
        return this;
    }

    /**
     * Start specifying how to generate service contexts from
     * properties.
     * 
     * @param instanceMap the function converting derived properties
     * into a service context
     * 
     * @return a builder for specifying other parameters of context
     * creation
     */
    public Contexts
        mapFromProperties(Function<? super Properties, C> instanceMap) {
        return new Contexts(instanceMap);
    }

    /**
     * Builds an instance map from properties.
     */
    public final class Contexts {
        Contexts(Function<? super Properties, C> instanceMap) {
            this.propsInstanceMap = instanceMap;
        }

        private final Function<? super Properties, C> propsInstanceMap;

        private Properties contextProps;

        private String contextPrefix;

        private Properties backup;

        private boolean sameBackup = true;

        private Properties backup() {
            return sameBackup ? properties() : backup;
        }

        private Properties properties() {
            return contextProps == null ? serviceProps : contextProps;
        }

        private String prefix() {
            return contextPrefix == null ? servicePrefix : contextPrefix;
        }

        /**
         * Set the properties used to derive service contexts.
         * 
         * @param props the properties to use instead of the service
         * properties; or {@code null} to re-use the service properties
         * as context properties
         * 
         * @return this object
         */
        public Contexts properties(Properties props) {
            this.contextProps = props;
            return this;
        }

        /**
         * Specify that the service properties are also to be used as
         * the context properties. This is the default state.
         * 
         * @return this object
         */
        public Contexts adjacentProperties() {
            this.contextProps = null;
            return this;
        }

        /**
         * Set the context prefix.
         * 
         * @param prefix the new context prefix
         * 
         * @return this object
         * 
         * @throws NullPointerException if the prefix is {@code null}
         */
        public Contexts prefix(String prefix) {
            Objects.requireNonNull(prefix, "context prefix");
            this.contextPrefix = prefix;
            return this;
        }

        /**
         * Specify the back-up context properties.
         * 
         * @param props the new back-up context properties; or
         * {@code null} to use no back-up properties
         * 
         * @return this object
         */
        public Contexts backup(Properties props) {
            this.backup = props;
            this.sameBackup = false;
            return this;
        }

        /**
         * Specify that no back-up properties are to be used.
         * 
         * @return this object
         * 
         * @implNote This is equivalent to {@link #backup(Properties)}
         * with a {@code null} argument.
         */
        public Contexts noBackup() {
            return backup(null);
        }

        /**
         * Specify that the context properties are to be used as their
         * own back-up.
         * 
         * @return this object
         */
        public Contexts sameBackup() {
            this.backup = null;
            this.sameBackup = true;
            return this;
        }

        /**
         * Apply the current properties-derived context configuration to
         * the detector builder. This invokes
         * {@link PropertyInstances#map(Function)}.
         * 
         * @return the original builder
         */
        public PropertyInstances<C> complete() {
            return PropertyInstances.this
                .map(instanceMapFromSubproperties(properties(), prefix(),
                                                  backup(), propsInstanceMap));
        }
    }

    /**
     * Create a function to generate instance contexts from a subset of
     * prefixed properties. The function is usable with
     * {@link #map(Function)}. Given an instance name <samp>foo</samp>,
     * it will apply the given prefix (say) <samp>pfx.</samp> and the
     * fixed suffix <samp>.</samp> to yield <samp>pfx.foo.</samp>. Then
     * it will extract sub-properties with that prefix from the given
     * properties, and pass these to the given function, whose result is
     * returned.
     *
     * @param <C> the service context type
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

    private static final Pattern DOT_SEP = Pattern.compile("\\.");
}
