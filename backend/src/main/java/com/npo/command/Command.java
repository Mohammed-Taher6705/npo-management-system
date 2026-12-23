package com.npo.command;

public interface Command {

    void execute();

    void undo();

    /** One line for the history table. */
    String describe();

}
