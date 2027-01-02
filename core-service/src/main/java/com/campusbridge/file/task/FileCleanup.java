package com.campusbridge.file.task;

import com.campusbridge.file.event.AvatarReplaced;
import com.campusbridge.file.event.PostImagesRemoved;
import com.campusbridge.file.mapper.FileMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@Slf4j
public class FileCleanup {
    private static final Pattern GENERATED_PATH = Pattern.compile(
            "(avatar|verification|post|completion_proof|dispute_evidence|message)/[0-9]{4}-[0-9]{2}-[0-9]{2}/"
                    + "[a-f0-9-]{36}\\.(png|jpeg|webp)");
    private final FileMapper files;
    private final TransactionTemplate transactions;
    private final Executor executor;
    private final Path root;

    public FileCleanup(FileMapper files, TransactionTemplate transactions,
                       @Qualifier("fileCleanupExecutor") Executor executor,
                       @Value("${campusbridge.files.root:./runtime/uploads}") String root) {
        this.files = files;
        this.transactions = transactions;
        this.executor = executor;
        this.root = Path.of(root).toAbsolutePath().normalize();
    }

    @TransactionalEventListener
    public void avatarReplaced(AvatarReplaced event) {
        scheduleCollection(List.of(event.oldFileId()));
    }

    @TransactionalEventListener
    public void postImagesRemoved(PostImagesRemoved event) {
        scheduleCollection(event.fileIds());
    }

    private void scheduleCollection(List<UUID> ids) {
        try {
            executor.execute(() -> ids.forEach(this::collect));
        } catch (RejectedExecutionException ex) {
            log.warn("文件清理队列已满，文件 {} 将在每日扫描时重试", ids);
        }
    }

    public void collect(UUID id) {
        try {
            String path = transactions.execute(status -> {
                String locked = files.lockPath(id);
                return locked != null && files.deleteUnreferenced(id) == 1 ? locked : null;
            });
            if (path != null) {
                unlink(root.resolve(path));
            }
        } catch (RuntimeException ex) {
            log.warn("清理文件 {} 失败，将在下一轮重试", id, ex);
        }
    }

    @Scheduled(cron = "0 20 3 * * *", zone = "Asia/Shanghai")
    public void sweep() throws IOException {
        UUID cursor = new UUID(0, 0);
        List<UUID> batch;
        do {
            batch = files.expiredOrphans(cursor);
            for (UUID id : batch) {
                collect(id);
                cursor = id;
            }
        } while (batch.size() == 100);

        Instant cutoff = Instant.now().minus(1, ChronoUnit.DAYS);
        try (var entries = Files.walk(root, 3)) {
            for (var it = entries.iterator(); it.hasNext();) {
                Path path = it.next();
                if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                    continue;
                }
                String relative = root.relativize(path).toString().replace('\\', '/');
                if (GENERATED_PATH.matcher(relative).matches()
                        && Files.getLastModifiedTime(path).toInstant().isBefore(cutoff)
                        && files.countPath(relative) == 0) {
                    unlink(path);
                }
            }
        }
    }

    private void unlink(Path path) {
        try {
            if (path.normalize().startsWith(root) && Files.exists(path, LinkOption.NOFOLLOW_LINKS)
                    && path.getParent().toRealPath().startsWith(root.toRealPath())) {
                Files.deleteIfExists(path);
            }
        } catch (IOException ex) {
            log.warn("无法清理文件 {}", path, ex);
        }
    }
}
