package com.campusbridge.core.file.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.core.file.entity.StoredFile;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FileMapper extends BaseMapper<StoredFile> {
    List<Long> expiredOrphans(long after);

    @Select("SELECT relative_path FROM files WHERE id=#{id} FOR UPDATE")
    String lockPath(long id);

    int deleteUnreferenced(long id);

    default long countPath(String path) {
        return selectCount(Wrappers.<StoredFile>lambdaQuery().eq(StoredFile::getRelativePath, path));
    }
}
