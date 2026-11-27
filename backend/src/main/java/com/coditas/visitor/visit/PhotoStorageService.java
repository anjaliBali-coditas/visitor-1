package com.coditas.visitor.visit;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import com.coditas.visitor.common.ApiException;
import com.coditas.visitor.config.AppProperties;

/** Saves candidate photos on disk (uploads/photos/yyyy/MM/...). Only the relative path is stored in the database. */
@Service
public class PhotoStorageService {

    private static final Logger log = LoggerFactory.getLogger(PhotoStorageService.class);
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", ".jpg", "image/png", ".png", "image/webp", ".webp");

    private final Path root;

    public PhotoStorageService(AppProperties props) {
        this.root = Paths.get(props.storage().photoDir()).toAbsolutePath().normalize();
    }

    /** Stores the photo and returns its path relative to the photo directory. Deleted again if the transaction rolls back. */
    public String store(MultipartFile photo, String interviewCode) {
        if (photo == null || photo.isEmpty()) {
            throw ApiException.badRequest("Candidate photo is required");
        }
        String ext = EXTENSIONS.get(photo.getContentType());
        if (ext == null) {
            throw ApiException.badRequest("Photo must be a JPEG, PNG or WEBP image");
        }
        LocalDate today = LocalDate.now();
        Path dir = root.resolve(String.valueOf(today.getYear())).resolve("%02d".formatted(today.getMonthValue()));
        Path target = dir.resolve(interviewCode.replaceAll("[^A-Za-z0-9-]", "") + "-" + System.currentTimeMillis() + ext);
        try (InputStream in = photo.getInputStream()) {
            Files.createDirectories(dir);
            Files.copy(in, target);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save photo", e);
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        deleteQuietly(target);
                    }
                }
            });
        }
        return root.relativize(target).toString().replace('\\', '/');
    }

    public Path resolve(String relativePath) {
        Path p = root.resolve(relativePath).normalize();
        if (!p.startsWith(root)) {
            throw ApiException.badRequest("Invalid photo path");
        }
        return p;
    }

    public static String contentType(String relativePath) {
        String lower = relativePath.toLowerCase();
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".webp")) return "image/webp";
        return "image/jpeg";
    }

    private static void deleteQuietly(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException e) {
            log.warn("Could not delete orphan photo {}", p);
        }
    }
}
