package com.shopco.integration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers(disabledWithoutDocker = true)
class DatabaseSmokeIntegrationTest
        extends MySqlIntegrationTestBase {

    /*
     * =========================================================
     * 14F.1 / 14F.2
     *
     * PROVES:
     *
     * 1. Docker-backed MySQL starts successfully.
     * 2. SHOP.CO Flyway migrations are discovered.
     * 3. A fresh MySQL database can migrate from V1 -> V17.
     * 4. The current schema version is exactly V17.
     * 5. No Flyway migrations remain pending.
     * 6. No Flyway migrations failed.
     * 7. All 17 versioned migrations were applied successfully.
     * 8. Critical production tables actually exist in MySQL.
     *
     * This is deliberately executed against a real MySQL
     * Testcontainer rather than H2 or an in-memory database.
     * =========================================================
     */

    private static final String EXPECTED_LATEST_VERSION = "17";
    private static final int EXPECTED_VERSIONED_MIGRATIONS = 17;

    @Test
    void freshMySqlDatabaseShouldApplyAllFlywayMigrations()
            throws Exception {

        Flyway flyway =
                Flyway.configure()
                        .dataSource(
                                MYSQL.getJdbcUrl(),
                                MYSQL.getUsername(),
                                MYSQL.getPassword()
                        )
                        .locations("classpath:db/migration")
                        .load();

        /*
         * The Testcontainers database starts empty.
         *
         * Flyway must therefore be capable of building the
         * complete SHOP.CO schema from the migration history.
         */
        MigrateResult result =
                flyway.migrate();

        assertNotNull(
                result,
                "Flyway migrate result must not be null."
        );

        assertTrue(
                result.success,
                "Flyway must migrate the fresh MySQL database successfully."
        );

        /*
         * Verify that Flyway considers one migration to be
         * the current schema version.
         */
        MigrationInfo current =
                flyway.info()
                        .current();

        assertNotNull(
                current,
                "Flyway must report a current schema version."
        );

        assertNotNull(
                current.getVersion(),
                "Current Flyway migration must have a version."
        );

        /*
         * The application currently contains migrations
         * V1 through V17.
         *
         * When V18 is intentionally introduced later,
         * this constant must be updated as part of that
         * database migration change.
         */
        assertEquals(
                EXPECTED_LATEST_VERSION,
                current.getVersion().toString(),
                "Fresh database must reach the expected Flyway schema version."
        );

        /*
         * After migration there must be nothing waiting
         * to execute.
         */
        MigrationInfo[] pending =
                flyway.info()
                        .pending();

        assertEquals(
                0,
                pending.length,
                "No Flyway migrations should remain pending."
        );

        /*
         * Now inspect the real MySQL database directly.
         *
         * This ensures we are not relying only on Flyway's
         * Java API to determine whether migration succeeded.
         */
        try (
                Connection connection =
                        DriverManager.getConnection(
                                MYSQL.getJdbcUrl(),
                                MYSQL.getUsername(),
                                MYSQL.getPassword()
                        )
        ) {

            /*
             * =================================================
             * DATABASE ENGINE
             * =================================================
             */

            DatabaseMetaData metadata =
                    connection.getMetaData();

            assertEquals(
                    "MySQL",
                    metadata.getDatabaseProductName(),
                    "Database integration tests must run against real MySQL."
            );

            assertTrue(
                    metadata.getDatabaseMajorVersion() >= 8,
                    "SHOP.CO database tests require MySQL 8 or newer."
            );

            /*
             * =================================================
             * FLYWAY HISTORY
             * =================================================
             */

            assertTableExists(
                    connection,
                    "flyway_schema_history"
            );

            int successfulVersionedMigrations =
                    queryForInt(
                            connection,
                            """
                            SELECT COUNT(*)
                            FROM flyway_schema_history
                            WHERE success = 1
                              AND version IS NOT NULL
                            """
                    );

            assertEquals(
                    EXPECTED_VERSIONED_MIGRATIONS,
                    successfulVersionedMigrations,
                    "Fresh database must contain all successful versioned migrations."
            );

            int failedMigrations =
                    queryForInt(
                            connection,
                            """
                            SELECT COUNT(*)
                            FROM flyway_schema_history
                            WHERE success = 0
                            """
                    );

            assertEquals(
                    0,
                    failedMigrations,
                    "Flyway history must contain no failed migrations."
            );

            /*
             * =================================================
             * CRITICAL APPLICATION TABLES
             * =================================================
             *
             * These tables intentionally span multiple
             * SHOP.CO modules and migration stages.
             */

            assertTableExists(
                    connection,
                    "refresh_tokens"
            );

            assertTableExists(
                    connection,
                    "inventory"
            );

            assertTableExists(
                    connection,
                    "orders"
            );

            assertTableExists(
                    connection,
                    "payment_events"
            );

            assertTableExists(
                    connection,
                    "promotions"
            );

            assertTableExists(
                    connection,
                    "promotion_redemptions"
            );

            /*
             * admin_audit_events was introduced by V17.
             *
             * Checking it gives us an additional physical
             * confirmation that the latest migration reached
             * the database.
             */
            assertTableExists(
                    connection,
                    "admin_audit_events"
            );
        }
    }

    private void assertTableExists(
            Connection connection,
            String tableName
    ) throws SQLException {

        DatabaseMetaData metadata =
                connection.getMetaData();

        try (
                ResultSet tables =
                        metadata.getTables(
                                connection.getCatalog(),
                                null,
                                tableName,
                                new String[]{
                                        "TABLE"
                                }
                        )
        ) {

            assertTrue(
                    tables.next(),
                    () ->
                            "Expected table '"
                                    + tableName
                                    + "' to exist."
            );
        }
    }

    private int queryForInt(
            Connection connection,
            String sql
    ) throws SQLException {

        try (
                PreparedStatement statement =
                        connection.prepareStatement(sql);

                ResultSet resultSet =
                        statement.executeQuery()
        ) {

            assertTrue(
                    resultSet.next(),
                    "Expected database query to return one row."
            );

            return resultSet.getInt(1);
        }
    }
}