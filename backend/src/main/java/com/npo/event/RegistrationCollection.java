package com.npo.event;

import java.util.ArrayList;
import java.util.List;

import com.npo.common.CollectionIterator;
import com.npo.common.IAggregate;
import com.npo.common.IIterator;

public class RegistrationCollection implements IAggregate<Registration> {
    private final List<Registration> items = new ArrayList<>();

    @Override
    public IIterator<Registration> createIterator() {
        return new CollectionIterator<>(items);
    }

    @Override
    public int size() {
        return items.size();
    }

    public void add(Registration r) {
        items.add(r);
    }

    public Registration find(String userId) {
        IIterator<Registration> it = createIterator();
        while (it.hasNext()) {
            Registration r = it.next();
            if (r.getAttendee().getId().equals(userId)) {
                return r;
            }
        }
        return null;
    }

    public boolean contains(String userId) {
        return find(userId) != null;
    }

    public Registration remove(String userId) {
        Registration r = find(userId);
        if (r != null) {
            items.remove(r);
        }
        return r;
    }
}
