package com.campusbridge.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import java.time.LocalDateTime;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

@Component
public class TimeFieldFillHandler implements MetaObjectHandler {
    @Override
    public void insertFill(MetaObject entity) {
        LocalDateTime now = LocalDateTime.now();
        strictInsertFill(entity, "createdAt", LocalDateTime.class, now);
        strictInsertFill(entity, "updatedAt", LocalDateTime.class, now);
    }

    @Override
    public void updateFill(MetaObject entity) {
        if (findTableInfo(entity).getFieldList().stream()
                .anyMatch(field -> field.isWithUpdateFill() && "updatedAt".equals(field.getProperty()))) {
            setFieldValByName("updatedAt", LocalDateTime.now(), entity);
        }
    }
}
