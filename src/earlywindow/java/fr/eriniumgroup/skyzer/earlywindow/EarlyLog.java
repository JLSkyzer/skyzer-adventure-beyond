package fr.eriniumgroup.skyzer.earlywindow;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalTime;

/** Journal propre ({@code logs/skyzer-earlywindow.log}, cinq conservés). Ne lève jamais. */
final class EarlyLog {

    private static final int KEPT = 5;

    private Path file;

    synchronized void open(Path gameDir) {
        try {
            Path dir = gameDir.resolve("logs");
            Files.createDirectories(dir);
            Path target = dir.resolve("skyzer-earlywindow.log");
            for (int i = KEPT - 1; i >= 0; i--) {
                Path from = i == 0 ? target : dir.resolve("skyzer-earlywindow.log." + i);
                if (Files.exists(from)) {
                    Files.move(from, dir.resolve("skyzer-earlywindow.log." + (i + 1)), StandardCopyOption.REPLACE_EXISTING);
                }
            }
            file = target;
        } catch (IOException | RuntimeException e) {
            file = null;
        }
    }

    synchronized void write(String message) {
        if (file == null) {
            return;
        }
        try {
            Files.writeString(file, "[" + LocalTime.now() + "] " + message + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException | RuntimeException e) {
            file = null;
        }
    }
}
