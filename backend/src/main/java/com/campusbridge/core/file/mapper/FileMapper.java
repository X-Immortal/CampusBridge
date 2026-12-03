package com.campusbridge.core.file.mapper;

import com.campusbridge.core.file.entity.StoredFile;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
@Mapper
public interface FileMapper extends BaseMapper<StoredFile> {
}
