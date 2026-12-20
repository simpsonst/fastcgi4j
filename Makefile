all::

PREFIX=/usr/local
SED ?= sed
FIND ?= find
XARGS ?= xargs
CMP ?= cmp -s
CP ?= cp

ENABLE_C ?= yes

VWORDS:=$(shell src/getversion.sh --prefix=v MAJOR MINOR PATCH DOCS)
VERSION:=$(word 1,$(VWORDS))
BUILD:=$(word 2,$(VWORDS))

## Provide a version of $(abspath) that can cope with spaces in the
## current directory.
myblank:=
myspace:=$(myblank) $(myblank)
MYCURDIR:=$(subst $(myspace),\$(myspace),$(CURDIR)/)
MYABSPATH=$(foreach f,$1,$(if $(patsubst /%,,$f),$(MYCURDIR)$f,$f))

-include fastcgi4j-env.mk
-include $(call MYABSPATH,config.mk)

lc=$(subst A,a,$(subst B,b,$(subst C,c,$(subst D,d,$(subst E,e,$(subst F,f,$(subst G,g,$(subst H,h,$(subst I,i,$(subst J,j,$(subst K,k,$(subst L,l,$(subst M,m,$(subst N,n,$(subst O,o,$(subst P,p,$(subst Q,q,$(subst R,r,$(subst S,s,$(subst T,t,$(subst U,u,$(subst V,v,$(subst W,w,$(subst X,x,$(subst Y,y,$(subst Z,z,$1))))))))))))))))))))))))))

JARDEPS_SRCDIR=src/java
JARDEPS_DEPDIR=src
JARDEPS_MERGEDIR=src/merge

## The following stakeholders are defined:
##
## role: application-specific behaviour in responding to FastCGI
## requests
##
## application: deployment-specific behaviour in starting up a FastCGI
## application
##
## transport: connection-specific behaviour in communicating between
## server and FastCGI application (e.g., stand-alone vs forked,
## UNIX-domain vs INET-domain, etc)
##
## engine: behaviour connecting protocol messages to roles
##
## deployment: invocation, not necessarily any development
##
## The various source trees are designed to minimize dependencies for
## developers operating in a single role.  There's usually room for
## improvement.

## These classes are extracted from util, allowing implementations
## without dependency on the entire util jar.
SELECTED_JARS += fastcgi4j_pathinst
trees_fastcgi4j_pathinst += pathinst
roots_pathinst += $(found_pathinst)

## These classes have some general utility in building FastCGI
## applications, but have no dependency on them.  They include MIME
## multipart support.  Stakeholders: none, but potentially useful to
## all
SELECTED_JARS += fastcgi4j_util
trees_fastcgi4j_util += util
roots_util += $(found_util)
deps_util += pathinst
files_util/uk.ac.lancs.cgi.path += default-ports.properties

## These classes define the FastCGI roles and their contexts.  Role
## and framework implementations need these.  Stakeholders: role,
## engine
SELECTED_JARS += fastcgi4j_role
trees_fastcgi4j_role += role
roots_role += $(found_role)

## These classes serialize and de-serialize FastCGI protocol messages.
## Stakeholders: engine
SELECTED_JARS += fastcgi4j_proto
trees_fastcgi4j_proto += proto
roots_proto += $(found_proto)

## These classes define environmental control of FastCGI applications.
## Stakeholders: transport
SELECTED_JARS += fastcgi4j_env
trees_fastcgi4j_env += env
roots_env += $(found_env)

## These classes define the engine framework.  Stakeholders: engine
SELECTED_JARS += fastcgi4j_engine
trees_fastcgi4j_engine += engine
roots_engine += $(found_engine)
deps_engine += role
deps_engine += transport

## These are annotation used to provide augmented contexts, and
## independently the annotation processor that checks them.
SELECTED_JARS += fastcgi4j_pattannot
trees_fastcgi4j_pattannot += pattannot
roots_pattannot += $(found_pattannot)

SELECTED_JARS += fastcgi4j_pattproc
trees_fastcgi4j_pattproc += pattproc
roots_pattproc += $(found_pattproc)
deps_pattproc += pattannot

## These classes make use of role contexts, and help in the
## implementation of roles.  Stakeholders: role
SELECTED_JARS += fastcgi4j_augctxt
trees_fastcgi4j_augctxt += augctxt
roots_augctxt += $(found_augctxt)
deps_augctxt += role
deps_augctxt += util
deps_augctxt += pattannot



