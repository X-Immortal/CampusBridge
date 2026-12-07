package com.campusbridge.core.file.service.impl;

import com.campusbridge.core.file.service.FileService;

import com.campusbridge.core.file.entity.StoredFile;
import com.campusbridge.core.file.dto.view.FileView;
import com.campusbridge.core.file.enums.FilePurpose;
import com.campusbridge.core.file.dto.view.FileContent;
import com.campusbridge.core.file.mapper.FileMapper;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@Slf4j
public class FileServiceImpl implements FileService {
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final long MAX_PIXELS = 25_000_000;
    private static final Map<String, String> FORMATS = Map.of(
            "png", "image/png", "jpeg", "image/jpeg", "webp", "image/webp");
    private final FileMapper mapper;
    private Path root;

    public FileServiceImpl(FileMapper mapper, @Value("${campusbridge.files.root:./runtime/uploads}") String root) {
        this.mapper = mapper;
        this.root = Path.of(root).toAbsolutePath().normalize();
    }

    @PostConstruct
    void initialize() {
        try {
            Files.createDirectories(root);
            root = root.toRealPath();
            if (!Files.isDirectory(root) || !Files.isReadable(root) || !Files.isWritable(root)) {
                throw new IOException("Storage root is not a readable and writable directory");
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot initialize file storage: " + root, e);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    @Override
    public StoredFile save(Long uploaderId, FilePurpose purpose, MultipartFile upload) {
        if (uploaderId == null || purpose == null || upload == null || upload.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "请选择图片");
        }
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("File writes require a business transaction");
        }
        byte[] bytes = readUpload(upload);
        String format = validateImage(bytes, upload.getContentType());
        String relative = purpose.name().toLowerCase(Locale.ROOT) + "/" + LocalDate.now()
                + "/" + UUID.randomUUID() + "." + format;
        Path target = root.resolve(relative);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    deleteNewFile(target);
                }
            }
        });
        try {
            Files.createDirectories(target.getParent());
            if (!target.getParent().toRealPath().startsWith(root)) {
                throw new IOException("File directory is outside storage root");
            }
            Files.write(target, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            StoredFile saved = new StoredFile();
            saved.setUploaderId(uploaderId);
            saved.setPurpose(purpose);
            saved.setRelativePath(relative);
            saved.setFileName(safeFileName(upload.getOriginalFilename(), format));
            saved.setContentType(FORMATS.get(format));
            saved.setSize((long) bytes.length);
            if (mapper.insert(saved) != 1) {
                throw new BusinessException(ErrorCode.FILE_SAVE_FAILED);
            }
            return saved;
        } catch (IOException e) {
            deleteNewFile(target);
            log.error("File save failed: uploaderId={}, path={}", uploaderId, relative, e);
            throw new BusinessException(ErrorCode.FILE_SAVE_FAILED);
        } catch (RuntimeException e) {
            deleteNewFile(target);
            throw e;
        }
    }

    private String safeFileName(String original, String format) {
        String path = original == null ? "" : original.replace('\\', '/');
        String name = path.substring(path.lastIndexOf('/') + 1).replaceFirst("^[A-Za-z]:", "")
                .replaceAll("\\p{Cc}", "").strip();
        if (name.isEmpty() || ".".equals(name) || "..".equals(name)) {
            return "image." + format;
        }
        int length = Math.min(name.codePointCount(0, name.length()), 255);
        return name.substring(0, name.offsetByCodePoints(0, length));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    @Override
    public void lockEvidenceFiles(List<Long> fileIds) {
        for (long id : fileIds.stream().distinct().sorted().toList()) {
            if (mapper.lockPath(id) == null) {
                throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
            }
        }
    }

    @Override
    public FileView view(Long fileId, String businessUrl) {
        StoredFile file = metadata(fileId);
        return FileView.from(file, businessUrl);
    }

    @Override
    public Map<Long, StoredFile> metadataByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        var uniqueIds = Set.copyOf(ids);
        Map<Long, StoredFile> metadata = new HashMap<>();
        for (StoredFile file : mapper.selectByIds(uniqueIds)) {
            metadata.put(file.getId(), file);
        }
        if (metadata.size() != uniqueIds.size()) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }
        return metadata;
    }

    /** Called only after the owning business has authorized access. */
    @Override
    public FileContent read(Long fileId) {
        StoredFile file = metadata(fileId);
        try {
            Path target = root.resolve(file.getRelativePath()).normalize();
            if (!target.startsWith(root) || !target.toRealPath().startsWith(root) || !Files.isRegularFile(target)) {
                throw new IOException("Invalid stored file path");
            }
            return new FileContent(new FileSystemResource(target), file.getContentType(), Files.size(target));
        } catch (IOException e) {
            log.warn("Stored file unavailable: fileId={}", fileId, e);
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }
    }

    private StoredFile metadata(Long id) {
        StoredFile file = id == null ? null : mapper.selectById(id);
        if (file == null) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }
        return file;
    }

    private byte[] readUpload(MultipartFile file) {
        if (file.getSize() > MAX_BYTES) {
            throw new BusinessException(ErrorCode.REQUEST_TOO_LARGE);
        }
        try (InputStream in = file.getInputStream()) {
            byte[] bytes = in.readNBytes(MAX_BYTES + 1);
            if (bytes.length > MAX_BYTES) {
                throw new BusinessException(ErrorCode.REQUEST_TOO_LARGE);
            }
            return bytes;
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.FILE_SAVE_FAILED);
        }
    }

    private String validateImage(byte[] bytes, String declaredType) {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new BusinessException(ErrorCode.UNSUPPORTED_MEDIA_TYPE);
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                String type = FORMATS.get(format);
                if (type == null || !type.equalsIgnoreCase(declaredType)) {
                    throw new BusinessException(ErrorCode.UNSUPPORTED_MEDIA_TYPE);
                }
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new BusinessException(ErrorCode.REQUEST_TOO_LARGE, "图片最多 2500 万像素");
                }
                reader.read(0);
                return format;
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.UNSUPPORTED_MEDIA_TYPE);
        }
    }

    private void deleteNewFile(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.error("Failed to remove uncommitted file: path={}", path, e);
        }
    }
}
