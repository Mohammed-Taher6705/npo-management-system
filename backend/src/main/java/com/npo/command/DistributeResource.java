
package com.npo.command;

import com.npo.beneficiary.Need;

public class DistributeResource implements Command {

    private Need need;
    private String previousStatus;

    public DistributeResource(Need need) {
        this.need = need;
    }

    @Override
    public void execute() {

        if (need == null) {
            throw new IllegalArgumentException("Need cannot be null");
        }

        if (!"OPEN".equals(need.getStatus())) {
            throw new IllegalStateException("Need is already fulfilled");
        }

        // Save the original status for undo.
        previousStatus = need.getStatus();

        // Mark the need as fulfilled.
        need.setStatus("FULFILLED");
        need.edit();
    }

    @Override
    public void undo() {

        if (previousStatus == null) {
            throw new IllegalStateException("No distribution action to undo");
        }

        // Restore the previous status.
        need.setStatus(previousStatus);
        need.edit();

        previousStatus = null;
    }
}

