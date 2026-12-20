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

package uk.ac.lancs.fastcgi.pattern.proc;

import java.lang.annotation.Annotation;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.annotation.processing.Completion;
import javax.annotation.processing.Messager;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.Processor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.ExecutableType;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import uk.ac.lancs.fastcgi.pattern.deploy.ForMethod;
import uk.ac.lancs.fastcgi.pattern.deploy.ForMethods;
import uk.ac.lancs.fastcgi.pattern.deploy.ForPath;
import uk.ac.lancs.fastcgi.pattern.deploy.Priority;
import uk.ac.lancs.scc.jardeps.Service;

/**
 *
 * @author simpsons
 */
@Service(Processor.class)
public class PatternChecker implements Processor {
    private final Set<Class<? extends Annotation>> TYPES =
        Set.copyOf(Arrays.asList(ForMethod.class, ForMethods.class,
                                 Priority.class, ForPath.class));

    private static final String DEFAULT_PATTERN_ESCAPED;

    static {
        DEFAULT_PATTERN_ESCAPED =
            ForPath.DEFAULT_PATTERN.chars().flatMap(cp -> switch (cp) {
            case '\\' -> "\\\\".chars();
            case '\n' -> "\\n".chars();
            case '\r' -> "\\r".chars();
            case '"' -> "\\\"".chars();
            default -> IntStream.of(cp);
            }).collect(StringBuilder::new, StringBuilder::appendCodePoint,
                       StringBuilder::append)
                .toString();
    }

    private final Set<String> TYPE_NAMES =
        TYPES.stream().map(c -> c.getName()).collect(Collectors.toSet());

    private ProcessingEnvironment env;

    private Messager messager;

    private Types types;

    private Elements elements;

    private Set<TypeMirror> unchecked;

    private ExecutableType targetSignature;

    @Override
    public void init(ProcessingEnvironment processingEnv) {
        this.env = processingEnv;
        this.messager = this.env.getMessager();
        this.types = this.env.getTypeUtils();
        this.elements = this.env.getElementUtils();
        unchecked = Stream
            .concat(elements.getAllTypeElements("java.lang.Error").stream()
                .map(e -> e.asType()),
                    elements.getAllTypeElements("java.lang.RuntimeException")
                        .stream().map(e -> e.asType()))
            .collect(Collectors.toSet());
        targetSignature = getTargetSignature();
    }

    private ExecutableType getTargetSignature() {
        final String typeName = "uk.ac.lancs.fastcgi.pattern.PatternHandler";
        final TypeElement sigTypeElem = elements.getTypeElement(typeName);
        if (sigTypeElem == null) {
            // out.printf("no signature interface type %s%n", typeName);
            return null;
        }
        if (!elements.isFunctionalInterface(sigTypeElem)) {
            // out.printf("not functional: %s%n", sigTypeElem);
            return null;
        }
        List<? extends Element> sigTypeElemEncl =
            sigTypeElem.getEnclosedElements().stream()
                .filter(e -> e.getModifiers().contains(Modifier.ABSTRACT))
                .filter(e -> e.getKind() == ElementKind.METHOD)
                .collect(Collectors.toList());
        if (sigTypeElemEncl.size() != 1) {
            // out.printf("abstract methods: %d%n",
            // sigTypeElemEncl.size());
            return null;
        }
        ExecutableElement sigMeth = (ExecutableElement) sigTypeElemEncl.get(0);
        return (ExecutableType) sigMeth.asType();
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations,
                           RoundEnvironment roundEnv) {
        // out.printf("annotations: %s%n", annotations);
        var elems = roundEnv.getElementsAnnotatedWithAny(TYPES);
        // out.printf("elem count: %d%n", elems.size());
        for (Element elem : elems) {
            // out.printf("elem: %s%n", elem);
            if (!(elem instanceof ExecutableElement)) {
                /* The element is not executable. This should not
                 * happen, because the annotation only applies to
                 * methods anyway. */
                // messager.printError("not executable", elem);
                continue;
            }
            ExecutableElement exec = (ExecutableElement) elem;

            /* Check the regular expression syntax. */
            ForPath fp = exec.getAnnotation(ForPath.class);
            if (fp == null) {
                messager.printNote("Default pattern is \""
                    + DEFAULT_PATTERN_ESCAPED + "\"", exec);
            } else {
                try {
                    Pattern.compile(fp.value());
                } catch (PatternSyntaxException ex) {
                    /* TODO: Get the element of the annotation itself,
                     * and report the error there. */
                    messager.printError(ex.getMessage(), exec);
                }
            }

            ExecutableType sigType = targetSignature;
            if (sigType != null) {
                ExecutableType gotType = (ExecutableType) exec.asType();
                if (!types.isAssignable(gotType.getReturnType(),
                                        sigType.getReturnType())) {
                    messager.printError("Return type not assignable to "
                        + sigType.getReturnType(), exec);
                }

                var gotParams = gotType.getParameterTypes();
                var sigParams = sigType.getParameterTypes();
                if (gotParams.size() != sigParams.size()) {
                    messager.printError("Expected " + sigParams.size()
                        + " parameters", exec);
                } else {
                    for (int i = 0; i < gotParams.size(); i++) {
                        var gotParam = gotParams.get(i);
                        var sigParam = sigParams.get(i);
                        if (!types.isAssignable(sigParam, gotParam))
                            messager.printError("Argument " + i
                                + " not assignable from " + sigParam, exec);
                    }
                }

                var gotThrs = gotType.getThrownTypes();
                var sigThrs = sigType.getThrownTypes();
                next_exception: for (TypeMirror gotThr : gotThrs) {
                    /* Skip over unchecked exceptions. */
                    for (var allowed : unchecked)
                        if (types.isAssignable(gotThr, allowed))
                            continue next_exception;
                    for (var allowed : sigThrs)
                        if (types.isAssignable(gotThr, allowed))
                            continue next_exception;
                    messager.printError("Exception forbidden: " + gotThr, exec);
                }
            }
        }
        return true;
    }

    @Override
    public Set<String> getSupportedOptions() {
        return Collections.emptySet();
    }

    @Override
    public Set<String> getSupportedAnnotationTypes() {
        return TYPE_NAMES;
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.RELEASE_17;
    }

    @Override
    public Iterable<? extends Completion>
        getCompletions(Element element, AnnotationMirror annotation,
                       ExecutableElement member, String userText) {
        return Collections.emptySet();
    }
}
