package io.github.azenenen.burpath.config;

/** A mistake in a configuration file. The path is empty if it concerns the whole file. */
public record Problem(String file, String path, String message) {

    @Override
    public String toString() {
        return file + (path.isEmpty() ? "" : " > " + path) + ": " + message;
    }
}
