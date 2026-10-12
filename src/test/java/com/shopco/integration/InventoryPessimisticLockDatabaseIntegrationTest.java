package com.shopco.integration;

import com.shopco.catalog.domain.Product;
import com.shopco.catalog.domain.ProductVariant;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers(disabledWithoutDocker = true)
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@ImportAutoConfiguration(
        FlywayAutoConfiguration.class
)
@Transactional(
        propagation = Propagation.NOT_SUPPORTED
)
class InventoryPessimisticLockDatabaseIntegrationTest
        extends MySqlIntegrationTestBase {

    /*
     * =========================================================
     * 14F.3
     *
     * REAL MYSQL PESSIMISTIC LOCK TEST
     * =========================================================
     *
     * This test proves that:
     *
     * 1. InventoryRepository.findByVariantIdForUpdate(...)
     *    obtains a real database write lock.
     *
     * 2. A second transaction cannot obtain the same
     *    inventory row while the first transaction owns it.
     *
     * 3. MySQL reports lock-wait timeout error 1205.
     *
     * 4. After the first transaction commits, another
     *    transaction can acquire the row.
     *
     * 5. The second successful transaction sees the
     *    committed state from the first transaction.
     * =========================================================
     */

    private static final int MYSQL_LOCK_WAIT_TIMEOUT_ERROR =
            1205;

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @PersistenceContext
    private EntityManager entityManager;

    @DynamicPropertySource
    static void databaseProperties(
            DynamicPropertyRegistry registry
    ) {

        registry.add(
                "spring.datasource.url",
                MYSQL::getJdbcUrl
        );

        registry.add(
                "spring.datasource.username",
                MYSQL::getUsername
        );

        registry.add(
                "spring.datasource.password",
                MYSQL::getPassword
        );

        registry.add(
                "spring.datasource.driver-class-name",
                () -> "com.mysql.cj.jdbc.Driver"
        );

        /*
         * Flyway owns schema creation.
         *
         * Hibernate must only verify that the entity model
         * matches the migrated production schema.
         */
        registry.add(
                "spring.jpa.hibernate.ddl-auto",
                () -> "validate"
        );

        registry.add(
                "spring.flyway.enabled",
                () -> "true"
        );
    }

    @Test
    void pessimisticWriteLockShouldBlockConcurrentInventoryTransaction()
            throws Exception {

        TransactionTemplate transactions =
                new TransactionTemplate(
                        transactionManager
                );

        /*
         * -----------------------------------------------------
         * ARRANGE
         * -----------------------------------------------------
         *
         * Create one real product, variant and inventory row.
         */
        UUID variantId =
                transactions.execute(
                        status -> {

                            String unique =
                                    UUID.randomUUID()
                                            .toString();

                            Product product =
                                    new Product(
                                            "Database Lock Product",
                                            "database-lock-" + unique,
                                            "14F.3 inventory locking fixture",
                                            new BigDecimal("100.00")
                                    );

                            entityManager.persist(
                                    product
                            );

                            ProductVariant variant =
                                    new ProductVariant(
                                            product,
                                            "LOCK-" + unique,
                                            "Black",
                                            "M",
                                            new BigDecimal("100.00")
                                    );

                            entityManager.persist(
                                    variant
                            );

                            Inventory inventory =
                                    new Inventory(
                                            variant,
                                            10,
                                            2
                                    );

                            entityManager.persist(
                                    inventory
                            );

                            entityManager.flush();

                            return variant.getId();
                        }
                );

        assertNotNull(
                variantId,
                "Fixture variant must have an ID."
        );

        CountDownLatch firstTransactionHasLock =
                new CountDownLatch(1);

        CountDownLatch releaseFirstTransaction =
                new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        try {

            /*
             * -------------------------------------------------
             * TRANSACTION A
             * -------------------------------------------------
             *
             * Acquire the inventory write lock and deliberately
             * keep the transaction open.
             */
            Future<Integer> firstTransaction =
                    executor.submit(
                            () ->
                                    transactions.execute(
                                            status -> {

                                                Inventory inventory =
                                                        inventoryRepository
                                                                .findByVariantIdForUpdate(
                                                                        variantId
                                                                )
                                                                .orElseThrow();

                                                /*
                                                 * The repository query has now
                                                 * returned, therefore MySQL has
                                                 * granted this transaction the
                                                 * pessimistic write lock.
                                                 */
                                                firstTransactionHasLock
                                                        .countDown();

                                                try {

                                                    boolean released =
                                                            releaseFirstTransaction
                                                                    .await(
                                                                            10,
                                                                            TimeUnit.SECONDS
                                                                    );

                                                    assertTrue(
                                                            released,
                                                            "First transaction was not released in time."
                                                    );

                                                } catch (
                                                        InterruptedException exception
                                                ) {

                                                    Thread.currentThread()
                                                            .interrupt();

                                                    throw new IllegalStateException(
                                                            exception
                                                    );
                                                }

                                                inventory.reserve(
                                                        6
                                                );

                                                return inventory
                                                        .getQuantityReserved();
                                            }
                                    )
                    );

            assertTrue(
                    firstTransactionHasLock.await(
                            10,
                            TimeUnit.SECONDS
                    ),
                    "First transaction failed to acquire the inventory lock."
            );

            /*
             * -------------------------------------------------
             * TRANSACTION B
             * -------------------------------------------------
             *
             * Reduce MySQL's lock wait timeout for this session.
             *
             * If findByVariantIdForUpdate() really requests a
             * database write lock, this transaction must be
             * rejected because Transaction A still owns it.
             */
            Future<Throwable> blockedTransaction =
                    executor.submit(
                            () -> {

                                try {

                                    transactions.executeWithoutResult(
                                            status -> {

                                                entityManager
                                                        .createNativeQuery(
                                                                """
                                                                SET SESSION
                                                                    innodb_lock_wait_timeout = 1
                                                                """
                                                        )
                                                        .executeUpdate();

                                                inventoryRepository
                                                        .findByVariantIdForUpdate(
                                                                variantId
                                                        )
                                                        .orElseThrow();
                                            }
                                    );

                                    return null;

                                } catch (Throwable throwable) {

                                    return throwable;
                                }
                            }
                    );

            Throwable lockFailure =
                    blockedTransaction.get(
                            10,
                            TimeUnit.SECONDS
                    );

            assertNotNull(
                    lockFailure,
                    """
                    Concurrent transaction unexpectedly obtained
                    an inventory row that should have been locked.
                    """
            );

            assertTrue(
                    containsSqlErrorCode(
                            lockFailure,
                            MYSQL_LOCK_WAIT_TIMEOUT_ERROR
                    ),
                    () ->
                            """
                            Expected MySQL lock wait timeout error 1205.
                            Actual failure: %s
                            """
                                    .formatted(
                                            lockFailure
                                                    .getClass()
                                                    .getName()
                                    )
            );

            /*
             * Transaction B has proved that the row is locked.
             *
             * Allow Transaction A to finish and commit.
             */
            releaseFirstTransaction.countDown();

            assertEquals(
                    6,
                    firstTransaction.get(
                            10,
                            TimeUnit.SECONDS
                    )
            );

            /*
             * -------------------------------------------------
             * TRANSACTION C
             * -------------------------------------------------
             *
             * After Transaction A commits, the same pessimistic
             * lock must become available again.
             *
             * It must also see Transaction A's committed
             * reservation quantity of 6.
             */
            Integer reservedBeforeThirdTransaction =
                    transactions.execute(
                            status -> {

                                Inventory inventory =
                                        inventoryRepository
                                                .findByVariantIdForUpdate(
                                                        variantId
                                                )
                                                .orElseThrow();

                                int reservedBefore =
                                        inventory
                                                .getQuantityReserved();

                                inventory.reserve(
                                        4
                                );

                                return reservedBefore;
                            }
                    );

            assertEquals(
                    6,
                    reservedBeforeThirdTransaction,
                    "New lock owner must see the committed state from the previous transaction."
            );

            /*
             * -------------------------------------------------
             * FINAL DATABASE STATE
             * -------------------------------------------------
             */
            Integer finalReservedQuantity =
                    transactions.execute(
                            status ->
                                    inventoryRepository
                                            .findByVariantId(
                                                    variantId
                                            )
                                            .orElseThrow()
                                            .getQuantityReserved()
                    );

            Integer finalAvailableQuantity =
                    transactions.execute(
                            status ->
                                    inventoryRepository
                                            .findByVariantId(
                                                    variantId
                                            )
                                            .orElseThrow()
                                            .getAvailableQuantity()
                    );

            assertEquals(
                    10,
                    finalReservedQuantity
            );

            assertEquals(
                    0,
                    finalAvailableQuantity
            );

        } finally {

            /*
             * Never leave Transaction A waiting if an assertion
             * above fails.
             */
            releaseFirstTransaction.countDown();

            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(
                            10,
                            TimeUnit.SECONDS
                    ),
                    "Executor did not terminate cleanly."
            );
        }
    }

    private boolean containsSqlErrorCode(
            Throwable throwable,
            int expectedErrorCode
    ) {

        Throwable current =
                throwable;

        while (current != null) {

            if (current instanceof SQLException sqlException
                    && sqlException.getErrorCode()
                    == expectedErrorCode) {

                return true;
            }

            current =
                    current.getCause();
        }

        return false;
    }
}