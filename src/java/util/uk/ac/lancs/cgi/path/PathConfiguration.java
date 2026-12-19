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
import java.net.URI;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.TreeMap;
import java.util.stream.Stream;
import uk.ac.lancs.cgi.CGIParameters;
import uk.ac.lancs.cgi.Http;
import uk.ac.lancs.cgi.ServerProtocol;
import uk.ac.lancs.cgi.path.inst.Detector;
import uk.ac.lancs.cgi.path.inst.Repository;
import uk.ac.lancs.http.FieldNames;

/**
 * Recognizes an internal service identifier from CGI parameters, and
 * maps it to a service context and a navigational context encapsulating
 * the corresponding external service identifier and service resource
 * path. See {@link uk.ac.lancs.cgi.path} for definitions of these
 * terms.
 * 
 * <p>
 * Although only a single service instance might typically be deployed
 * in practice, a single {@link PathConfiguration} can support multiple
 * mappings to distinct instances within the same application process. A
 * tuple of the external prefix, the internal prefix and the service
 * context form a single mapping.
 * 
 * <p>
 * A single {@link PathConfiguration} can be constructed during
 * application start-up (in
 * {@link uk.ac.lancs.fastcgi.app.FastCGIApplication#init(uk.ac.lancs.fastcgi.app.FastCGIConfiguration, String[])},
 * for example), configured with multiple mappings from internal prefix
 * to external prefix and instance context. All instance contexts must
 * be created at this point, and so all instances are effectively
 * running concurrently within the lifetime of the application process.
 * 
 * <p>
 * The same {@link PathConfiguration} can be used in all FastCGI
 * requests in the same application process. Passing the CGI parameters
 * to {@link PathConfiguration#recognize(Map)} yields the corresponding
 * service context and a navigator allowing the instance to know which
 * internal resource is being accessed, and to refer to its own
 * resources as absolute or relative URIs.
 * 
 * <p>
 * Creation of a {@link PathConfiguration} begins with {@link #start()},
 * followed by either multiple calls to
 * {@link Builder#instance(Object, String, String)}, or a typically a
 * single call to {@link Builder#detect(Detector)}. These populate the
 * builder with one or more instance contexts and their associated
 * internal and external service prefixes. As a single call is usually
 * sufficient, {@link #detect(Detector)} is provided as a convenience.
 * 
 * <p>
 * {@link PropertyInstances} provides a means to define instances
 * through Java properties. Other sources of configuration may be
 * defined by implementing {@link Detector}.
 * 
 * @author simpsons
 * 
 * @param <C> the service context type
 * 
 * @see uk.ac.lancs.cgi.path
 */
public final class PathConfiguration<C> {
    private static class Instance<C> {
        public final URI server;

        public final List<String> prefix;

        public final C context;

        public Instance(URI server, List<String> prefix, C context) {
            this.server = server;
            this.prefix = prefix;
            this.context = context;
        }
    }

    /**
     * Creates navigation in stages. Use {@link #start()} to create a
     * blank builder, then invoke other methods to populate it. Finally,
     * call {@link #create()} to produce the required path
     * configuration.
     * 
     * <p>
     * For example, if the service context type is {@code MyAppCtxt},
     * whose constructor takes properties and a path, one could write:
     * 
     * <pre class="java">
     * private final PathConfiguration&lt;MyAppCtxt&gt; pathConfig;
     * 
     * // constructor arguments
     * Properties props;
     * String prefix;
     * Path home;
     * 
     * var insts =
     *     PropertyInstances.&lt;MyAppCtxt&gt;start(props)
     *                      .prefix(prefix)
     *                      .mapFromProperties(p -> new MyAppCtxt(p, home))
     *                      .complete()
     *                      .build();
     * pathConfig = PathConfiguration.start().detect(insts).create();
     * </pre>
     * 
     * @param <C> the service context type
     * 
     * @see PropertyInstances
     */
    public static final class Builder<C> {
        private final Map<URI, Map<List<String>, Instance<C>>> instances =
            new HashMap<>();

        private final Map<String, Integer> defaultPorts =
            new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        Builder() {
            Properties portProps = new Properties();
            try (var in =
                Builder.class.getResourceAsStream("default-ports.properties")) {
                portProps.load(in);
            } catch (IOException ex) {
                throw new AssertionError("unreachable", ex);
            }
            defaultPorts(portProps);
        }

