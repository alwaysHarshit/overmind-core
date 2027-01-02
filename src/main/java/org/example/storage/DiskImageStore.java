package org.example.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class DiskImageStore implements ImageStore{

    private static final Logger log = LoggerFactory.getLogger(DiskImageStore.class);
    private static final int MAX_FILES = 200;


    private final Path dir;

    public DiskImageStore(Path dir) {
        this.dir = dir.toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.dir);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create image dir: " + this.dir, e);
        }
    }

    @Override
    public String saveBase64Jpeg(String phoneId, String prefix, String base64) {
        var filename = "%s_%s_%d.jpg".formatted(phoneId, prefix, Instant.now().toEpochMilli());
        var target = dir.resolve(filename);
        try {
            Files.write(target, Base64.getDecoder().decode(base64));
            pruneOldFiles();
            log.debug("Saved image [file={}]", filename);
            return filename;
        } catch (IOException e) {
            throw new RuntimeException("Failed to save image " + filename, e);
        }
    }

    @Override
    public List<String> listRecent(int limit) {
        try (var stream = Files.list(dir)) {
            return stream
                    .filter(p -> p.toString().endsWith(".jpg"))
                    .sorted(Comparator.comparing(Path::getFileName).reversed())
                    .limit(limit)
                    .map(p -> p.getFileName().toString())
                    .toList();
        } catch (IOException e) {
            throw new RuntimeException("Failed to list images", e);
        }
    }

    @Override
    public Optional<Path> resolve(String filename) {
        var candidate = dir.resolve(filename).normalize();
        if (!candidate.startsWith(dir) || !Files.isRegularFile(candidate)) {
            return Optional.empty();
        }
        return Optional.of(candidate);
    }

    private void pruneOldFiles() {
        try (var stream = Files.list(dir)) {
            var old = stream
                    .filter(p -> p.toString().endsWith(".jpg"))
                    .sorted(Comparator.comparing(Path::getFileName).reversed())
                    .skip(MAX_FILES)
                    .toList();
            int deleted = 0;
            for (var p : old) {
                if (Files.deleteIfExists(p)) {
                    deleted++;
                }
            }
            if (deleted > 0) {
                log.info("Pruned old images [count={}]", deleted);
            }
        } catch (IOException e) {
            log.warn("Failed pruning images", e);
        }
    }
}
