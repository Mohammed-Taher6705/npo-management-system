package com.npo.event;

import java.util.ArrayList;
import java.util.List;

import com.npo.common.CollectionIterator;
import com.npo.common.IAggregate;
import com.npo.common.IIterator;

public class WaitingListCollection implements IAggregate<Registration> {
    private final List<Registration> queue = new ArrayList<>();

    @Override
    public IIterator<Registration> createIterator() {
        return new CollectionIterator<>(queue);
    }

    @Override
    public int size() {
        return queue.size();
    }

    public boolean isEmpty() {
        return queue.isEmpty();
    }

    public int enqueue(Registration r) {
        queue.add(r);
        return queue.size();
    }

    public Registration dequeue() {
        return queue.isEmpty() ? null : queue.remove(0);
    }

    public boolean contains(String userId) {
        IIterator<Registration> it = createIterator();
        while (it.hasNext()) {
            if (it.next().getAttendee().getId().equals(userId)) {
                return true;
            }
        }
        return false;
    }

    public void remove(String userId) {
        IIterator<Registration> it = createIterator();
        while (it.hasNext()) {
            Registration r = it.next();
            if (r.getAttendee().getId().equals(userId)) {
                queue.remove(r);
                return;
            }
        }
    }

}