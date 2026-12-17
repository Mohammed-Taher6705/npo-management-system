package com.npo.event;

import java.util.List;

public class CancelledState implements EventState {

    @Override 
    public String getName() { 
        return "CANCELLED"; 
    }

    @Override 
    public boolean canRegister() { 
        return false; 
    }
    @Override 
    public boolean canRemind() { 
        return false; 
    }
    @Override 
    public boolean isClosed() { 
        return true; 
    }
    @Override 
    public List<String> nextStatuses() { 
        return List.of();
     }

    @Override
    public void start(Event e) {
        throw new IllegalStateException("'" + e.getTitle() + "' is cancelled and cannot start");
    }

    @Override
    public void complete(Event e) {
        throw new IllegalStateException("'" + e.getTitle() + "' is cancelled and cannot be completed");
    }

    @Override
    public void cancel(Event e) {
        throw new IllegalStateException("'" + e.getTitle() + "' is already cancelled");
    }
}
