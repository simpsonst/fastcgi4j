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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.ListIterator;
import java.util.regex.Pattern;

/**
 * Provides static methods and regular expressions for handling paths.
 *
 * @author simpsons
 */
class Utils {
    /**
     * Matches sequences of at least one forward slash.
     */
    static final Pattern PATH_SEPS = Pattern.compile("/+");

    /**
     * Convert a path prefix to a list of elements. Empty elements are
     * removed. Providing an empty string or {@code null} yields an
     * empty list. Relative components are not permitted.
     * 
     * @param prefix the prefix to decompose
     * 
     * @return an immutable list of path elements
     * 
     * @throws PathElementException if an element is a dot or double dot
     */
    static List<String> decomposePathPrefix(String prefix) {
        if (prefix == null) return Collections.emptyList();
        List<String> result = Arrays.stream(Utils.PATH_SEPS.split(prefix, -1))
            .filter(s -> !s.isEmpty()).toList();
        if (result.contains("."))
            throw new PathElementException(".", "not permitted in prefix");
        if (result.contains(".."))
            throw new PathElementException("..", "not permitted in prefix");
        return result;
    }

    /**
     * Normalize an internal path reference. The path is split into
     * elements by forward slashes. Multiple adjacent slashes are
     * treated as single slashes. A leading slash is assumed, so the
     * result always begins with an empty element. If the last element
     * is a dot or double dot, an empty element is appended. Dot
     * elements are then removed, and each double-dot element and its
     * preceding element will be removed.
     * 
     * @param path the input path reference
     * 
     * @return a modifiable list of path elements
     * 
     * @throws ExternalPathException if a double-dot element does not
     * have a preceding element
     */
    static List<String> decomposeInternalPath(String path) {
        /* Split the path on forward slashes. Treat multiple adjacent
         * slashes as a single slash. Acknowledge both leading and
         * trailing slashes by allowing them to result in empty
         * elements. */
        List<String> elems =
            new ArrayList<>(List.of(PATH_SEPS.split(path, -1)));

        /* Append an empty element when the last element is a dot or
         * double-dot, as these implicitly refer to a directory-like
         * resource. */
        assert !elems.isEmpty();
        switch (elems.get(elems.size() - 1)) {
        case ".", ".." -> elems.add("");
        }

        /* The first element must be an empty string. If the input began
         * with a slash, it's already there; otherwise, insert one. */
        if (!elems.get(0).isEmpty()) elems.add(0, "");

        /* Normalize "." and ".." elements. */
        for (ListIterator<String> iter = elems.listIterator();
             iter.hasNext();) {
            String value = iter.next();
            if (value.equals(".")) {
                iter.remove();
            } else if (value.equals("..")) {
                iter.remove();
                if (!iter.hasPrevious()) throw new ExternalPathException(path);
                iter.previous();
                iter.remove();
            }
        }

        return elems;
    }

    private Utils() {}
}
