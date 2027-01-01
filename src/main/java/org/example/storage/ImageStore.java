package org.example.storage;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

public interface ImageStore {

    String saveBase64Jpeg(String phoneId, String prefix, String base64);
    List<String> listRecent(int limit);
    Optional<Path> resolve(String filename);
}
