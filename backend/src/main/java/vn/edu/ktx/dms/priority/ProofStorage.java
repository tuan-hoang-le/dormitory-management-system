package vn.edu.ktx.dms.priority;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.ktx.dms.common.BusinessException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;

@Component
public class ProofStorage {

    public static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final int MAX_NAME = 150;

    public record StoredProof(String storedName, String fileName, String contentType, long size) {
    }

    private enum Kind {
        JPG("image/jpeg"), PNG("image/png"), WEBP("image/webp"), PDF("application/pdf");

        private final String contentType;

        Kind(String contentType) {
            this.contentType = contentType;
        }

        private String extension() {
            return "." + name().toLowerCase(Locale.ROOT);
        }
    }

    private final Path directory;

    public ProofStorage(@Value("${app.upload-dir}") String uploadDir) {
        this.directory = Path.of(uploadDir, "priority").toAbsolutePath().normalize();
    }

    public StoredProof save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BusinessException.badRequest("Vui lòng đính kèm ảnh hoặc file PDF minh chứng");
        }
        if (file.getSize() > MAX_BYTES) throw BusinessException.badRequest("File minh chứng tối đa 5 MB");
        try {
            byte[] content = file.getBytes();
            Kind kind = detect(content);
            if (kind == null) throw BusinessException.badRequest("Chỉ nhận ảnh JPG, PNG, WEBP hoặc file PDF");
            String storedName = UUID.randomUUID() + kind.extension();
            Files.createDirectories(directory);
            Path target = directory.resolve(storedName);
            deleteWhen(TransactionSynchronization.STATUS_ROLLED_BACK, target);
            Files.write(target, content);
            return new StoredProof(storedName, displayName(file.getOriginalFilename(), kind), kind.contentType, content.length);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Resource load(String storedName) {
        Path path = directory.resolve(storedName);
        if (!Files.isRegularFile(path)) throw BusinessException.notFound("File minh chứng không còn trên máy chủ");
        return new FileSystemResource(path);
    }

    public void deleteAfterCommit(String storedName) {
        deleteWhen(TransactionSynchronization.STATUS_COMMITTED, directory.resolve(storedName));
    }

    private static void deleteWhen(int expected, Path path) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != expected) return;
                try {
                    Files.deleteIfExists(path);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        });
    }

    private static Kind detect(byte[] b) {
        if (startsWith(b, 0, 0xFF, 0xD8, 0xFF)) return Kind.JPG;
        if (startsWith(b, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) return Kind.PNG;
        if (startsWith(b, 0, 'R', 'I', 'F', 'F') && startsWith(b, 8, 'W', 'E', 'B', 'P')) return Kind.WEBP;
        String head = new String(Arrays.copyOf(b, Math.min(b.length, 1024)), StandardCharsets.ISO_8859_1);
        return head.contains("%PDF-") ? Kind.PDF : null;
    }

    private static boolean startsWith(byte[] b, int offset, int... expected) {
        if (b.length < offset + expected.length) return false;
        for (int i = 0; i < expected.length; i++) {
            if ((b[offset + i] & 0xFF) != expected[i]) return false;
        }
        return true;
    }

    private static String displayName(String original, Kind kind) {
        String name = original == null ? "" : original.replaceAll("^.*[/\\\\]", "").replaceAll("\\p{Cntrl}", "").trim();
        int dot = name.lastIndexOf('.');
        if (dot >= 0) name = name.substring(0, dot);
        if (name.isBlank()) name = "minh-chung";
        int max = MAX_NAME - kind.extension().length();
        return (name.length() > max ? name.substring(0, max) : name) + kind.extension();
    }
}
