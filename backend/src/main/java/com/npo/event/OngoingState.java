package com.npo.event;

import java.util.List;

public class OngoingState implements EventState {

    @Override 
    public String getName() { 
        return "ONGOING"; 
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
        return false; 
    }
    @Override 
    public List<String> nextStatuses() { 
        return List.of("COMPLETED", "CANCELLED"); 
    }

    @Override
    public void start(Event e) {
        throw new IllegalStateException("'" + e.getTitle() + "' is already ongoing");
    }

    @Override
    public void complete(Event e) {
        e.transitionTo(new CompletedState());
    }

    @Override
    public void cancel(Event e) {
        e.transitionTo(new CancelledState());
    }
}
