package com.crm.common.config;

import java.util.Properties;
import javax.sql.DataSource;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.PropertyAccessorFactory;
import org.springframework.beans.factory.BeanInitializationException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Keep UTC application timestamps and MySQL CURRENT_TIMESTAMP in the same clock. */
@Configuration(proxyBeanMethods = false)
@AutoConfigureBefore(DataSourceAutoConfiguration.class)
public class MySqlUtcDataSourceConfiguration {

    @Bean
    public static BeanPostProcessor crmMySqlUtcDataSource() {
        return new UtcPoolProperties();
    }

    static final class UtcPoolProperties implements BeanPostProcessor {
        @Override
        public Object postProcessBeforeInitialization(Object bean, String beanName) {
            if (!(bean instanceof DataSource)) return bean;
            BeanWrapper pool = PropertyAccessorFactory.forBeanPropertyAccess(bean);
            Object url = read(pool, "jdbcUrl");
            if (url == null) url = read(pool, "url");
            if (!mysql(url)) return bean;
            if (!pool.isReadableProperty("dataSourceProperties")
                    || !pool.isWritableProperty("dataSourceProperties")) {
                throw new BeanInitializationException(
                        "MySQL datasource must expose driver dataSourceProperties for UTC sessions.");
            }
            Object existing = pool.getPropertyValue("dataSourceProperties");
            if (existing != null && !(existing instanceof Properties)) {
                throw new BeanInitializationException("Unsupported MySQL datasource driver properties.");
            }
            Properties properties = new Properties();
            if (existing != null) {
                Properties prior = (Properties) existing;
                properties.putAll(prior);
                for (String name : prior.stringPropertyNames()) {
                    properties.setProperty(name, prior.getProperty(name));
                }
            }
            properties.setProperty("connectionTimeZone", "+00:00");
            properties.setProperty("forceConnectionTimeZoneToSession", "true");
            // UTC LocalDateTime is already normalized; retain Timestamp.valueOf clock text.
            properties.setProperty("preserveInstants", "false");
            pool.setPropertyValue("dataSourceProperties", properties);
            return bean;
        }

        private Object read(BeanWrapper pool, String property) {
            return pool.isReadableProperty(property) ? pool.getPropertyValue(property) : null;
        }

        private boolean mysql(Object url) {
            if (!(url instanceof String)) return false;
            String value = ((String) url).toLowerCase(java.util.Locale.ROOT);
            return value.startsWith("jdbc:mysql:") || value.startsWith("jdbc:mysql+srv:");
        }
    }
}
