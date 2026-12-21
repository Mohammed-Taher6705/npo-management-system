package com.npo.distribution;

import java.util.Date;
import org.bson.Document;
import com.npo.common.DatabaseConnection;

public class Distribution {

    private String id;
    private String beneficiaryId;
    private String needId;
    private String donationId;
    private String itemName;
    private int quantity;
    private Date distributedAt;

    public Distribution() {
    }

    public Distribution(String beneficiaryId, String needId,
                        String donationId, String itemName,
                        int quantity) {

        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Quantity must be greater than zero");
        }

        this.beneficiaryId = beneficiaryId;
        this.needId = needId;
        this.donationId = donationId;
        this.itemName = itemName;
        this.quantity = quantity;
        this.distributedAt = new Date();
    }

    public void create() {
        Document data = new Document("beneficiaryId", beneficiaryId)
                .append("needId", needId)
                .append("donationId", donationId)
                .append("itemName", itemName)
                .append("quantity", quantity)
                .append("distributedAt", distributedAt);

        id = DatabaseConnection.getInstance()
                .insert("distributions", data);
    }

    public Distribution read(String id) {
        Document doc = DatabaseConnection.getInstance()
                .selectById("distributions", id);

        if (doc == null) {
            return null;
        }

        this.id = id;
        this.beneficiaryId = doc.getString("beneficiaryId");
        this.needId = doc.getString("needId");
        this.donationId = doc.getString("donationId");
        this.itemName = doc.getString("itemName");
        this.quantity = doc.getInteger("quantity");
        this.distributedAt = doc.getDate("distributedAt");

        return this;
    }

    public String getId() { return id; }

    public String getBeneficiaryId() { return beneficiaryId; }

    public String getNeedId() { return needId; }

    public String getDonationId() { return donationId; }

    public String getItemName() { return itemName; }

    public int getQuantity() { return quantity; }

    public Date getDistributedAt() { return distributedAt; }
}