## These classes define an application shell.  They are of use to
## application implementations, and bind together role implementations
## with engines and transports.  Stakeholders: engine, application,
## transport
SELECTED_JARS += fastcgi4j_app
trees_fastcgi4j_app += app
roots_app += $(found_app)
deps_app += role
deps_app += transport
deps_app += engine

## These provide an abstraction of thread provision, so that soft
## thread/virtual thread/fibres can be used when available.
## Stakeholders: engine, deployment
SELECTED_JARS += fastcgi4j_threads
trees_fastcgi4j_threads += threads
roots_threads += $(found_threads)
deps_threads += engine

## These provide soft threads automatically when included in the
## classpath.  Stakeholders: deployment
SELECTED_JARS += fastcgi4j_soft
trees_fastcgi4j_soft += soft
roots_soft += $(found_soft)
deps_soft += engine
deps_soft += threads

## These are engine plugins.  Stakeholders: deployment
SELECTED_JARS += fastcgi4j_stdeng
trees_fastcgi4j_stdeng += stdeng
roots_stdeng += $(found_stdeng)
deps_stdeng += role
deps_stdeng += transport
deps_stdeng += engine
deps_stdeng += proto
deps_stdeng += threads
deps_stdeng += util



## These classes define the transport framework.  Stakeholders:
## engine, transport
SELECTED_JARS += fastcgi4j_transport
trees_fastcgi4j_transport += transport
roots_transport += $(found_transport)

## This is the stand-alone Internet-domain transport plugin.
## Stakeholders: deployment
SELECTED_JARS += fastcgi4j_inet
trees_fastcgi4j_inet += inet
roots_inet += $(found_inet)
deps_inet += transport
deps_inet += env

## This is the inherited-channel transport plugin.  Stakeholders:
## deployment
SELECTED_JARS += fastcgi4j_inherit
trees_fastcgi4j_inherit += inherit
roots_inherit += $(found_inherit)
deps_inherit += transport
deps_inherit += env

## This is the stand-alone UNIX-domain transport plugin.
## Stakeholders: deployment
SELECTED_JARS += fastcgi4j_unix
trees_fastcgi4j_unix += unix
roots_unix += $(found_unix)
deps_unix += transport
deps_unix += env

## This is the IIS transport plugin.  Stakeholders: deployment
SELECTED_JARS += fastcgi4j_iis
trees_fastcgi4j_iis += iis
roots_iis += $(found_iis)
deps_iis += transport



## These are demonstration applications.  Stakeholders: role,
## application
SELECTED_JARS += fastcgi4j_demos
trees_fastcgi4j_demos += demos
roots_demos += $(found_demos)
deps_demos += role
deps_demos += transport
deps_demos += augctxt
deps_demos += app
deps_demos += engine
deps_demos += util
deps_demos += pathinst

## These are unit tests.  Stakeholders: engine, transport
jars += tests
roots_tests += $(found_tests)
deps_tests += role
deps_tests += augctxt
deps_tests += app
deps_tests += stdeng
deps_tests += pathinst
deps_tests += util

jars += $(SELECTED_JARS)

bindwrap_obj += bindwrap

testwrap_obj += testwrap


SHAREDIR ?= $(PREFIX)/share/fastcgi4j
LIBEXECDIR ?= $(PREFIX)/libexec/fastcgi4j


include jardeps.mk
-include jardeps-install.mk

