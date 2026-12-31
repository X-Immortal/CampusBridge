package com.campusbridge.config;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.common.web.ErrorResponse;
import com.campusbridge.common.web.ResponseMeta;
import com.campusbridge.common.web.UnreadCountView;
import com.campusbridge.common.web.ValidationError;
import com.campusbridge.notification.event.ReadAllNotificationsEvent;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.introspect.BeanPropertyDefinition;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.media.Schema;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import org.springdoc.core.customizers.JavaNullablePropertyCustomizer;
import org.springdoc.core.providers.ObjectMapperProvider;

/** Springdoc 解析可空类型，Jackson 的序列化规则决定响应中哪些字段必然出现。 */
final class JsonResponseModelConverter extends JavaNullablePropertyCustomizer {
    private static final Set<Class<?>> SHARED_RESPONSES = Set.of(ApiResponse.class, PagedResult.class,
            ErrorResponse.class, ResponseMeta.class, ValidationError.class, UnreadCountView.class,
            ReadAllNotificationsEvent.class);

    private final ObjectMapper json;

    JsonResponseModelConverter(ObjectMapperProvider provider, ObjectMapper json) {
        super(provider);
        this.json = json;
    }

    @Override
    public Schema<?> resolve(AnnotatedType type, ModelConverterContext context, Iterator<ModelConverter> chain) {
        var resolved = super.resolve(type, context, chain);
        var javaType = json.constructType(type.getType());
        var model = javaType.getRawClass();
        if (resolved == null || !isResponse(model)) {
            return resolved;
        }
        Schema<?> schema = resolved.get$ref() == null ? resolved : context.getDefinedModels()
                .get(resolved.get$ref().substring(Components.COMPONENTS_SCHEMAS_REF.length()));
        if (schema == null || schema.getProperties() == null) {
            return resolved;
        }
        var required = new ArrayList<String>();
        collectRequired(javaType, required);
        required.retainAll(schema.getProperties().keySet());
        schema.setRequired(required);
        if (model == ApiResponse.class && javaType.containedTypeOrUnknown(0).hasRawClass(Void.class)) {
            var data = new Schema<>();
            data.addType("null");
            schema.getProperties().put("data", data);
        }
        return resolved;
    }

    private static boolean isResponse(Class<?> type) {
        return type.getPackageName().endsWith(".dto.view") || SHARED_RESPONSES.contains(type);
    }

    @Override
    protected Set<String> findNullableProperties(JavaType type) {
        var nullable = super.findNullableProperties(type);
        if (!nullable.isEmpty() && isResponse(type.getRawClass())) {
            var bean = json.getSerializationConfig().introspect(type);
            for (var field : bean.findProperties()) {
                if (nullable.contains(field.getName()) && omitsNull(bean, field)) {
                    nullable.remove(field.getName());
                }
            }
        }
        return nullable;
    }

    private void collectRequired(JavaType type, List<String> required) {
        var bean = json.getSerializationConfig().introspect(type);
        var nullable = super.findNullableProperties(type);
        for (var field : bean.findProperties()) {
            if (!field.couldSerialize()) {
                continue;
            }
            boolean mayBeNull = nullable.contains(field.getName());
            var unwrapped = field.getPrimaryMember().getAnnotation(JsonUnwrapped.class);
            if (unwrapped != null && unwrapped.enabled()) {
                // 可空的展开对象缺失时，其全部子字段随之省略。
                if (!mayBeNull) {
                    collectRequired(field.getPrimaryType(), required);
                }
            } else if (!mayBeNull || !omitsNull(bean, field)) {
                required.add(field.getName());
            }
        }
    }

    private boolean omitsNull(BeanDescription bean, BeanPropertyDefinition field) {
        var defaults = json.getSerializationConfig().getDefaultPropertyInclusion(bean.getBeanClass());
        var inclusion = bean.findPropertyInclusion(defaults).withOverrides(field.findInclusion());
        return inclusion.getValueInclusion() == JsonInclude.Include.NON_NULL;
    }
}