        /**
         * Recognize additional default ports in Java properties. Each
         * key is taken as a protocol or scheme name, and the value as a
         * port number. Entries with values that do not parse as such
         * are silently ignored.
         * 
         * @param props properties defining additional ports
         * 
         * @return this object
         */
        public Builder<C> defaultPorts(Properties props) {
            for (var name : props.stringPropertyNames()) {
                var text = props.getProperty(name);
                try {
                    var port = Integer.parseInt(text);
                    if (port <= 0 || port > 65535) continue;
                    defaultPorts.put(name, port);
                } catch (NumberFormatException ex) {
                    // Ignore bad lines.
                }
            }
            return this;
        }

        /**
         * Specify all instances detected by a detector.
         * {@link Detector#detect(Repository)} is invoked, passing it a
         * delegate of {@link #instance(Object, String, String)}, and
         * inviting the detector to call that method as many times as it
         * sees fit.
         * 
         * @param detector the detector of instances
         * 
         * @return this object
         */
        public Builder<C> detect(Detector<? extends C> detector) {
            detector.detect(this::instance);
            return this;
        }

        /**
         * Specify an instance of the service.
         * 
         * <p>
         * Note that the provided strings are taken to be URI
         * <em>prefixes</em>, not URIs, i.e., the virtual path is not
         * treated as a mere <em>lexical</em> prefix. In other words, to
         * match an incoming request, the next character if present must
         * be a forward slash. Provided prefixes are normalized by
         * removing a trailing slash, so
         * <samp>http://example.org/script/name/</samp> is converted to
         * <samp>http://example.org/script/name</samp>, for example.
         * 
         * @see uk.ac.lancs.cgi.path
         * 
         * @param context the instance context
         * 
         * @param externalService the external service identifier
         * 
         * @param internalService the internal service identifier
         * 
         * @return this object
         * 
         * @throws NullPointerException if the instance context is
         * {@code null}
         */
        public Builder<C> instance(C context, String externalService,
                                   String internalService) {
            Objects.requireNonNull(context, "context");

            /* Parse the internal service URI prefix as a URI, separate
             * the path elements from the server, and index on server
             * and path elements to yield the instance details. */
            URI intSrv = URI.create(internalService);
            List<String> intPfx = Utils.decomposePathPrefix(intSrv.getPath());
            intSrv = intSrv.resolve("/");

            URI extSrv = URI.create(externalService);
            List<String> extPfx = Utils.decomposePathPrefix(extSrv.getPath());
            extSrv = extSrv.resolve("/");

            instances.computeIfAbsent(intSrv, k -> new HashMap<>())
                .put(intPfx, new Instance<>(extSrv, extPfx, context));
            return this;
        }

        /**
         * Create the navigation using the current configuration.
         * 
         * @return the new navigation
         * 
         * @constructor
         */
        public PathConfiguration<C> create() {
            return new PathConfiguration<>(Map.copyOf(instances),
                                           Map.copyOf(defaultPorts));
        }
    }

    /**
     * Construct a path configuration with multiple instances of the
     * service using arbitrary detectors.
     * 
     * @implNote This method is provided as a convenience for using a
     * builder with several calls to {@link Builder#detect(Detector)}.
     * 
     * @param <C> the service context type
     * 
     * @param detectors the detectors of instances
     * 
     * @return configuration recognizing all the detected instances
     * 
     * @constructor
     */
    public static <C> PathConfiguration<C>
        detect(Collection<? extends Detector<? extends C>> detectors) {
        var builder = PathConfiguration.<C>start();
        for (var detector : detectors)
            builder.detect(detector);
        return builder.create();
    }

    /**
     * Construct a path configuration with multiple instances of the
     * service using an arbitrary detector.
     * 
     * @implNote This method is provided as a convenience for using a
     * builder with a single call to {@link Builder#detect(Detector)}.
     * 
     * @param <C> the service context type
     * 
     * @param detector the detector of instances
     * 
     * @return configuration recognizing all the detected instances
     * 
     * @constructor
     */
    public static <C> PathConfiguration<C>
        detect(Detector<? extends C> detector) {
        return PathConfiguration.<C>start().detect(detector).create();
    }

    /**
     * Start building navigation.
     * 
     * @param <C> the service context type
     * 
     * @return a fresh builder
     * 
     * @constructor
     */
    public static <C> Builder<C> start() {
        return new Builder<>();
    }

    PathConfiguration(Map<URI, Map<List<String>, Instance<C>>> instances,
                      Map<String, Integer> defaultPorts) {
        this.instances = instances;
        this.defaultPorts = defaultPorts;
    }

    private final Map<URI, Map<List<String>, Instance<C>>> instances;

    private final Map<String, Integer> defaultPorts;

