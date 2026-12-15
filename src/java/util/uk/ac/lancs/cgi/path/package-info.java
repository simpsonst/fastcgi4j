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

/**
 * Provides utilities for understanding a script's location (possibly
 * behind a reverse proxy), and generating relative and absolute URIs to
 * its own internal resources.
 * 
 * <p>
 * At start-up, a FastCGI program can build a
 * {@link uk.ac.lancs.cgi.path.PathConfiguration} object, configuring it
 * with knowledge about internal and external URIs, and how they relate.
 * For each relation, it can also specify an application-defined service
 * context. Then, per session, a
 * {@link uk.ac.lancs.cgi.path.PathContext} can be created from the
 * session's CGI parameters. This yields both the instance context and a
 * {@link uk.ac.lancs.cgi.path.Navigator}. Given a path to an internal
 * resource, the latter yields a
 * {@link uk.ac.lancs.cgi.path.PathReference}, from which relative,
 * local or absolute URIs can be obtained.
 * 
 * <p>
 * Classes in this package revolve around the following definitions:
 * 
 * <dl>
 * 
 * <dt>URI prefix
 * 
 * <dd>
 * <p>
 * A URI prefix is an identifying common prefix of multiple related
 * URIs. As a URI prefix, it does not end in a slash, and has no query
 * string. It matches itself as a URI, and any similar URI where the
 * virtual path is extended by first appending a forward slash
 * (<samp>/</samp>, U+002F). Here is an example URI prefix:
 * 
 * <pre>
 * http://example.com/some/path
 * </pre>
 * 
 * <p>
 * It matches all of the following URIs:
 * 
 * <pre>
 * http://example.com/some/path
 * http://example.com/some/path/
 * http://example.com/some/path/here
 * http://example.com/some/path/and/here
 * http://example.com/some/path/and/here/too/
 * </pre>
 * 
 * <p>
 * It does not match any of these URIs:
 * 
 * <pre>
 * <strong>https</strong>://example.com/some/path
 * http://example.<strong>org</strong>/some/path
 * http://example.com/some/<strong>other/path</strong>
 * http://example.com/some/pat
 * http://example.com/<strong>sum/path</strong>
 * http://example.com/some/path<strong>ology</strong>
 * http://example.com/some/path<strong>ological/behavior</strong>
 * </pre>
 * 
 * <p>
 * In some cases, where a URI prefix is expected as configuration, a URI
 * may be normalized by removing any trailing slash.
 * 
 * <dt>service
 * 
 * <dd>
 * <p>
 * A service is provided by a {@link uk.ac.lancs.fastcgi.Responder}
 * implementation in the way it responds to requests.
 * 
 * <dt>service instance
 * 
 * <dd>
 * <p>
 * A service instance is the provision of a service by an implementation
 * with specific configuration. A single implementation may provide
 * multiple instances, even from a single application process, each
 * instance having a distinct configuration. Instances may differ by,
 * for example, the back-end database used, or the URI bases of static
 * resources to be referenced from generated content.
 * 
 * <dt>service context
 * 
 * <dd>
 * <p>
 * A service context is a run-time configuration of a service instance.
 * It is an instance of an application-defined class (the type parameter
 * {@code <C>} on classes {@link uk.ac.lancs.cgi.path.PathConfiguration}
 * and {@link uk.ac.lancs.cgi.path.PathContext}) allowing the
 * application to provide multiple instances of the same service through
 * a single implementation.
 * 
 * <dt>external service identifier
 * <dt>external prefix
 * 
 * <dd>
 * <p>
 * The external service identifier is a URI prefix common to all URIs
 * used by clients to access resources in a service instance.
 * 
 * <dt>service resource path
 * 
 * <dd>
 * <p>
 * The service resource path of a request/session is the request URI
 * with the external service URI prefix removed. It is a possibly empty
 * sequence of <samp>/</samp>-separated string elements. The first
 * element, if present, is always an empty string, as a non-empty
 * resource path always begins with a <samp>/</samp>. The last element
 * may be empty, corresponding to a <samp>/</samp>-terminated path.
 * Under regular CGI, and some FastCGI configurations, the service
 * resource path is the <samp>{@value "%s"
 * uk.ac.lancs.cgi.CGIParameters#PATH_INFO}</samp> parameter.
 * 
 * <dt>internal service identifier
 * <dt>internal prefix
 * 
 * <dd>
 * <p>
 * The internal service identifier is a URI prefix common to all URIs
 * which directly invoke the FastCGI application. It may differ from the
 * external prefix if, say, a reverse proxy is used, but it may also be
 * the same. It can be rebuilt from CGI parameters.
 * 
 * </dl>
 * 
 * <p>
 * {@link uk.ac.lancs.cgi.path.PathConfiguration} records one or more
 * tuples consisting of external prefix, internal prefix and service
 * context. Given the CGI parameters of a request/session, it can
 * establish the internal prefix and service resource path, map the
 * internal prefix to an external prefix and service context, and then
 * present the context along with a
 * {@link uk.ac.lancs.cgi.path.Navigator} encapsulating the external
 * prefix and service resource path. This tells the application which
 * service instance and internal resource to operate on, how to build
 * local or relative URIs to other resources in the same service
 * instance for content generation, and how to build absolute URIs in
 * <samp>{@value "%s" uk.ac.lancs.http.FieldNames#LOCATION}</samp>
 * header fields to redirect the client to them.
 * 
 * <p>
 * For example, a service instance may be made available under the
 * following <em>external</em> URI prefix:
 * 
 * <pre>
 * https://example.org/myapp
 * </pre>
 * 
 * <p>
 * This server is actually a reverse proxy configured to map requests
 * under that prefix to this <em>internal</em> URI prefix:
 * 
 * <pre>
 * http://backend.local:3000/path/to/script
 * </pre>
 * 
 * <p>
 * &hellip;the server of which invokes a FastCGI application. If a
 * request for the following is made on the proxy:
 * 
 * <pre>
 * https://example.org/myapp/path/info/part
 * </pre>
 * 
 * <p>
 * &hellip;it maps the request to this URI:
 * 
 * <pre>
 * http://backend.local:3000/path/to/script/path/info/part
 * </pre>
 * 
 * <p>
 * This is split into various CGI parameters. Given the external and
 * internal service URI prefixes above, along with an
 * application-defined service context (an instance of {@code C}),
 * {@link uk.ac.lancs.cgi.path.PathConfiguration} will recognize these
 * parameters, recover the external URI prefix
 * <samp>https://example.org/myapp</samp> and the configured service
 * context, and deduce that the service resource path is
 * <samp>/path/info/part</samp>.
 * 
 * @author simpsons
 */
package uk.ac.lancs.cgi.path;
