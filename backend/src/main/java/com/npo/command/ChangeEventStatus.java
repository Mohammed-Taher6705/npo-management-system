package com.npo.command;

import com.npo.event.Event;

public class ChangeEventStatus implements Command {

    private Event event;
    private String previousStatus;
    private String newStatus;

    public ChangeEventStatus(Event event, String newStatus) {
        this.event = event;
        this.newStatus = newStatus;
    }

    @Override
    public void execute() {
        previousStatus = event.getStatus();
        event.changeStatus(newStatus);
    }

    @Override
    public void undo() {
        // read the event again: saving the old copy would lose what happened to it since
        Event current = new Event().read(event.getId());

        if (current == null) {
            throw new IllegalStateException("Event '" + event.getTitle() + "' was deleted, so this cannot be undone");
        }
        if (!current.getStatus().equals(newStatus)) {
            throw new IllegalStateException("Event '" + event.getTitle() + "' is now " + current.getStatus()
                    + ", so this cannot be undone");
        }
        current.restoreStatus(previousStatus);
    }

    @Override
    public String describe() {
        return "Changed event '" + event.getTitle() + "' from " + previousStatus + " to " + newStatus;
    }
}