    /**
     * Get a collection of all instances' contexts.
     * 
     * @return a collection of the defined instance contexts
     */
    public Collection<C> getInstances() {
        return instances.values().stream().map(Map::values)
            .flatMap(Collection::stream).map(i -> i.context).toList();
    }

    private static final String APACHE_PROXY_SCHEME = "proxy";

    private static final URI ANON_SERVER = URI.create("/");

    /**
     * Get the path context for a CGI context. The CGI context for a
     * given request is used to match a the internal service identifier
     * provided earlier as the third argument to
     * {@link Builder#instance(Object, String, String)}. The first
     * argument is an application-defined service context, and the
     * second is external service identifier, which is the basis for
     * building a {@link Navigator}. The {@link PathContext} returned by
     * <em>this</em> call provides both of these.
     * 
     * <p>
     * A {@link PathContext} is returned yielding:
     * 
     * <ul>
     * 
     * <li>a possibly {@code null} service context through
     * {@link PathContext#instance()}; and
     * 
     * <li>a {@linkplain Navigator navigator} accessible through
     * {@link PathContext#navigator()}, based on the calculated external
     * URI used to invoke the application. The external service
     * identifier can be obtained with <code class=
     * "java">{@linkplain PathContext#navigator() navigator}().{@linkplain Navigator#locate(String) locate}("").{@linkplain PathReference#absolute() absolute()}</code>,
     * and elements of the path to the application resource are
     * accessible through <code class=
     * "java">{@linkplain PathContext#navigator() navigator}().{@linkplain Navigator#resourceElements() resourceElements}()</code>.
     * 
     * </ul>
     * 
     * <p>
     * The resolution process is as follows:
     * 
     * <ol>
     * 
     * <li>
     * <p>
     * The path info and script name are extracted from the CGI
     * parameters <samp>{@value "%s" CGIParameters#PATH_INFO}</samp> and
     * <samp>{@value "%s" CGIParameters#SCRIPT_NAME}</samp>
     * respectively.
     * 
     * <li>
     * <p>
     * The script name is split on forward slashes into path elements.
     * Empty elements are removed, so a script name of
     * <samp>/foo/bar/baz</samp> becomes the list <samp>foo</samp>,
     * <samp>bar</samp>, <samp>baz</samp>.
     * 
     * <li>
     * <p>
     * One of the following happens:
     * 
     * <ul>
     * 
     * <li>
     * <p>
     * If the path info is not {@code null}, it is split into path
     * elements (with leading and trailing empty elements preserved).
     * This will form the {@linkplain Navigator#resourceElements()
     * service resource path}. The elements of the script name will be
     * used unchanged in the search process below.
     * 
     * <li>
     * <p>
     * If the path info is {@code null}, the script filename is
     * extracted from the CGI parameter <samp>{@value "%s"
     * CGIParameters#SCRIPT_FILENAME}</samp>, and parsed as a URI. If
     * the scheme is <samp>{@value #APACHE_PROXY_SCHEME}</samp>, the
     * whole raw scheme-specific part of the URI is parsed as another
     * URI, and its decoded path is split on slashes with empty elements
     * removed.
     * 
     * <p>
     * If the last element of that sequence is identical to the last
     * element of the script name's sequence, it is removed from both
     * sequences. This is repeated until the last elements differ, or
     * either sequence runs out of elements.
     * 
     * <p>
     * The elements that were removed will later will form the
     * {@linkplain Navigator#resourceElements() service resource
     * identifier}.
     * 
     * <li>
     * <p>
     * If the path info is {@code null}, and the script filename scheme
     * is not {@value #APACHE_PROXY_SCHEME}, the
     * {@linkplain Navigator#resourceElements() service resource
     * identifier} will be an empty list.
     * 
     * </ul>
     * 
     * <li>
     * <p>
     * A server-specific internal service identifier is constructed from
     * the CGI parameters, and then remaining elements of the script
     * name sequence are appended as path elements. This URI prefix is
     * matched against registered internal service identifiers to
     * identify a service context. If no context is found, a
     * server-independent internal service identifier is constructed by
     * ignoring scheme, host and port parts, and another match is
     * attempted.
     * 
     * <li>
     * <p>
     * One of the following results is returned:
     * 
     * <ul>
     * 
     * <li>
     * <p>
     * If no instance is found, the service context will be
     * {@code null}, and the external service identifier is the
     * server-specific internal service identifier.
     * 
     * <li>
     * <p>
     * If an instance is found (along with a corresponding external
     * service identifier), it will be provided as the service context,
     * and the external service identifier is that found with it.
     * 
     * </ul>
     * 
     * </ol>
     * 
     * @param params the CGI parameters defining the context
     * 
     * @return the path context corresponding to the CGI context
     * 
     * @constructor
     */
    public PathContext<C>
        recognize(Map<? super String, ? extends String> params) {
        /* Determine from the local environment the correct internal
         * script name and path info. */
        final String pathInfo = params.get(CGIParameters.PATH_INFO);
        final String scriptName = params.get(CGIParameters.SCRIPT_NAME);

        List<String> scriptElems = Utils.decomposePathPrefix(scriptName);
        int scriptLen = scriptElems.size();
        final List<String> resource;
        do {
            if (pathInfo != null) {
                /* The virtual path has already been split into the
                 * script name and the path info. This is true for at
                 * least Apache using handler fcgid-script. */
                resource = Utils.decomposeInternalPath(pathInfo);
                break;
            }

            final URI scriptFilename =
                URI.create(params.get(CGIParameters.SCRIPT_FILENAME));
            if (APACHE_PROXY_SCHEME
                .equalsIgnoreCase(scriptFilename.getScheme())) {
                final URI ssp =
                    URI.create(scriptFilename.getRawSchemeSpecificPart());
                /* Apache ProxyPass is probably being used. As an
                 * example, take ssp as
                 * <fcgi://localhost:8000/main/a/b/c>. Suppose a leading
                 * part of this is the second argument to ProxyPass,
                 * e.g. <fcgi://localhost:8000/main>, and the first
                 * argument is /server/part, with the script name being
                 * /server/part/a/b/c. */
                /* passPath is ["main", "a", "b", "c"]. */
                var passPath = Utils.decomposePathPrefix(ssp.getPath());
                final int passLen = passPath.size();
                int i = 0;
                while (i < scriptLen && i < passLen) {
                    var scriptElem = scriptElems.get(scriptLen - i - 1);
                    var passElem = passPath.get(passLen - i - 1);
                    if (!scriptElem.equals(passElem)) break;
                    i++;
                }
                /* We should now be able to identify the script as
                 * /server/part (the first ProxyPass argument), and the
                 * path within it as /a/b/c. */
                resource =
                    Stream
                        .concat(Stream.of(""), scriptElems
                            .subList(scriptLen - i, scriptLen).stream())
                        .toList();
                scriptElems = scriptElems.subList(0, scriptLen - i);
                break;
            }

            /* We'll just have to deal with having no path info. */
            resource = Collections.emptyList();
        } while (false);

        /* Get the local server identity, and see if we have any entries
         * for it. */
        final URI internalServer =
            getInternalServer(defaultPorts, params).resolve("/");
        var sm = instances.get(internalServer);

        /* Combine the script name with the local server details, to see
         * if we get a match. */
        final C ctxt;
        final URI server;
        final List<String> script;
        Instance<C> instance = null;

        /* Try the matching server, if available. */
        if (sm != null) instance = sm.get(scriptElems);

        /* Try the anonymous server, if available. */
        if (instance == null) {
            sm = instances.get(ANON_SERVER);
            if (sm != null) instance = sm.get(scriptElems);
        }
        if (instance == null) {
            ctxt = null;
            server = internalServer;
            script = scriptElems;
        } else {
            ctxt = instance.context;
            server = instance.server;
            script = instance.prefix;
        }

        return new PathContext<>(ctxt, server, script, resource);
    }

