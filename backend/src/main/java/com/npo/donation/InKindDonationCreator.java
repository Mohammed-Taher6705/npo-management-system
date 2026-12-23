package com.npo.donation;

import com.npo.lookup.ItemCategory;
import com.npo.user.Donor;

public class InKindDonationCreator extends DonationCreator {
    private String itemName;
    private int quantity;
    private double estimatedValue;
    private ItemCategory category;        // null = no category chosen

    public InKindDonationCreator(String itemName, int quantity, double estimatedValue) {
        this(itemName, quantity, estimatedValue, null);
    }

    public InKindDonationCreator(String itemName, int quantity, double estimatedValue, ItemCategory category) {
        this.itemName = itemName;
        this.quantity = quantity;
        this.estimatedValue = estimatedValue;
        this.category = category;
    }

    @Override
    public Donation createDonation(Donor donor) {
        InKindDonation donation = new InKindDonation(donor, itemName, quantity, estimatedValue);
        donation.setCategory(category);
        return donation;
    }
}
