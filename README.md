# Purpose

This library enables Java programs to serve FastCGI requests.
It features:

- support for responders, filters and authorizers;

- multithreading, optionally using [virtual threads](https://openjdk.org/jeps/425);

- concurrent requests per connection;

- support for both stand-alone and server-managed life cycles;

- Unix-domain and Internet-domain communication with web server;

- [RFC2774](https://www.rfc-editor.org/info/rfc2774/) namespaced fields;

- MIME form parsing;

- negotiation of content encodings;

- path-based instance selection and internal navigation.

There's also support for an experimental extension to FastCGI allowing [request and response trailers](trailers.md), but you probably won't find a web server that supports it.

# Prerequisites

Java release 21 or later is required.
Release 19 and 20 might work with preview language features enabled.

[Jardeps](https://github.com/simpsonst/jardeps) is required to build the Java components using the supplied GNU makefile.
To build and install Jardeps in `/usr/local`:

```
cd /tmp
git clone https://github.com/simpsonst/jardeps.git
cd jardeps
make
sudo make install
```

A few C/Bash programs are included, and [Binodeps](https://github.com/simpsonst/binodeps) is required to build them using the supplied GNU makefile.
To build and install Binodeps in `/usr/local`:

```
cd /tmp
git clone https://github.com/simpsonst/binodeps.git
cd binodeps
make
sudo make install
```

It is also possible to disable the C/Bash components by building and installing FastCGI4j with `ENABLE_C=no`, as shown below.

# Installation

A GNU `Makefile` is provided.
You can override default configuration by creating `config.mk` adjacent to `Makefile`, or by creating `fastcgi4j-env.mk` anywhere in GNU Make's search path (as set by `-I`), and placing overrides in either of those files.
The main variables you might want to override are:

* `PREFIX` &ndash; the installation directory, defaulting to `/usr/local`

* `JAVACFLAGS` &ndash; Append additional Java compilation switches to this variable.

* `CFLAGS` &ndash; Append additional C compilation switches to this variable.

* `LDFLAGS` &ndash; Append additional C linking switches to this variable.

[Virtual threads](https://openjdk.org/jeps/425) are a preview feature for JDK19 and JDK20, so if you're using those versions, you should set this in your `config.mk` or `fastcgi4j-env.mk`:

```
JAVACFLAGS += --enable-preview
```

The C programs have few dependencies, except for POSIX.1-2008, so you'll probably be fine on a recent Linux platform.
For GCC, you might want to set:

```
CFLAGS += -O2 -std=gnu11
```

You can disable the compilation and installation of the C/Bash components, and eliminate the dependency on Binodeps, by setting:

```
ENABLE_C=no
```

Build and install FastCGI4j to a privileged location (such as `/usr/local`) using:

```
make && sudo make install
```

For an unprivileged location (such as `~/.local`), just use one of these:

```
make && make install
make all install
```

Files installed include:

```
$(PREFIX)/bin/fastcgi4j
$(PREFIX)/libexec/fastcgi4j/bindwrap
$(PREFIX)/libexec/fastcgi4j/testwrap
$(PREFIX)/share/java/fastcgi4j_app.jar
$(PREFIX)/share/java/fastcgi4j_augctxt.jar
$(PREFIX)/share/java/fastcgi4j_demos.jar
$(PREFIX)/share/java/fastcgi4j_engine.jar
$(PREFIX)/share/java/fastcgi4j_env.jar
$(PREFIX)/share/java/fastcgi4j_iis.jar
$(PREFIX)/share/java/fastcgi4j_inet.jar
$(PREFIX)/share/java/fastcgi4j_inherit.jar
$(PREFIX)/share/java/fastcgi4j_pathinst.jar
$(PREFIX)/share/java/fastcgi4j_pattannot.jar
$(PREFIX)/share/java/fastcgi4j_pattproc.jar
$(PREFIX)/share/java/fastcgi4j_proto.jar
$(PREFIX)/share/java/fastcgi4j_role.jar
$(PREFIX)/share/java/fastcgi4j_soft.jar
$(PREFIX)/share/java/fastcgi4j_stdeng.jar
$(PREFIX)/share/java/fastcgi4j_threads.jar
$(PREFIX)/share/java/fastcgi4j_transport.jar
$(PREFIX)/share/java/fastcgi4j_unix.jar
$(PREFIX)/share/java/fastcgi4j_util.jar
```

# Writing a FastCGI application

Refer to the [Java API documentation](https://www.lancaster.ac.uk/~simpsons/javadoc/fastcgi4j/) for details.

Define the application's behaviour by implementing at least one of the three roles [`Responder`](https://www.lancaster.ac.uk/~simpsons/javadoc/fastcgi4j/fastcgi4j-1/uk/ac/lancs/fastcgi/Responder), [`Filter`](https://www.lancaster.ac.uk/~simpsons/javadoc/fastcgi4j/fastcgi4j-1/uk/ac/lancs/fastcgi/Filter) or [`Authorizer`](https://www.lancaster.ac.uk/~simpsons/javadoc/fastcgi4j/fastcgi4j-1/uk/ac/lancs/fastcgi/Authorizer).
This is your *role implementation*.
Some example implementations can be found in `src/java/demos/`.

For a quick-and-dirty implementation, write a class that extends [`FastCGIApplication`](https://www.lancaster.ac.uk/~simpsons/javadoc/fastcgi4j/fastcgi4j-1/uk/ac/lancs/fastcgi/app/FastCGIApplication) and implements [`Responder`](https://www.lancaster.ac.uk/~simpsons/javadoc/fastcgi4j/fastcgi4j-1/uk/ac/lancs/fastcgi/Responder).
Use [`fastcgi4j`](invoke.md) to build a small script to run it, either stand-alone or via the server.
This method is compatible with both stand-alone and server-managed life cycles.

For a more sophisticated application:

1. Define a class configured from Java properties to take either a [`ResponderSession`](https://stevocity.me.uk/javadoc/fastcgi4j/fastcgi4j-1/uk/ac/lancs/fastcgi/ResponderSession) (like [`Responder`](https://www.lancaster.ac.uk/~simpsons/javadoc/fastcgi4j/fastcgi4j-1/uk/ac/lancs/fastcgi/Responder) does), or perhaps an augmented session like [`HttpResponderSession`](https://stevocity.me.uk/javadoc/fastcgi4j/fastcgi4j-1/uk/ac/lancs/fastcgi/http/HttpResponderSession), along with a [`Navigator`](https://stevocity.me.uk/javadoc/fastcgi4j/fastcgi4j-1/uk/ac/lancs/cgi/path/Navigator):

       class MyInstance {
         MyInstance(Properties config) { ... }

         void respond(HttpResponderSession session, Navigator navigator) {
           ...
         }
       }
1. Override [`init`](https://stevocity.me.uk/javadoc/fastcgi4j/fastcgi4j-1/uk/ac/lancs/fastcgi/app/FastCGIApplication-method-init/0uk$ac$lancs$fastcgi$app$FastCGIConfiguration/1java$lang$String) in your `FastCGIApplication`, and use its invocation to set up a [`PathConfiguration`](https://stevocity.me.uk/javadoc/fastcgi4j/fastcgi4j-1/uk/ac/lancs/cgi/path/PathConfiguration) from properties referenced on the command line, creating as many instances of your `MyInstance` class as specified by the properties.
  Then specify an in-line responder that uses the `PathConfiguration` to identify which instance to delegate to, and provide it with a `Navigator` and `HttpResponderSession`:

       class MyApp extends FastCGIApplication {
         void init(FastCGIConfiguration cfg, String[] args) {
           Properties props = ...; // from command line
           var propInsts =
             PropertyInstances<MyInstance>.start(props)
                 .mapFromProperties(p -> new MyInstance(p))
                 .complete().build();
           var pathCfg = PathConfiguration.detect(propInsts);

           final var httpRspCtxt = new HttpResponderContext() { };
           cfg.setResponder(session -> {
             var pathCtxt = pathCfg.recognize(session.parameters());
             MyInstance inst = pathCtxt.instance();
             if (inst == null) {
               session.setStatus(ResponseCodes.NOT_FOUND);
               return;
             }
             try (var httpSession =
                      new HttpResponderSession(session, httpRspCtxt)) {
               inst.respond(httpSession, pathCtxt.navigator());
             }
           });
         }
       }

All your responder logic now goes in `MyInstance.respond`, and there you have access to any configuration available in the provided properties.
You provide properties such as these via the command line:

```
main.external=https://example.com/custom
main.db=jdbc:...
main.db.creds=/etc/myapp/secret/creds.properties
main.stylesheet.base=/styles/
main.templates.base=/templates/
main.templates.home=/
```

Then one instance of `MyInstance` will be created with these properties:

```
db=jdbc:...
db.creds=/etc/myapp/secret/creds.properties
stylesheet.base=/styles/
templates.base=/templates/
templates.home=/
```

Assuming you've configured this server to invoke your application, when a client invokes (say) `https://example.com/custom/search?q=help`, your `MyInstance.respond` will be invoked with an augmented HTTP session, and with a navigator indicating the resource `/search`.

Taking this a little further, you could have multiple methods inside `MyInstance`, and dispatch to each one automatically based on resource path, using [`PatternDispatcher`](https://stevocity.me.uk/javadoc/fastcgi4j/fastcgi4j-1/uk/ac/lancs/fastcgi/pattern/PatternDispatcher):

1. Define an interface to dispatch different `PATH_INFO`-like sub-paths to different implementations:

       interface Actions {
         @ForPath("/search")
         void search(Matcher m);

         @ForPath("/data/(?<uuid>[^/]+)")
         void data(Matcher m);
       }

       class MyInstance {
         private static final PatternDispatcher<Actions> dispatcher =
           PatternDispatcher.of(Actions.class);
       }
1. Define a class to implement these methods in a given session context:

       class MyInstance {
         class ReqCtxt implements Actions {
           ReqCtxt(HttpResponderSession session, Navigator navigator) {
             this.session = session;
             this.navigator = navigator;
           }

           final HttpResponderSession session;
           final Navigator navigator;

           void respond() {
             switch (dispatcher.dispatch(session.method(),
                                         navigator.resource(),
                                         this)) {
             case NO_PATH:
               // if the resource is not recognized by Actions
               break;

             case NO_METHOD:
               // if a method is not allowed on a recognized resource
               break;
             }
           }

           ... // implementations of Actions methods
         }

         void respond(HttpResponderSession session, Navigator navigator) {
           new ReqCtxt(session, navigator).respond();
         }
       }

As members of `ReqCtxt`, an inner class of `MyInstance`, those implementations of `Actions` methods have per-instance configuration to fulfil requests expressed by `session`, along with a per-request navigator to help build links to neighbouring resources in generated content.


# Demonstration

Create a script that will be executed as a FastCGI process:

```
#!/bin/bash

exec /usr/local/bin/fastcgi4j --demo MD5SumWrappedApp
```

The responder within it simply displays its environment, and an MD5 hash of the request body.
Oooh!

If your script is available through (say) `http://localhost/foo`, point your browser at it, and the response should include a line:

```
Digest: d41d8cd98f00b204e9800998ecf8427e
```

That's the MD5 sum for an empty file, since a `GET` was issued by the browser with a (necessarily) empty request body.
If you want to test sending a non-empty request body, you could use `curl`:

```
curl -T somefile.txt -X POST "http://localhost/foo"
```

Confirm that the correct hash was calculated by hashing the file yourself:

```
md5sum somefile.txt
```


# How it works

A stand-alone Internet-domain implementation in Java is fairly trivial.
Unix-domain and server-managed implementations were expected to be more problematic.
The first requires Unix-domain sockets in Java, and the second requires a means to get a server socket from file descriptor 0, which is how a socket is provided to a server-managed process.

Fortunately, JDK 16 introduced [`UnixDomainSocketAddress`](https://docs.oracle.com/en/java/javase/26/docs/api/java.base/java/net/UnixDomainSocketAddress.html), and presumably some Unix-domain socket support appeared at the same time.
In OpenJDK 18, this is (still?) limited to a [`ServerSocketChannel`](https://docs.oracle.com/en/java/javase/26/docs/api/java.base/java/nio/channels/ServerSocketChannel.html);
you can't have a Unix-domain [`ServerSocket`](https://docs.oracle.com/en/java/javase/26/docs/api/java.base/java/net/ServerSocket.html), only the channel.

As far back as JDK 1.5, [`System.inheritedChannel()`](https://docs.oracle.com/en/java/javase/26/docs/api/java.base/java/lang/System.html#inheritedChannel%28%29) could provide access (on Linux, at least) to file descriptor 0, and generate a `ServerSocketChannel` from it.
Hence, both Unix-domain and server-managed implementations (and their combination) are possible natively.

See also the [software architecture](soft-arch.md).


# Annotation processor

`fastcgi4j_pattannot.jar` and `fastcgi4j_augctxt.jar` provide a means to annotate methods of an interface to have requests dispatched to them according to request method and virtual path.
`fastcgi4j_pattproc.jar` provides an annotation processor to those annotations (the regular expression syntax) and their methods (the signature).
