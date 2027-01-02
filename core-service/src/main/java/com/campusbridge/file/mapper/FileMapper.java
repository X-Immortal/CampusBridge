package com.campusbridge.file.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.file.entity.StoredFile;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FileMapper extends BaseMapper<StoredFile> {
    List<UUID> expiredOrphans(UUID after);

    @Select("SELECT relative_path FROM files WHERE id=#{id} FOR UPDATE")
    String lockPath(UUID id);

    int deleteUnreferenced(UUID id);

    default long countPath(String path) {
        return selectCount(Wrappers.<StoredFile>lambdaQuery().eq(StoredFile::getRelativePath, path));
    }
}
