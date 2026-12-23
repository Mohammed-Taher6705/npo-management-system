package com.npo.command;

import org.bson.Document;

import com.npo.common.DatabaseConnection;
import com.npo.distribution.Distribution;
import com.npo.distribution.DistributionService;

public class DistributeResource implements Command {

    private DistributionService service;       // the Receiver
    private String beneficiaryId;
    private String needId;
    private String donationId;
    private int quantity;

    private Distribution distribution;
    private String description;

    public DistributeResource(DistributionService service, String beneficiaryId, String needId,
                              String donationId, int quantity) {
        this.service = service;
        this.beneficiaryId = beneficiaryId;
        this.needId = needId;
        this.donationId = donationId;
        this.quantity = quantity;
    }

    /** The record execute() created. */
    public Distribution getDistribution() {
        return distribution;
    }

    @Override
    public void execute() {

        // all the checks (stock, open need, received donation) are in the service
        distribution = service.distribute(beneficiaryId, needId, donationId, quantity);

        Document beneficiary = DatabaseConnection.getInstance()
                .selectById("users", distribution.getBeneficiaryId());
        description = "Distributed " + distribution.getQuantity() + " x " + distribution.getItemName()
                + " to " + beneficiary.getString("name");
    }

    @Override
    public void undo() {

        if (distribution == null) {
            throw new IllegalStateException("No distribution action to undo");
        }

        service.cancel(distribution.getId());
        distribution = null;
    }

    @Override
    public String describe() {
        return description;
    }
}
