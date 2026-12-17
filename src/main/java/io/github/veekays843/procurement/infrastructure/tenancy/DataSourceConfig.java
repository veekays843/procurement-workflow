package io.github.veekays843.procurement.infrastructure.tenancy;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

@Configuration
class DataSourceConfig {

    /** The application's connection pool, wrapped so every connection carries the tenant scope. */
    @Bean
    DataSource dataSource(DataSourceProperties properties) {
        HikariDataSource pool = new HikariDataSource();
        pool.setJdbcUrl(properties.determineUrl());
        pool.setUsername(properties.determineUsername());
        pool.setPassword(properties.determinePassword());
        return new TenantAwareDataSource(pool);
    }
}
