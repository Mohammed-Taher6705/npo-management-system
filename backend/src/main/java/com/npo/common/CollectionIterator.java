package com.npo.common;

import java.util.List;
import java.util.NoSuchElementException;

public class CollectionIterator<T> implements IIterator<T> {
   private final List<T> items;
   private int position = 0;

   public CollectionIterator(List<T> items) {
       this.items = items;
   }

   @Override
   public boolean hasNext() {
       return position < items.size();
   }

    @Override
    public T next() {
        if (!hasNext()) {
            throw new NoSuchElementException("No more items");
        }
        return items.get(position++);
    }
}