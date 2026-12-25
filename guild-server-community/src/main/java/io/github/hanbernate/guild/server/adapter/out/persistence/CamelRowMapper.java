package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import jakarta.persistence.Column;
import org.springframework.beans.BeanUtils;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.JdbcUtils;
import org.springframework.util.ReflectionUtils;

import java.beans.IntrospectionException;
import java.beans.PropertyDescriptor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * ResultSet → POJO mapper for pruned SELECTs.
 *
 * <p>Unlike a fixed row mapper, this walks the result-set metadata and only
 * writes columns that were actually selected. That is what makes
 * {@code select <requested columns>} safe: unselected fields stay null instead
 * of triggering "column not found".</p>
 */
public final class CamelRowMapper<T> implements RowMapper<T> {

    private final Class<T> mappedClass;
    private final Map<String, FieldSetter<T>> byColumn = new HashMap<>();

    public static <T> CamelRowMapper<T> newInstance(Class<T> mappedClass) {
        return new CamelRowMapper<>(mappedClass);
    }

    private CamelRowMapper(Class<T> mappedClass) {
        this.mappedClass = mappedClass;
        for (Field field : mappedClass.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            Column column = field.getAnnotation(Column.class);
            String columnName = column != null && !column.name().isBlank()
                    ? column.name()
                    : camelToSnake(field.getName());
            Method setter = null;
            try {
                setter = new PropertyDescriptor(field.getName(), mappedClass).getWriteMethod();
            } catch (IntrospectionException ignored) {
                // Field-only mapping; the setter is optional.
            }
            field.setAccessible(true);
            byColumn.put(columnName.toLowerCase(Locale.ROOT), new FieldSetter<>(field, setter));
        }
    }

    @Override
    public T mapRow(ResultSet resultSet, int rowNum) {
        try {
            T result = BeanUtils.instantiateClass(mappedClass);
            ResultSetMetaData metadata = resultSet.getMetaData();
            for (int index = 1; index <= metadata.getColumnCount(); index++) {
                String column = JdbcUtils.lookupColumnName(metadata, index).toLowerCase(Locale.ROOT);
                FieldSetter<T> setter = byColumn.get(column);
                if (setter == null) {
                    continue;
                }
                Object value = JdbcUtils.getResultSetValue(resultSet, index, setter.field.getType());
                setter.set(result, value);
            }
            return result;
        } catch (Exception failure) {
            throw new GuildException(GuildErrorCode.SERVER,
                    "could not map row to " + mappedClass.getName(), failure);
        }
    }

    static String camelToSnake(String value) {
        StringBuilder result = new StringBuilder(value.length() + 4);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isUpperCase(c) && i > 0) {
                result.append('_');
            }
            result.append(Character.toLowerCase(c));
        }
        return result.toString();
    }

    private static final class FieldSetter<T> {

        private final Field field;
        private final Method setter;

        private FieldSetter(Field field, Method setter) {
            this.field = field;
            this.setter = setter;
        }

        private void set(T target, Object value) {
            if (setter != null) {
                ReflectionUtils.invokeMethod(setter, target, value);
            } else {
                ReflectionUtils.setField(field, target, value);
            }
        }
    }
}
