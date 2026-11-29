package com.smartinventory.support;

import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.Map;

public final class GeneratedIds {

    private GeneratedIds() {
    }

    public static long insert(JdbcTemplate jdbc, String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int index = 0; index < args.length; index++) {
                statement.setObject(index + 1, args[index]);
            }
            return statement;
        }, keys);
        return id(keys);
    }

    private static long id(GeneratedKeyHolder keys) {
        try {
            Number key = keys.getKey();
            if (key != null) {
                return key.longValue();
            }
        } catch (InvalidDataAccessApiUsageException ignored) {
            // MySQL can return every column of the generated row.
        }
        Map<String, Object> values = keys.getKeys();
        if (values != null) {
            for (String name : new String[] {"id", "ID", "GENERATED_KEY", "insert_id"}) {
                Object value = values.get(name);
                if (value instanceof Number number) {
                    return number.longValue();
                }
            }
            for (Object value : values.values()) {
                if (value instanceof Number number) {
                    return number.longValue();
                }
            }
        }
        throw new IllegalStateException("insert did not return an id");
    }
}