    private static final String HOST_PARAM =
        Http.fieldNameAsCGI(FieldNames.HOST);

    /**
     * Append the host and port based on protocol.
     *
     * <p>
     * The protocol name <samp>HTTP</samp> is recognized, and the value
     * of the parameter <samp>HTTP_HOST</samp> is appended if present.
     *
     * @param result the string to append to
     *
     * @param protocol the protocol
     *
     * @param params other CGI parameters
     *
     * @return {@code true} if the protocol was recognized and an
     * address was appended; {@code false} otherwise
     */
    private static boolean
        appendProtocolAddress(StringBuilder result, String protocol,
                              Map<? super String, ? extends String> params) {
        switch (protocol) {
        case "HTTP" -> {
            String httpHost = params.get(HOST_PARAM);
            if (httpHost != null) {
                result.append(httpHost);
                return true;
            }
            return false;
        }
        default -> {
            return false;
        }
        }
    }

    /**
     * Get the internal server address from CGI parameters. The
     * parameters <samp>{@value "%s"
     * CGIParameters#REQUEST_SCHEME}</samp>, <samp>{@value "%s"
     * CGIParameters#SERVER_NAME}</samp> and <samp>{@value "%s"
     * CGIParameters#SERVER_PORT}</samp> are used. However, if the
     * protocol in <samp>{@value "%s"
     * CGIParameters#SERVER_PROTOCOL}</samp> is recognized, and supports
     * virtual hosting, the virtual host is used instead of
     * <samp>{@value "%s" CGIParameters#SERVER_NAME}</samp> and
     * <samp>{@value "%s" CGIParameters#SERVER_PORT}</samp>.
     *
     * <p>
     * Only HTTP is recognized, and the value of <samp>HTTP_HOST</samp>
     * specifies both the host and port.
     *
     * @param defaultPorts the case-insensitive mapping to default ports
     *
     * @param params CGI parameters
     *
     * @return a URI consisting of scheme, host and optional port, based
     * on the supplied CGI parameters
     *
     * @throws NullPointerException if
     * <samp>{@value CGIParameters#SERVER_PROTOCOL}</samp> is not set in
     * the CGI parameters
     *
     * @throws IllegalArgumentException if
     * <samp>{@value CGIParameters#SERVER_PROTOCOL}</samp> is malformed
     */
    private static URI
        getInternalServer(Map<? super String, ? extends Number> defaultPorts,
                          Map<? super String, ? extends String> params) {
        /* Identify the protocol and version. */
        String protocolText =
            Objects.requireNonNull(params.get(CGIParameters.SERVER_PROTOCOL),
                                   CGIParameters.SERVER_PROTOCOL);
        var protocol = ServerProtocol.of(protocolText);
        StringBuilder result = new StringBuilder();
        final String scheme = params.get(CGIParameters.REQUEST_SCHEME);
        result.append(scheme).append("://");
        if (!appendProtocolAddress(result, protocol.name(), params)) {
            /* We don't understand the protocol, so just use the generic
             * name and port. Omit the port if we know it's the default
             * for the scheme. */
            result.append(params.get(CGIParameters.SERVER_NAME));
            int port = Integer.parseInt(params.get(CGIParameters.SERVER_PORT));
            if (port != defaultPort(defaultPorts, scheme))
                result.append(':').append(port);
        }
        return URI.create(result.toString());
    }

