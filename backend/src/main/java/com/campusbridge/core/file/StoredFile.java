package com.campusbridge.core.file;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("files")
public class StoredFile {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long uploaderId;
    private FilePurpose purpose;
    private String relativePath;
    private String fileName;
    private String contentType;
    private Long size;
    private LocalDateTime createdAt;
}
