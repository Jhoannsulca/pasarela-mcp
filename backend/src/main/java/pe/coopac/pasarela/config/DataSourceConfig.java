package pe.coopac.pasarela.config;

import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Dos conexiones con cuentas distintas: la del core solo puede leer vistas. */
@Configuration
class DataSourceConfig {

    @Bean
    @Primary
    @ConfigurationProperties("pasarela.datasource")
    HikariDataSource dataSource() {
        return new HikariDataSource();
    }

    @Bean(defaultCandidate = false)
    @Qualifier("core")
    @ConfigurationProperties("pasarela.core-datasource")
    HikariDataSource coreDataSource() {
        return new HikariDataSource();
    }

    @Bean
    @Primary
    JdbcClient jdbcClient(DataSource dataSource) {
        return JdbcClient.create(dataSource);
    }

    @Bean(defaultCandidate = false)
    @Qualifier("core")
    JdbcClient coreJdbcClient(@Qualifier("core") DataSource coreDataSource) {
        return JdbcClient.create(coreDataSource);
    }
}