    /**
     * Get the default port for a given scheme.
     *
     * @param defaultPorts the case-insensitive mapping to default ports
     *
     * @param scheme the scheme
     *
     * @return the default port; or <code>-1</code> if unknown
     */
    private static int
        defaultPort(Map<? super String, ? extends Number> defaultPorts,
                    String scheme) {
        Number port = defaultPorts.get(scheme);
        return port == null ? -1 : port.intValue();
    }

    /**
     * @hidden
     */
    public static void main(String[] args) throws Exception {
        /* Initialization stage */
        Properties props = new Properties();
        props.setProperty("main.external", "https://example.com/zarquon");
        props.setProperty("main.internal", "http://backend.local:3000/foo/bar");
        PathConfiguration<String> pathConfig = PathConfiguration.<String>start()
            .detect(PropertyInstances.<String>start(props).map(s -> s).build())
            .create();

        /* Invocation stage */
        Map<String, String> params = new HashMap<>();
        params.put(CGIParameters.REQUEST_SCHEME, "http");
        params.put(CGIParameters.SCRIPT_NAME, "/foo/bar");
        params.put(CGIParameters.SCRIPT_FILENAME, "/var/www/html/foo/bar/baz");
        params.put(CGIParameters.PATH_INFO, "/a/b/c");
        params.put(CGIParameters.SERVER_PROTOCOL, "HTTP/1.1");
        params.put(CGIParameters.SERVER_NAME, "backend.local");
        params.put(CGIParameters.SERVER_PORT, "3000");
        params.put(HOST_PARAM, "backend.local:3000");
        params.put(CGIParameters.GATEWAY_INTERFACE, "CGI/1.1");
        PathContext<String> pathCtxt = pathConfig.recognize(params);
        Navigator navigator = pathCtxt.navigator();
        System.out.printf("Instance: %s%n", pathCtxt.instance());
        System.out.printf("Resource: [%s] or %s%n", navigator.resource(),
                          navigator.resourceElements());

        /* Referencing */
        String[] refs = { "", "/", "/my/old/man", "my/old/man", "/a/b/man",
            "a/b/man", "/a/b/", "a/b/", "/a/b", "a/b", "/a/", "a/" };
        for (String ref : refs) {
            try {
                PathReference pr = navigator.locate(ref);
                System.out.printf("[%s] -> %s %s %s%n", ref, pr.relative(),
                                  pr.local(), pr.absolute());
            } catch (ExternalPathException ex) {
                System.out.printf("[%s] is external%n", ref);
            }
        }
    }
}
