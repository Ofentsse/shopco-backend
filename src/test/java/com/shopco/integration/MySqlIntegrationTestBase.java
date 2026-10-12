package com.shopco.integration;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.mysql.MySQLContainer;

abstract class MySqlIntegrationTestBase {

    @Container
    protected static final MySQLContainer MYSQL =
            new MySQLContainer(
                    "mysql:8.0.46"
            )
                    .withDatabaseName(
                            "shopco_test"
                    )
                    .withUsername(
                            "shopco_test"
                    )
                    .withPassword(
                            "shopco_test"
                    );

    protected MySqlIntegrationTestBase() {
    }
}