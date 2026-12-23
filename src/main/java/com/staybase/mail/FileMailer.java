package com.staybase.mail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** For development: writes each email to a text file, so no mail server is needed. */
class FileMailer implements Mailer {

    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSSSSS");

    private final Path directory;

    FileMailer(Path directory) {
        this.directory = directory;
    }

    @Override
    public void send(String to, String subject, String text) {
        try {
            Files.createDirectories(directory);
            Path file = directory.resolve(LocalDateTime.now().format(NAME) + ".txt");
            Files.writeString(file, "To: " + to + "\nSubject: " + subject + "\n\n" + text + "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
