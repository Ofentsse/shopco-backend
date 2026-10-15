package com.shopco.integration;

import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers(disabledWithoutDocker = true)
class MySqlContainerSmokeTest {

    @Container
    static final MySQLContainer MYSQL =
            new MySQLContainer("mysql:8.0.46")
                    .withDatabaseName("shopco_test")
                    .withUsername("shopco_test")
                    .withPassword("shopco_test");

    @Test
    void shouldStartMySqlAndExecuteQuery()
            throws Exception {

        assertTrue(
                MYSQL.isRunning(),
                "MySQL Testcontainer should be running."
        );

        try (
                Connection connection =
                        DriverManager.getConnection(
                                MYSQL.getJdbcUrl(),
                                MYSQL.getUsername(),
                                MYSQL.getPassword()
                        );

                Statement statement =
                        connection.createStatement();

                ResultSet resultSet =
                        statement.executeQuery(
                                "SELECT 1"
                        )
        ) {

            assertTrue(
                    resultSet.next()
            );

            assertEquals(
                    1,
                    resultSet.getInt(1)
            );

            assertEquals(
                    "MySQL",
                    connection
                            .getMetaData()
                            .getDatabaseProductName()
            );
        }
    }
}