package com.npo.common;

public interface IAggregate<T> {
    IIterator<T> createIterator();
    int size();
}
