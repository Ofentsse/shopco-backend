package com.shopco.integration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers(
        disabledWithoutDocker = true
)
class DatabaseSmokeIntegrationTest
        extends MySqlIntegrationTestBase {

    /*
     * =========================================================
     * 14F.1 / 14F.2
     *
     * PROVES:
     *
     * 1. Docker-backed MySQL starts.
     * 2. SHOP.CO migrations are discovered.
     * 3. Flyway can migrate an empty database.
     * 4. No migrations remain pending.
     * 5. Critical production tables really exist.
     * =========================================================
     */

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
                        .locations(
                                "classpath:db/migration"
                        )
                        .load();

        /*
         * Container database starts empty.
         *
         * Every application migration must therefore
         * be executed from the beginning.
         */
        MigrateResult result =
                flyway.migrate();

        assertNotNull(
                result
        );

        assertTrue(
                result.success
        );

        /*
         * After migrate(), there must be nothing left
         * waiting to execute.
         */
        MigrationInfo[] pending =
                flyway.info()
                        .pending();

        assertEquals(
                0,
                pending.length
        );

        /*
         * There must be a current schema version.
         *
         * We deliberately do not hard-code "17".
         *
         * When V18, V19, etc. are added later, this
         * test should continue proving that the full
         * migration chain succeeds.
         */
        assertNotNull(
                flyway.info()
                        .current()
        );

        /*
         * Verify actual MySQL schema contents rather
         * than trusting Flyway alone.
         */
        try (
                Connection connection =
                        DriverManager.getConnection(
                                MYSQL.getJdbcUrl(),
                                MYSQL.getUsername(),
                                MYSQL.getPassword()
                        )
        ) {

            assertTableExists(
                    connection,
                    "refresh_tokens"
            );

            assertTableExists(
                    connection,
                    "orders"
            );

            assertTableExists(
                    connection,
                    "payment_events"
            );

            /*
             * Flyway must have created its schema
             * history table as well.
             */
            assertTableExists(
                    connection,
                    "flyway_schema_history"
            );
        }
    }

    private void assertTableExists(
            Connection connection,
            String tableName
    ) throws Exception {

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
}