DOC_OVERVIEW=src/java/overview.html
DOC_CLASSPATH += $(jars:%=$(JARDEPS_OUTDIR)/%.jar)
DOC_SRC=$(call jardeps_srcdirs4jars,$(SELECTED_JARS))
DOC_CORE=fastcgi4j
DOC_PKGS += uk.ac.lancs.fastcgi
DOC_PKGS += uk.ac.lancs.fastcgi.http.ots
DOC_PKGS += uk.ac.lancs.fastcgi.http
DOC_PKGS += uk.ac.lancs.fastcgi.filter
DOC_PKGS += uk.ac.lancs.fastcgi.pattern
DOC_PKGS += uk.ac.lancs.fastcgi.pattern.deploy
DOC_PKGS += uk.ac.lancs.fastcgi.form
DOC_PKGS += uk.ac.lancs.io
DOC_PKGS += uk.ac.lancs.io.infpipe
DOC_PKGS += uk.ac.lancs.mime
DOC_PKGS += uk.ac.lancs.mime.body
DOC_PKGS += uk.ac.lancs.http
DOC_PKGS += uk.ac.lancs.http.cache
DOC_PKGS += uk.ac.lancs.http.encoding
DOC_PKGS += uk.ac.lancs.http.field
DOC_PKGS += uk.ac.lancs.cgi
DOC_PKGS += uk.ac.lancs.cgi.path
DOC_PKGS += uk.ac.lancs.cgi.path.inst
DOC_PKGS += uk.ac.lancs.fastcgi.app
DOC_PKGS += uk.ac.lancs.fastcgi.engine
DOC_PKGS += uk.ac.lancs.fastcgi.engine.std
DOC_PKGS += uk.ac.lancs.fastcgi.engine.std.threading
DOC_PKGS += uk.ac.lancs.fastcgi.engine.std.threading.soft
DOC_PKGS += uk.ac.lancs.fastcgi.proto
DOC_PKGS += uk.ac.lancs.fastcgi.env
DOC_PKGS += uk.ac.lancs.fastcgi.proto.serial
DOC_PKGS += uk.ac.lancs.fastcgi.transport
DOC_PKGS += uk.ac.lancs.fastcgi.transport.inet
DOC_PKGS += uk.ac.lancs.fastcgi.transport.iis
DOC_PKGS += uk.ac.lancs.fastcgi.transport.unix
DOC_PKGS += uk.ac.lancs.fastcgi.transport.inherit

MYCMPCP=$(CMP) -s '$1' '$2' || $(CP) '$1' '$2'
.PHONY: prepare-version
mktmp:
	@$(MKDIR) tmp/
prepare-version: mktmp
	$(file >tmp/BUILD,$(BUILD))
	$(file >tmp/VERSION,$(VERSION))
BUILD: prepare-version
	@$(call MYCMPCP,tmp/BUILD,$@)
VERSION: prepare-version
	@$(call MYCMPCP,tmp/VERSION,$@)

all:: VERSION BUILD installed-jars
installed-jars:: $(SELECTED_JARS:%=out/%.jar)
installed-jars:: $(SELECTED_JARS:%=out/%-src.zip)

define JARVERSION
version_$1=$$(VERSION)

endef


$(foreach j,$(jars),$(eval $(call JARVERSION,$j)))

install-jar-%::
	@$(call JARDEPS_INSTALL,$(PREFIX)/share/java,$*,$(version_$*))

install-jars:: $(SELECTED_JARS:%=install-jar-%)

install:: install-jars

ifneq ($(filter true t y yes on 1,$(call lc,$(ENABLE_C))),)
hidden_binaries.c += bindwrap
hidden_binaries.c += testwrap
scripts += fastcgi4j
include binodeps.mk
all:: installed-binaries
install:: install-scripts install-hidden-binaries
endif

tidy::
	@$(PRINTF) 'Deleting trash\n'
	@$(FIND) . -name "*~" -delete

clean:: tidy

distclean:: blank
	$(RM) VERSION BUILD

test_suite += uk.ac.lancs.cgi.TestFormSubmission
test_suite += uk.ac.lancs.cgi.path.TestPathConfig
test_suite += uk.ac.lancs.http.cache.TestCacheControl
test_suite += uk.ac.lancs.io.infpipe.TestCachePiper

jtests: $(jars:%=$(JARDEPS_OUTDIR)/%.jar)
	@for class in $(test_suite) ; do \
	  $(PRINTF) 'Testing %s\n' "$$class"; \
	  $(JAVA) -ea -cp $(subst $(jardeps_space),:,$(jars:%=$(JARDEPS_OUTDIR)/%.jar):$(CLASSPATH)) \
	  junit.textui.TestRunner $${class} ; \
	done



# Set this to the comma-separated list of years that should appear in
# the licence.  Do not use characters other than [-0-9,] - no spaces.
YEARS=2022,2023,2026

update-licence:
	$(FIND) . -name ".git" -prune -or -type f -print0 | $(XARGS) -0 \
	$(SED) -i 's/Copyright (c)\s[-0-9,]\+\sLancaster University/Copyright (c) $(YEARS), Lancaster University/g'
