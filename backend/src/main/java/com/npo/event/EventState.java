package com.npo.event;

import java.util.List;

public interface EventState {
    String getName();
    boolean canRegister();          // register, join the waiting list, promote from the waiting list
    boolean canRemind();            // send a reminder to the attendees
    boolean isClosed();             // no more changes (completed or cancelled)
    List<String> nextStatuses();    // statuses this state can move to (used by the UI)
    void start(Event e);            // -> ONGOING
    void complete(Event e);         // -> COMPLETED
    void cancel(Event e);           // -> CANCELLED

    static EventState fromName(String name) {
        if ("ONGOING".equals(name)) {
            return new OngoingState();
        } else if ("COMPLETED".equals(name)) {
            return new CompletedState();
        } else if ("CANCELLED".equals(name)) {
            return new CancelledState();
        }
        return new UpcomingState();          
    }
}
