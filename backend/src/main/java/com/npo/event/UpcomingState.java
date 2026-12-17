package com.npo.event;

import java.util.List;

public class UpcomingState implements EventState {

    @Override 
    public String getName() { 
        return "UPCOMING"; 
    }
    @Override 
    public boolean canRegister() 
    { 
        return true; 
    }
    @Override 
    public boolean canRemind() { 
        return true; 
    }
    @Override 
    public boolean isClosed() { 
        return false; 
    }
    @Override 
    public List<String> nextStatuses() {
         return List.of("ONGOING", "CANCELLED"); 
        }

    @Override
    public void start(Event e) {
        e.transitionTo(new OngoingState());
    }

    @Override
    public void complete(Event e) {
        throw new IllegalStateException("'" + e.getTitle() + "' has not started yet, so it cannot be completed");
    }

    @Override
    public void cancel(Event e) {
        e.transitionTo(new CancelledState());
    }
}
