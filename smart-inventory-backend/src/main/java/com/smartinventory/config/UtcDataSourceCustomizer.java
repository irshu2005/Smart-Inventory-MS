package com.smartinventory.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import java.util.Properties;

/**
 * DATETIME values are zone-less. The JVM is not UTC, so the driver must be told to
 * read and write them as UTC. Otherwise lockout timestamps shift by the local offset.
 */
@Component
public class UtcDataSourceCustomizer implements BeanPostProcessor {

    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) throws BeansException {
        if (bean instanceof HikariDataSource dataSource) {
            dataSource.setJdbcUrl(withUtc(dataSource.getJdbcUrl()));
            Properties properties = dataSource.getDataSourceProperties();
            properties.setProperty("connectionTimeZone", "UTC");
            properties.setProperty("forceConnectionTimeZoneToSession", "true");
        }
        return bean;
    }

    static String withUtc(String url) {
        if (url == null || url.isBlank() || url.contains("connectionTimeZone=")) {
            return url;
        }
        String separator = url.contains("?") ? "&" : "?";
        return url + separator + "connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true";
    }
}
