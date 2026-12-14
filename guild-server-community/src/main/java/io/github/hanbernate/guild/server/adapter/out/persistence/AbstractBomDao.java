package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomMapping;
import jakarta.persistence.Column;
import jakarta.persistence.Table;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * BOM → SQL column pruning, following jsonbom's {@code queryDbOnDemand}
 * reference implementation.
 *
 * <p>The BOM keys are mapped to entity columns through {@code @BomMapping} and
 * {@code @Column}; only those columns are put into the SELECT. A null BOM means
 * "all columns". The companion {@link CamelRowMapper} maps only the columns the
 * database actually returned.</p>
 */
public abstract class AbstractBomDao<T> {

    private final Class<T> mappedClass;
    private final String tableName;
    private final Map<String, String> bomToColumn;

    protected AbstractBomDao(Class<T> mappedClass) {
        this.mappedClass = mappedClass;
        this.tableName = tableName(mappedClass);
        this.bomToColumn = bomToColumn(mappedClass);
    }

    protected Class<T> mappedClass() {
        return mappedClass;
    }

    protected String tableName() {
        return tableName;
    }

    /** All BOM keys this entity understands, in declaration order. */
    protected Set<String> bomKeys() {
        return bomToColumn.keySet();
    }

    /** Column for one BOM key, or {@code null} when the key has no column. */
    protected String columnFor(String bomKey) {
        return bomToColumn.get(bomKey);
    }

    /** {@code select a,b,c} built from the BOM; null BOM selects every column. */
    protected String selectList(Bom bom) {
        Set<String> columns = new LinkedHashSet<>();
        if (bom == null || bom.isEmpty()) {
            columns.addAll(bomToColumn.values());
        } else {
            for (String key : bom.keySet()) {
                String column = bomToColumn.get(key);
                if (column != null) {
                    columns.add(column);
                }
            }
        }
        return String.join(",", columns);
    }

    protected CamelRowMapper<T> rowMapper() {
        return CamelRowMapper.newInstance(mappedClass);
    }

    private static String tableName(Class<?> type) {
        Table table = type.getAnnotation(Table.class);
        return table != null && !table.name().isBlank()
                ? table.name()
                : CamelRowMapper.camelToSnake(type.getSimpleName());
    }

    private static Map<String, String> bomToColumn(Class<?> type) {
        Map<String, String> mapping = new LinkedHashMap<>();
        for (Field field : type.getDeclaredFields()) {
            Column column = field.getAnnotation(Column.class);
            if (column == null) {
                continue;
            }
            BomMapping bomMapping = field.getAnnotation(BomMapping.class);
            String bomName = bomMapping != null && !bomMapping.value().isBlank()
                    ? bomMapping.value()
                    : field.getName();
            String columnName = column.name().isBlank()
                    ? CamelRowMapper.camelToSnake(field.getName())
                    : column.name();
            mapping.put(bomName, columnName);
        }
        return mapping.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                        (left, right) -> left, LinkedHashMap::new));
    }
}
