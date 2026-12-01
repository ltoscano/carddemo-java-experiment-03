package org.carddemo.paritytests;

import javax.sql.DataSource;
import org.carddemo.loader.KeyedFileLoader;
import org.carddemo.loader.TableMap;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * One real PostgreSQL for all the tests of this module, migrated with the migrations of the loader (the schema of
 * the product). Started on first use, stopped by the JVM (Ryuk is disabled, decision F5).
 */
final class Database {

    static final TableMap TABLES = TableMap.fromResource();

    private static PostgreSQLContainer container;
    private static DataSource dataSource;

    private Database() {
    }

    static synchronized DataSource dataSource() {
        if (dataSource == null) {
            container = new PostgreSQLContainer(ServiceImages.postgres());
            container.start();
            Runtime.getRuntime().addShutdownHook(new Thread(container::stop));
            // a pool: thousands of short operations each opening a connection through the Docker host's port mapping
            // failed now and then to get one (clean-state run of step 8, two proofs with "Failed to obtain JDBC Connection")
            com.zaxxer.hikari.HikariDataSource ds = new com.zaxxer.hikari.HikariDataSource();
            ds.setJdbcUrl(container.getJdbcUrl());
            ds.setUsername(container.getUsername());
            ds.setPassword(container.getPassword());
            ds.setMaximumPoolSize(4);
            Flyway.configure().dataSource(ds).locations("classpath:db/migration").load().migrate();
            dataSource = ds;
        }
        return dataSource;
    }

    static JdbcTemplate jdbc() {
        return new JdbcTemplate(dataSource());
    }

    static KeyedFileLoader loader() {
        return new KeyedFileLoader(jdbc());
    }

    /** The tables the legacy defined in SQL (migration V3), emptied. */
    static void emptySqlTables() {
        JdbcTemplate jdbc = jdbc();
        jdbc.queryForList("SELECT table_schema || '.' || table_name FROM information_schema.tables WHERE table_name IN "
                + "('authfrds', 'transaction_type', 'transaction_type_category')", String.class)
                .forEach(t -> jdbc.execute("TRUNCATE " + t + " CASCADE"));
    }

    /**
     * Every table of the keyed files, and the segment tables of the hierarchical database DBPAUTP0 (migration V6),
     * emptied: each test starts from nothing but what it loads.
     */
    static void emptyAllTables() {
        JdbcTemplate jdbc = jdbc();
        TABLES.tables().forEach(t -> jdbc.execute("TRUNCATE " + t.qualifiedName()));
        jdbc.execute("TRUNCATE authorizations.pautdtl1, authorizations.pautsum0");
    }
}
