package com.stackrivet.generator.generation;

import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Default {@link GenerationOutput}: writes generated files under a configured
 * root directory ({@code stackrivet.generator.output-root}, default
 * {@code generated-output} relative to the working dir). Paths are resolved
 * inside the root; traversal outside it is rejected (safe write-out).
 */
@Component
public class FileSystemGenerationOutput implements GenerationOutput {

    private final Path root;

    public FileSystemGenerationOutput(
            @Value("${stackrivet.generator.output-root:generated-output}") String outputRoot) {
        this.root = Path.of(outputRoot).toAbsolutePath().normalize();
    }

    @Override
    public Optional<String> currentHash(String relPath) {
        Path target = resolve(relPath);
        if (!Files.isRegularFile(target)) return Optional.empty();
        try {
            return Optional.of(Sha256.of(Files.readString(target, StandardCharsets.UTF_8)));
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.GENERATOR_OUTPUT_READ_FAILED_500, relPath, e.getMessage());
        }
    }

    @Override
    public void write(String relPath, String content) {
        Path target = resolve(relPath);
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(target, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.GENERATOR_OUTPUT_WRITE_FAILED_500, relPath, e.getMessage());
        }
    }

    private Path resolve(String relPath) {
        Path target = root.resolve(relPath).normalize();
        if (!target.startsWith(root)) {
            throw new BusinessException(ErrorCode.GENERATOR_OUTPUT_PATH_INVALID_400, relPath);
        }
        return target;
    }
}
