package com.npo.event;

import java.util.List;

public class CompletedState implements EventState {

    @Override 
    public String getName() { 
        return "COMPLETED"; 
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
        throw new IllegalStateException("'" + e.getTitle() + "' is completed and cannot start again");
    }

    @Override
    public void complete(Event e) {
        throw new IllegalStateException("'" + e.getTitle() + "' is already completed");
    }

    @Override
    public void cancel(Event e) {
        throw new IllegalStateException("'" + e.getTitle() + "' is completed and cannot be cancelled");
    }
}
