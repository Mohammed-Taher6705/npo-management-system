package com.npo.facade;

import java.util.List;
import java.util.Map;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.npo.common.DatabaseConnection;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FacadeStatisticsTest {

    private DatabaseConnection db;

    private MongoCollection<Document> users;
    private MongoCollection<Document> donations;
    private MongoCollection<Document> events;
    private MongoCollection<Document> needs;
    private MongoCollection<Document> distributions;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {

        db = mock(DatabaseConnection.class);

        users = mock(MongoCollection.class);
        donations = mock(MongoCollection.class);
        events = mock(MongoCollection.class);
        needs = mock(MongoCollection.class);
        distributions = mock(MongoCollection.class);

        when(db.getCollection("users")).thenReturn(users);
        when(db.getCollection("donations")).thenReturn(donations);
        when(db.getCollection("events")).thenReturn(events);
        when(db.getCollection("needs")).thenReturn(needs);
        when(db.getCollection("distributions"))
                .thenReturn(distributions);
    }

    private NpoFacade createFacade() {

        try (MockedStatic<DatabaseConnection> singleton =
                     mockStatic(DatabaseConnection.class)) {

            singleton.when(DatabaseConnection::getInstance)
                    .thenReturn(db);

            return new NpoFacade();
        }
    }

    @SuppressWarnings("unchecked")
    private void mockDistributions(List<Document> records) {

        FindIterable<Document> iterable =
                mock(FindIterable.class);

        com.mongodb.client.MongoCursor<Document> cursor =
                mock(com.mongodb.client.MongoCursor.class);

        java.util.Iterator<Document> iterator =
                records.iterator();

        when(distributions.find()).thenReturn(iterable);
        when(iterable.iterator()).thenReturn(cursor);

        when(cursor.hasNext())
                .thenAnswer(call -> iterator.hasNext());

        when(cursor.next())
                .thenAnswer(call -> iterator.next());
    }

    @Test
    void dashboardReturnsCorrectStatistics() {

        when(users.countDocuments()).thenReturn(10L);

        when(users.countDocuments(Filters.eq("role", "DONOR")))
                .thenReturn(4L);

        when(users.countDocuments(Filters.eq("role", "VOLUNTEER")))
                .thenReturn(3L);

        when(users.countDocuments(Filters.eq("role", "BENEFICIARY")))
                .thenReturn(2L);

        when(donations.countDocuments()).thenReturn(8L);

        when(donations.countDocuments(Filters.eq("type", "MONEY")))
                .thenReturn(5L);

        when(donations.countDocuments(Filters.eq("type", "IN_KIND")))
                .thenReturn(3L);

        when(events.countDocuments()).thenReturn(2L);
        when(needs.countDocuments()).thenReturn(6L);

        when(needs.countDocuments(Filters.eq("status", "FULFILLED")))
                .thenReturn(4L);

        when(needs.countDocuments(Filters.eq("status", "OPEN")))
                .thenReturn(2L);

        when(distributions.countDocuments()).thenReturn(4L);

        Map<String, Object> stats =
                createFacade().getDashboardStats();

        assertEquals(10L, stats.get("totalUsers"));
        assertEquals(4L, stats.get("totalDonors"));
        assertEquals(3L, stats.get("totalVolunteers"));
        assertEquals(2L, stats.get("totalBeneficiaries"));
        assertEquals(8L, stats.get("totalDonations"));
        assertEquals(5L, stats.get("moneyDonations"));
        assertEquals(3L, stats.get("inKindDonations"));
        assertEquals(2L, stats.get("totalEvents"));
        assertEquals(6L, stats.get("totalNeeds"));
        assertEquals(4L, stats.get("fulfilledNeeds"));
        assertEquals(2L, stats.get("openNeeds"));
        assertEquals(4L, stats.get("totalDistributions"));
    }

    @Test
    void impactReportCalculatesFulfillmentRate() {

        when(needs.countDocuments()).thenReturn(3L);

        when(needs.countDocuments(Filters.eq("status", "FULFILLED")))
                .thenReturn(2L);

        when(needs.countDocuments(Filters.eq("status", "OPEN")))
                .thenReturn(1L);

        mockDistributions(List.of());

        Map<String, Object> report =
                createFacade().getImpactReport();

        assertEquals(3L, report.get("totalNeeds"));
        assertEquals(2L, report.get("fulfilledNeeds"));
        assertEquals(1L, report.get("openNeeds"));
        assertEquals(66.67, report.get("fulfillmentRate"));
    }

    @Test
    void impactReportHandlesEmptyDatabase() {

        mockDistributions(List.of());

        Map<String, Object> report =
                createFacade().getImpactReport();

        assertEquals(0L, report.get("totalNeeds"));
        assertEquals(0.0, report.get("fulfillmentRate"));
        assertEquals(0L, report.get("totalItemsDistributed"));
        assertEquals(0L, report.get("totalDistributions"));
        assertEquals(0, report.get("familiesServed"));
    }

    @Test
    void impactReportCountsItemsAndUniqueFamilies() {

        mockDistributions(List.of(
                new Document("beneficiaryId", "family-1")
                        .append("quantity", 5),

                new Document("beneficiaryId", "family-1")
                        .append("quantity", 3),

                new Document("beneficiaryId", "family-2")
                        .append("quantity", 7)
        ));

        Map<String, Object> report =
                createFacade().getImpactReport();

        assertEquals(15L, report.get("totalItemsDistributed"));
        assertEquals(3L, report.get("totalDistributions"));
        assertEquals(2, report.get("familiesServed"));
    }
}