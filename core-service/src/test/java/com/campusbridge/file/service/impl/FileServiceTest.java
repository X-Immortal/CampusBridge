package com.campusbridge.file.service.impl;

import com.campusbridge.file.mapper.FileMapper;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.dto.view.FileView;
import com.campusbridge.file.entity.StoredFile;
import com.campusbridge.common.error.BusinessException;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionTemplate;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static com.campusbridge.support.TestIds.uid;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FileServiceTest {
    @TempDir
    Path root;
    private FileMapper mapper;
    private FileServiceImpl service;
    private TransactionTemplate transaction;

    @BeforeEach
    void setUp() {
        mapper = mock(FileMapper.class);
        service = new FileServiceImpl(mapper, root.toString());
        service.initialize();
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:file_transactions");
        transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        AtomicLong ids = new AtomicLong();
        when(mapper.insert(any(StoredFile.class))).thenAnswer(invocation -> {
            StoredFile file = invocation.getArgument(0);
            file.setId(uid(ids.incrementAndGet()));
            when(mapper.selectById(file.getId())).thenReturn(file);
            return 1;
        });
    }

    @Test
    void committedImageSurvivesServiceRestartAndReturnsNoDiskPath() throws Exception {
        StoredFile saved = transaction.execute(status -> service.save(uid(1), FilePurpose.POST, image("png")));
        FileServiceImpl restarted = new FileServiceImpl(mapper, root.toString());
        restarted.initialize();
        var response = restarted.read(saved.getId()).toResponse();
        assertEquals("no-store", response.getHeaders().getCacheControl());
        assertEquals("image/png", response.getHeaders().getContentType().toString());
        assertTrue(response.getBody().contentLength() > 0);
        when(mapper.selectByIds(Set.of(saved.getId()))).thenReturn(List.of(saved));
        StoredFile loaded = restarted.metadataByIds(List.of(saved.getId())).get(saved.getId());
        assertEquals("/posts/" + uid(1) + "/images/" + uid(1), FileView.from(loaded, "/posts/" + uid(1)
                + "/images/" + uid(1)).fileUrl());
        assertEquals(1, fileCount());
    }

    @Test
    void savesOnlyTheBaseNameWithoutControlCharacters() throws Exception {
        byte[] png = image("png").getBytes();
        StoredFile saved = transaction.execute(status -> service.save(uid(1), FilePurpose.POST,
                new MockMultipartFile("files", "C:\\private/../photos\\a\r\nb.png", "image/png", png)));
        assertEquals("ab.png", saved.getFileName());
    }

    @Test
    void decodesActualWebpContent() throws Exception {
        byte[] bytes;
        try (var input = getClass().getResourceAsStream("/files/pixel.webp")) {
            bytes = input.readAllBytes();
        }
        StoredFile saved = transaction.execute(status -> service.save(uid(1), FilePurpose.POST,
                new MockMultipartFile("files", "pixel.webp", "image/webp", bytes)));
        assertEquals("image/webp", saved.getContentType());
        assertEquals(38, saved.getSize());
        assertEquals(1, fileCount());
    }

    @Test
    void outerRollbackRemovesAllNewFiles() {
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            service.save(uid(1), FilePurpose.POST, image("png"));
            service.save(uid(1), FilePurpose.POST, image("jpeg"));
            throw new IllegalStateException("business write failed");
        }));
        assertEquals(0, fileCount());
    }

    @Test
    void laterInvalidImageRollsBackPreviousImage() {
        assertThrows(BusinessException.class, () -> transaction.executeWithoutResult(status -> {
            service.save(uid(1), FilePurpose.POST, image("png"));
            service.save(uid(1), FilePurpose.POST,
                    new MockMultipartFile("files", "fake.webp", "image/webp", new byte[]{1, 2, 3}));
        }));
        assertEquals(0, fileCount());
    }

    @Test
    void metadataInsertFailureRemovesFile() {
        when(mapper.insert(any(StoredFile.class))).thenReturn(0);
        assertThrows(BusinessException.class, () -> transaction.executeWithoutResult(status ->
                service.save(uid(1), FilePurpose.AVATAR, image("png"))));
        assertEquals(0, fileCount());
    }

    @Test
    void rejectsMimeMismatchAndOversizedFiles() throws Exception {
        byte[] png = image("png").getBytes();
        assertThrows(BusinessException.class, () -> transaction.executeWithoutResult(status ->
                service.save(uid(1), FilePurpose.POST,
                        new MockMultipartFile("files", "photo.jpg", "image/jpeg", png))));
        assertThrows(BusinessException.class, () -> transaction.executeWithoutResult(status ->
                service.save(uid(1), FilePurpose.POST,
                        new MockMultipartFile("files", "big.png", "image/png", new byte[5 * 1024 * 1024 + 1]))));
        assertEquals(0, fileCount());
    }

    @Test
    void blocksStoredPathTraversal() {
        StoredFile file = new StoredFile();
        file.setId(uid(8));
        file.setRelativePath("../outside.png");
        when(mapper.selectById(uid(8))).thenReturn(file);
        assertThrows(BusinessException.class, () -> service.read(uid(8)));
    }

    @Test
    void requiresBusinessTransaction() {
        assertThrows(IllegalStateException.class, () -> service.save(uid(1), FilePurpose.POST, image("png")));
        assertEquals(0, fileCount());
    }

    private long fileCount() {
        try (var paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile).count();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private MockMultipartFile image(String format) {
        try {
            var bytes = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), format, bytes);
            return new MockMultipartFile("files", "../../photo." + format, "image/" + format, bytes.toByteArray());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
