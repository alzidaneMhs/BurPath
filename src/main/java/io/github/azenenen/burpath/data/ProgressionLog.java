package io.github.azenenen.burpath.data;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Writes changes of players to a readable file per month. Only the storage thread may use it. */
final class ProgressionLog {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy-MM");

    private final Path folder;

    ProgressionLog(Path folder) {
        this.folder = folder;
    }

    void write(PlayerData data, Change change) throws IOException {
        LocalDateTime now = LocalDateTime.now();
        String line = TIME.format(now) + " " + change.kind().id() + " player=" + data.id()
                + " path=" + (data.hasPath() ? data.path() : "-") + " tier=" + data.tier() + " xp="
                + data.points() + " by=" + change.actor();
        Files.createDirectories(folder);
        Files.write(folder.resolve("progression-" + MONTH.format(now) + ".log"), List.of(line),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }
}
