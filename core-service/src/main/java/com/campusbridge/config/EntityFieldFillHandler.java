package com.campusbridge.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.github.f4b6a3.uuid.UuidCreator;
import java.time.LocalDateTime;
import java.util.UUID;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

@Component
public class EntityFieldFillHandler implements MetaObjectHandler {
    @Override
    public void insertFill(MetaObject entity) {
        if (entity.hasSetter("id") && entity.getSetterType("id") == UUID.class && entity.getValue("id") == null) {
            entity.setValue("id", UuidCreator.getTimeOrderedEpoch());
        }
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
