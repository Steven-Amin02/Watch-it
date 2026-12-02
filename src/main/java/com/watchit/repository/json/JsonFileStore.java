package com.watchit.repository.json;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.watchit.exception.StorageException;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Thread-safe JSON file store supporting pretty-printed Java Time serialization and atomic writes.
 */
public final class JsonFileStore<T> {
    private static final ObjectMapper OBJECT_MAPPER = createObjectMapper();

    private final Path filePath;
    private final JavaType listType;
    private final Object lock = new Object();

    public JsonFileStore(Path filePath, Class<T> elementType) {
        this.filePath = filePath;
        this.listType = OBJECT_MAPPER.getTypeFactory().constructCollectionType(List.class, elementType);
    }

    public static ObjectMapper createObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
        mapper.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        return mapper;
    }

    public List<T> readAll() {
        synchronized (lock) {
            if (!Files.exists(filePath)) {
                return new ArrayList<>();
            }
            try {
                if (Files.size(filePath) == 0) {
                    return new ArrayList<>();
                }
                List<T> items = OBJECT_MAPPER.readValue(filePath.toFile(), listType);
                return items == null ? new ArrayList<>() : new ArrayList<>(items);
            } catch (IOException e) {
                throw new StorageException("Failed to read data from " + filePath, e);
            }
        }
    }

    public void writeAll(List<T> items) {
        synchronized (lock) {
            try {
                Path parent = filePath.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Path tempFile = filePath.resolveSibling(filePath.getFileName() + ".tmp");
                OBJECT_MAPPER.writeValue(tempFile.toFile(), items);
                try {
                    Files.move(tempFile, filePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ex) {
                    Files.move(tempFile, filePath, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                throw new StorageException("Failed to write data to " + filePath, e);
            }
        }
    }

    public Path getFilePath() {
        return filePath;
    }
}
