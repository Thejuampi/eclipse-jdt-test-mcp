package com.jdttest.engine.compile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import com.jdttest.engine.project.ProjectModel;

/**
 * Expands a set of changed source files to also include the project sources that
 * (transitively) reference them. Editing one type then recompiles the code that
 * depends on it, so an incompatible API break shows up at compile time instead of
 * as a confusing failure — or a false green from stale bytecode — at run_test time.
 *
 * <p>Detection is a whole-word scan for the changed types' simple names across
 * project sources, iterated to a fixed point. It is deliberately imprecise on the
 * SAFE side: an extra recompile is cheap and always correct, because this scan
 * only decides <em>which</em> files to compile — ECJ, not the scan, produces the
 * bytecode. A same-package reference is still caught (the simple name must appear
 * to be used); the known blind spot is wildcard-imported inherited members. A
 * precise reverse index is a later refinement (it also removes the per-compile
 * full-source read this does).
 */
public final class DependentsTracker {

    // Fixed point is guaranteed (the selected set only grows, bounded by file count);
    // this cap only guards against a pathological project, never normal convergence.
    private static final int MAX_ROUNDS = 20;

    /** The changed files plus every project source that transitively references a changed type. */
    public List<Path> expand(List<Path> changed, ProjectModel project) {
        var selected = new LinkedHashSet<Path>();
        for (var file : changed) {
            selected.add(file.toAbsolutePath().normalize());
        }
        var candidates = projectSources(project);
        candidates.removeAll(selected);

        var frontier = simpleNames(selected);
        for (var round = 0; round < MAX_ROUNDS && !frontier.isEmpty() && !candidates.isEmpty(); round++) {
            var pattern = wordBoundaryPattern(frontier);
            var found = new ArrayList<Path>();
            for (var candidate : candidates) {
                if (pattern.matcher(readText(candidate)).find()) {
                    found.add(candidate);
                }
            }
            if (found.isEmpty()) {
                break;
            }
            candidates.removeAll(found);
            selected.addAll(found);
            frontier = simpleNames(found); // pulled-in types can have their own dependents (transitive)
        }
        return List.copyOf(selected);
    }

    private static Set<Path> projectSources(ProjectModel project) {
        var sources = new LinkedHashSet<Path>();
        collectInto(sources, project.mainSourceRoot());
        collectInto(sources, project.testSourceRoot());
        return sources;
    }

    private static void collectInto(Set<Path> sink, Path root) {
        if (!Files.isDirectory(root)) {
            return;
        }
        try (var walk = Files.walk(root)) {
            walk.filter(path -> path.toString().endsWith(".java"))
                    .forEach(path -> sink.add(path.toAbsolutePath().normalize()));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to list sources under " + root, e);
        }
    }

    /** Each file's public top-level type name: the file name without {@code .java}. */
    private static Set<String> simpleNames(Collection<Path> files) {
        var names = new LinkedHashSet<String>();
        for (var file : files) {
            var fileName = file.getFileName().toString();
            if (fileName.endsWith(".java")) {
                names.add(fileName.substring(0, fileName.length() - ".java".length()));
            }
        }
        return names;
    }

    private static Pattern wordBoundaryPattern(Set<String> names) {
        var alternation = new StringBuilder();
        for (var name : names) {
            if (alternation.length() > 0) {
                alternation.append('|');
            }
            alternation.append(Pattern.quote(name));
        }
        return Pattern.compile("\\b(?:" + alternation + ")\\b");
    }

    private static String readText(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return ""; // unreadable -> treat as referencing nothing
        }
    }
}
