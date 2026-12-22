
package com.npo.command;

import com.npo.event.Event;

public class ChangeEventStatus implements Command {

    private Event event;
    private String previousStatus;
    private String newStatus;

    public ChangeEventStatus(Event event, String newStatus) {
        this.event = event;
        this.previousStatus = event.getStatus();
        this.newStatus = newStatus;
    }

    @Override
    public void execute() {
        event.changeStatus(newStatus);
    }

    @Override
    public void undo() {
        event.restoreStatus(previousStatus);
    }
}
