package com.npo.distribution;

import org.bson.Document;
import org.junit.jupiter.api.*;
import com.mongodb.client.model.Filters;
import com.npo.common.DatabaseConnection;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DistributionServiceTest {

    private final DatabaseConnection db =
            DatabaseConnection.getInstance();

    private final DistributionService service =
            new DistributionService();

    private String beneficiaryId;
    private String needId;
    private String donationId;

    @BeforeEach
    void setUp() {

        needId = db.insert("needs",
                new Document("status", "OPEN")
                        .append("priority", "HIGH"));

        beneficiaryId = db.insert("users",
                new Document("role", "BENEFICIARY")
                        .append("name", "Test Beneficiary")
                        .append("needIds", List.of(needId)));

        donationId = db.insert("donations",
                new Document("type", "IN_KIND")
                        .append("status", "RECEIVED")
                        .append("itemName", "Blankets")
                        .append("quantity", 100));
    }

    @AfterEach
    void cleanUp() {

        if (donationId != null) {
            db.getCollection("distributions")
                    .deleteMany(Filters.eq("donationId", donationId));

            db.delete("donations", donationId);
        }

        if (needId != null) {
            db.delete("needs", needId);
        }

        if (beneficiaryId != null) {
            db.delete("users", beneficiaryId);
        }
    }

    @Test
    void validDistribution() {

        Distribution distribution = service.distribute(
                beneficiaryId, needId, donationId, 20);

        assertNotNull(distribution.getId());
        assertEquals(20, distribution.getQuantity());
        assertEquals("Blankets", distribution.getItemName());

        Distribution saved =
                new Distribution().read(distribution.getId());

        assertNotNull(saved);
        assertEquals(beneficiaryId, saved.getBeneficiaryId());
        assertEquals(needId, saved.getNeedId());
        assertEquals(donationId, saved.getDonationId());
        assertEquals(20, saved.getQuantity());
    }

    @Test
    void needBecomesFulfilled() {

        service.distribute(
                beneficiaryId, needId, donationId, 20);

        Document need = db.selectById("needs", needId);

        assertEquals("FULFILLED", need.getString("status"));
    }

    @Test
    void availableStockDecreases() {

        assertEquals(100,
                service.getAvailableQuantity(donationId));

        service.distribute(
                beneficiaryId, needId, donationId, 30);

        assertEquals(70,
                service.getAvailableQuantity(donationId));
    }

    @Test
    void insufficientStockRejected() {

        assertThrows(IllegalStateException.class, () ->
                service.distribute(
                        beneficiaryId, needId, donationId, 101));

        assertEquals(100,
                service.getAvailableQuantity(donationId));

        assertEquals("OPEN",
                db.selectById("needs", needId).getString("status"));
    }

    @Test
    void duplicateDistributionRejected() {

        service.distribute(
                beneficiaryId, needId, donationId, 20);

        assertThrows(IllegalStateException.class, () ->
                service.distribute(
                        beneficiaryId, needId, donationId, 10));

        assertEquals(80,
                service.getAvailableQuantity(donationId));
    }

    @Test
    void invalidBeneficiaryRejected() {

        assertThrows(IllegalArgumentException.class, () ->
                service.distribute(
                        "invalid-id", needId, donationId, 10));
    }

    @Test
    void unrelatedNeedRejected() {

        db.update("users", beneficiaryId,
                new Document("needIds", List.of()));

        assertThrows(IllegalArgumentException.class, () ->
                service.distribute(
                        beneficiaryId, needId, donationId, 10));
    }

    @Test
    void moneyDonationRejected() {

        db.update("donations", donationId,
                new Document("type", "MONEY"));

        assertThrows(IllegalArgumentException.class, () ->
                service.distribute(
                        beneficiaryId, needId, donationId, 10));
    }

    @Test
    void pendingDonationRejected() {

        db.update("donations", donationId,
                new Document("status", "PENDING"));

        assertThrows(IllegalStateException.class, () ->
                service.distribute(
                        beneficiaryId, needId, donationId, 10));
    }

    @Test
    void invalidQuantityRejected() {

        assertThrows(IllegalArgumentException.class, () ->
                service.distribute(
                        beneficiaryId, needId, donationId, 0));

        assertThrows(IllegalArgumentException.class, () ->
                service.distribute(
                        beneficiaryId, needId, donationId, -5));
    }

    @Test
void uppercaseIdReturnsSameStock() {

    service.distribute(
            beneficiaryId, needId, donationId, 30);

    assertEquals(70,
            service.getAvailableQuantity(donationId));

    assertEquals(70,
            service.getAvailableQuantity(
                    donationId.toUpperCase()));
}

@Test
void uppercaseIdsAreNormalizedBeforeSaving() {

    Distribution distribution = service.distribute(
            beneficiaryId.toUpperCase(),
            needId.toUpperCase(),
            donationId.toUpperCase(),
            20);

    Distribution saved =
            new Distribution().read(distribution.getId());

    assertNotNull(saved);
    assertEquals(beneficiaryId, saved.getBeneficiaryId());
    assertEquals(needId, saved.getNeedId());
    assertEquals(donationId, saved.getDonationId());

    assertEquals(80,
            service.getAvailableQuantity(donationId));
}

@Test
void uppercaseIdCannotBypassInventoryValidation() {

    service.distribute(
            beneficiaryId, needId, donationId, 30);

    String secondNeedId = db.insert("needs",
            new Document("status", "OPEN")
                    .append("priority", "LOW"));

    try {
        db.update("users", beneficiaryId,
                new Document("needIds",
                        List.of(needId, secondNeedId)));

        IllegalStateException exception =
                assertThrows(IllegalStateException.class, () ->
                        service.distribute(
                                beneficiaryId,
                                secondNeedId,
                                donationId.toUpperCase(),
                                71));

        assertEquals("Insufficient available quantity",
                exception.getMessage());

        assertEquals(70,
                service.getAvailableQuantity(donationId));

        assertEquals("OPEN",
                db.selectById("needs", secondNeedId)
                        .getString("status"));

    } finally {
        db.delete("needs", secondNeedId);
    }
}
}