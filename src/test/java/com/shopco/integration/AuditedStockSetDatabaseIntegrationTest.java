package com.shopco.integration;

import com.shopco.admin.audit.application.AdminAuditService;
import com.shopco.admin.audit.domain.AdminAuditEvent;
import com.shopco.admin.inventory.application.AuditedStockSetService;
import com.shopco.catalog.domain.Product;
import com.shopco.catalog.domain.ProductVariant;
import com.shopco.inventory.api.SetStockRequest;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.shared.exception.InventoryAdjustmentConflictException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real-MySQL integration tests for the audited absolute stock-setting operation.
 * These tests run in GitHub Actions and skip locally when Docker is unavailable.
 */
@Testcontainers(disabledWithoutDocker = true)
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@Import({AuditedStockSetService.class, AdminAuditService.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AuditedStockSetDatabaseIntegrationTest extends MySqlIntegrationTestBase {

    private static final String ACTION = "ADMIN_INVENTORY_STOCK_SET";
    private static final String ACTOR = "admin@shopco.test";

    @Autowired
    private AuditedStockSetService stockService;

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @PersistenceContext
    private EntityManager entityManager;

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Test
    void setStock_persistsChangesAndAuditInSameDatabase() {
        UUID variantId = createFixture(true, 20, 4, 5);

        stockService.setStock(
                variantId,
                new SetStockRequest(18, 7),
                ACTOR,
                "req-audit-1",
                "Annual stocktake"
        );

        inTransaction(() -> {
            Inventory saved = inventoryRepository.findByVariantId(variantId).orElseThrow();
            assertEquals(18, saved.getQuantityOnHand());
            assertEquals(4, saved.getQuantityReserved());
            assertEquals(14, saved.getAvailableQuantity());
            assertEquals(7, saved.getReorderLevel());

            List<AdminAuditEvent> events = auditEventsFor(saved.getId());
            assertEquals(1, events.size());
            AdminAuditEvent audit = events.get(0);
            assertEquals(ACTOR, audit.getActorEmail());
            assertEquals(ACTION, audit.getAction());
            assertEquals("INVENTORY", audit.getResourceType());
            assertEquals("req-audit-1", audit.getRequestId());
            assertTrue(audit.getDetails().contains("onHandBefore=20"));
            assertTrue(audit.getDetails().contains("onHandAfter=18"));
            assertTrue(audit.getDetails().contains("reorderAfter=7"));
            assertTrue(audit.getDetails().contains("reason=Annual stocktake"));
        });
    }

    @Test
    void setStock_rejectsQuantityBelowReservedWithoutChangingDatabase() {
        UUID variantId = createFixture(true, 20, 8, 5);

        assertThrows(InventoryAdjustmentConflictException.class,
                () -> stockService.setStock(
                        variantId, new SetStockRequest(7, 1),
                        ACTOR, "req-conflict", "Stocktake"));

        inTransaction(() -> {
            Inventory saved = inventoryRepository.findByVariantId(variantId).orElseThrow();
            assertEquals(20, saved.getQuantityOnHand());
            assertEquals(8, saved.getQuantityReserved());
            assertEquals(5, saved.getReorderLevel());
            assertTrue(auditEventsFor(saved.getId()).isEmpty());
        });
    }

    @Test
    void setStock_rollsBackInventoryChangeWhenAuditCannotBeCreated() {
        UUID variantId = createFixture(true, 10, 2, 3);

        // A missing actor is rejected by AdminAuditEvent during audit recording.
        // The stock update has already been flushed, so this tests real rollback.
        assertThrows(IllegalArgumentException.class,
                () -> stockService.setStock(
                        variantId, new SetStockRequest(15, 6),
                        null, "req-bad-audit", "Stocktake"));

        inTransaction(() -> {
            Inventory saved = inventoryRepository.findByVariantId(variantId).orElseThrow();
            assertEquals(10, saved.getQuantityOnHand());
            assertEquals(2, saved.getQuantityReserved());
            assertEquals(3, saved.getReorderLevel());
            assertTrue(auditEventsFor(saved.getId()).isEmpty());
        });
    }

    @Test
    void setStock_createsMissingInventoryAndPersistsAudit() {
        UUID variantId = createFixture(false, 0, 0, 0);

        stockService.setStock(
                variantId, new SetStockRequest(25, 4),
                ACTOR, "req-create", "Initial stock"
        );

        inTransaction(() -> {
            Inventory saved = inventoryRepository.findByVariantId(variantId).orElseThrow();
            assertNotNull(saved.getId());
            assertEquals(25, saved.getQuantityOnHand());
            assertEquals(0, saved.getQuantityReserved());
            assertEquals(4, saved.getReorderLevel());
            assertEquals(1, auditEventsFor(saved.getId()).size());
        });
    }

    @Test
    void setStock_waitsForConcurrentInventoryWriteLock() throws Exception {
        UUID variantId = createFixture(true, 10, 0, 2);
        CountDownLatch firstLockAcquired = new CountDownLatch(1);
        CountDownLatch releaseFirstLock = new CountDownLatch(1);
        CountDownLatch secondAttemptStarted = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<?> first = executor.submit(() -> {
                new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                    inventoryRepository.findByVariantIdForUpdate(variantId).orElseThrow();
                    firstLockAcquired.countDown();
                    try {
                        assertTrue(releaseFirstLock.await(15, TimeUnit.SECONDS));
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(e);
                    }
                });
            });

            assertTrue(firstLockAcquired.await(15, TimeUnit.SECONDS));

            Future<?> second = executor.submit(() -> {
                secondAttemptStarted.countDown();
                stockService.setStock(
                        variantId, new SetStockRequest(13, 3),
                        ACTOR, "req-after-lock", "Concurrent stocktake"
                );
            });

            assertTrue(secondAttemptStarted.await(10, TimeUnit.SECONDS));
            assertThrows(TimeoutException.class, () -> second.get(600, TimeUnit.MILLISECONDS),
                    "Stock update should wait until the first transaction releases its lock.");

            releaseFirstLock.countDown();
            first.get(15, TimeUnit.SECONDS);
            second.get(15, TimeUnit.SECONDS);

            inTransaction(() -> {
                Inventory saved = inventoryRepository.findByVariantId(variantId).orElseThrow();
                assertEquals(13, saved.getQuantityOnHand());
                assertEquals(3, saved.getReorderLevel());
                assertEquals(1, auditEventsFor(saved.getId()).size());
            });
        } finally {
            releaseFirstLock.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(15, TimeUnit.SECONDS));
        }
    }

    private UUID createFixture(boolean withInventory, int onHand, int reserved, int reorder) {
        UUID variantId = new TransactionTemplate(transactionManager).execute(status -> {
            String unique = UUID.randomUUID().toString();
            Product product = new Product(
                    "Audited Stock Integration Product",
                    "audited-stock-" + unique,
                    "MySQL audited stock integration fixture",
                    new BigDecimal("100.00")
            );
            entityManager.persist(product);
            ProductVariant variant = new ProductVariant(
                    product, "AUDIT-" + unique,
                    "Black", "M", new BigDecimal("100.00")
            );
            entityManager.persist(variant);
            if (withInventory) {
                Inventory inventory = new Inventory(variant, onHand, reorder);
                if (reserved > 0) inventory.reserve(reserved);
                entityManager.persist(inventory);
            }
            entityManager.flush();
            return variant.getId();
        });
        assertNotNull(variantId);
        return variantId;
    }

    private void inTransaction(Runnable assertions) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> assertions.run());
    }

    private List<AdminAuditEvent> auditEventsFor(UUID inventoryId) {
        return entityManager.createQuery(
                        "select a from AdminAuditEvent a "
                                + "where a.resourceId = :resourceId and a.action = :action",
                        AdminAuditEvent.class
                )
                .setParameter("resourceId", inventoryId.toString())
                .setParameter("action", ACTION)
                .getResultList();
    }
}
