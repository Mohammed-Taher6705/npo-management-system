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

    /** The event as execute() saved it. */
    public Event getEvent() {
        return event;
    }

    @Override
    public void execute() {
        // read it again inside the invoker's turn: another request may have saved it meanwhile
        Event current = new Event().read(event.getId());
        if (current == null) {
            throw new IllegalStateException("Event '" + event.getTitle() + "' was deleted");
        }
        event = current;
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
