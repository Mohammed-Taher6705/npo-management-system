package com.npo.event;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.bson.Document;

import com.npo.common.CollectionIterator;
import com.npo.common.DatabaseConnection;
import com.npo.common.IIterator;
import com.npo.common.IObserver;
import com.npo.common.ISubject;
import com.npo.ticket.ITicket;
import com.npo.user.User;

/**
 * Observer pattern: the Subject. Registered attendees are observers.
 * State pattern: the Context. The current EventState decides what is allowed.
 * Iterator pattern: registrations and the waiting list are aggregates walked with IIterator.
 */
public class Event implements ISubject {
    private String id;
    private String title;
    private String eventType;   // "FUNDRAISER", "WORKSHOP"
    private Date date;
    private String location;
    private int capacity;
    private EventState state;                                              // State pattern
    private RegistrationCollection registrations = new RegistrationCollection();   // Iterator pattern
    private WaitingListCollection waitingList = new WaitingListCollection();       // client requirement
    private List<IObserver> observers = new ArrayList<>();
    private String lastChange = "";                                        // text sent to observers

    public Event() {
    }

    public Event(String title, String eventType, Date date, String location, int capacity) {
        this.title = title;
        this.eventType = eventType;
        this.date = date;
        this.location = location;
        this.capacity = capacity;
        this.state = new UpcomingState();
    }

    public void create() {
        id = DatabaseConnection.getInstance().insert("events", toDocument());
    }

    public Event read(String id) {
        Document doc = DatabaseConnection.getInstance().selectById("events", id);
        if (doc == null) {
            return null;
        }
        this.id = id;
        this.title = doc.getString("title");
        this.eventType = doc.getString("eventType");
        this.date = doc.getDate("date");
        this.location = doc.getString("location");
        this.capacity = doc.getInteger("capacity");
        this.state = EventState.fromName(doc.getString("status"));

        waitingList = new WaitingListCollection();
        List<Document> waitDocs = doc.getList("waitingList", Document.class);
        if (waitDocs != null) {                       // old events have no waitingList
            for (Document w : waitDocs) {
                Registration r = new Registration();
                r.load(w);
                if (r.hasAttendee()) {            // skip deleted accounts
                    waitingList.enqueue(r);
                }
            }
        }

        registrations = new RegistrationCollection();
        observers = new ArrayList<>();
        List<Document> regDocs = doc.getList("registrations", Document.class);
        if (regDocs != null) {
            for (Document regDoc : regDocs) {
                Registration r = new Registration();
                r.load(regDoc);
                if (r.hasAttendee()) {            // skip deleted accounts
                    registrations.add(r);
                    attach(r.getAttendee());      // every attendee observes the event
                }
            }
        }
        return this;
    }

    public void edit() {
        DatabaseConnection.getInstance().update("events", id, toDocument());
    }

    public void delete() {
        if (!state.isClosed()) {
            state.cancel(this);                   // attendees are told before it disappears
        }
        DatabaseConnection.getInstance().delete("events", id);
    }

    // returns false if the state does not allow registration, the event is full, or the user is already registered
    public boolean register(User u, ITicket t) {
        if (!state.canRegister() || isFull() || registrations.contains(u.getId())) {
            return false;
        }
        registrations.add(new Registration(u, t));
        attach(u);
        edit();
        lastChange = "You are registered for '" + title + "' on " + day(date)
                + " (" + t.getDescription() + ", " + t.getPrice() + ")";
        u.update(this);                       // tell only the new attendee
        return true;
    }

    public void cancelRegistration(User u) {
        requireOpen();
        Registration removed = registrations.remove(u.getId());
        if (removed != null) {
            detach(removed.getAttendee());
        }
        edit();
        promoteFromWaitingList();             // free spot goes to the first one waiting
    }

    public List<User> getAttendees() {
        List<User> attendees = new ArrayList<>();
        IIterator<Registration> it = registrations.createIterator();
        while (it.hasNext()) {
            attendees.add(it.next().getAttendee());
        }
        return attendees;
    }

    /** Edits the event; attendees are notified when the date or the location changes. */
    public void changeDetails(String newTitle, Date newDate, String newLocation, int newCapacity) {
        requireOpen();
        boolean moved = !newDate.equals(date) || !newLocation.equals(location);
        title = newTitle;
        date = newDate;
        location = newLocation;
        setCapacity(newCapacity);             // may move people in from the waiting list
        edit();
        if (moved) {
            lastChange = "Event '" + title + "' changed: now on " + day(date) + " at " + location;
            notifyObservers();
        }
    }

    // ----- State pattern -----

    /** A completed or cancelled event is history: nothing about it can change. */
    private void requireOpen() {
        if (state.isClosed()) {
            throw new IllegalStateException("'" + title + "' is " + getStatus() + " and cannot be changed");
        }
    }

    /** Asks the current state to move to the requested status; invalid moves throw IllegalStateException. */
    public void changeStatus(String target) {
        if ("ONGOING".equals(target)) {
            state.start(this);
        } else if ("COMPLETED".equals(target)) {
            state.complete(this);
        } else if ("CANCELLED".equals(target)) {
            state.cancel(this);
        } else {
            throw new IllegalStateException("'" + title + "' cannot move from " + getStatus() + " to " + target);
        }
    }

    /** Called only by the state objects: switch state, save, and notify every attendee. */
    void transitionTo(EventState next) {
        state = next;
        edit();
        lastChange = "Event '" + title + "' is now " + state.getName();
        notifyObservers();
    }

    /** Undo of a status change (Command): puts back a status the normal moves cannot return to. */
    public void restoreStatus(String previousStatus) {
        EventState previous = EventState.fromName(previousStatus);
        if (!previous.getName().equals(previousStatus)) {
            throw new IllegalArgumentException("Unknown event status: " + previousStatus);
        }
        transitionTo(previous);
    }

    // ----- Extra: event reminder -----

    /** Sends a reminder to every registered attendee. Returns how many were reminded. */
    public int remind(String note) {
        if (!state.canRemind()) {
            throw new IllegalStateException("Reminders can only be sent for upcoming events ('"
                    + title + "' is " + getStatus() + ")");
        }
        lastChange = "Reminder: '" + title + "' is on " + day(date) + " at " + location
                + (note == null || note.isBlank() ? "" : ". " + note.trim());
        notifyObservers();
        return registrations.size();
    }

    // ----- client requirement: attendance -----
    public boolean markAttended(String userId) {
        Registration r = registrations.find(userId);
        if (r == null) {
            return false;
        }
        r.markAttended();
        edit();
        return true;
    }

    // ----- client requirement: waiting list -----
    public boolean isFull() {
        return registrations.size() >= capacity;
    }

    public boolean joinWaitingList(User u, ITicket t) {
        if (!state.canRegister() || !isFull() || registrations.contains(u.getId()) || waitingList.contains(u.getId())) {
            return false;
        }
        int position = waitingList.enqueue(new Registration(u, t));
        edit();
        lastChange = "'" + title + "' is full. You are number " + position + " on the waiting list.";
        u.update(this);
        return true;
    }

    public void leaveWaitingList(User u) {
        requireOpen();
        waitingList.remove(u.getId());
        edit();
    }

    public List<User> getWaitingList() {
        List<User> users = new ArrayList<>();
        IIterator<Registration> it = waitingList.createIterator();
        while (it.hasNext()) {
            users.add(it.next().getAttendee());
        }
        return users;
    }

    /** Moves the first person waiting into the free seat (if the state still allows registration). */
    private void promoteFromWaitingList() {
        if (!state.canRegister() || isFull() || waitingList.isEmpty()) {
            return;
        }
        Registration first = waitingList.dequeue();
        registrations.add(first);
        attach(first.getAttendee());
        edit();
        lastChange = "A spot opened: you are now registered for '" + title + "' on " + day(date);
        first.getAttendee().update(this);
    }

    /** The date as people read it: 2027-02-15. */
    private static String day(Date d) {
        return String.format("%tF", d);
    }

    // ----- Observer pattern (ISubject) -----
    @Override
    public void attach(IObserver o) {
        observers.add(o);
    }

    @Override
    public void detach(IObserver o) {
        observers.remove(o);
    }

    @Override
    public void notifyObservers() {
        IIterator<IObserver> it = new CollectionIterator<>(observers);    // Iterator pattern
        while (it.hasNext()) {
            it.next().update(this);
        }
    }

    @Override
    public String getUpdateMessage() {
        return lastChange;
    }

    // ----- getters / setters -----
    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getEventType() { return eventType; }
    public Date getDate() { return date; }
    public String getLocation() { return location; }
    public int getCapacity() { return capacity; }
    public String getStatus() { return state.getName(); }
    public EventState getState() { return state; }
    public RegistrationCollection getRegistrations() { return registrations; }

    public void setTitle(String title) { this.title = title; }
    public void setDate(Date date) { this.date = date; }
    public void setLocation(String location) { this.location = location; }

    public void setCapacity(int capacity) {
        this.capacity = capacity;
        while (!isFull() && !waitingList.isEmpty() && state.canRegister()) {
            promoteFromWaitingList();         // more seats -> people waiting get them
        }
    }

    private Document toDocument() {
        List<Document> regDocs = new ArrayList<>();
        IIterator<Registration> regs = registrations.createIterator();
        while (regs.hasNext()) {
            regDocs.add(regs.next().toDocument());
        }
        List<Document> waitDocs = new ArrayList<>();
        IIterator<Registration> waits = waitingList.createIterator();
        while (waits.hasNext()) {
            waitDocs.add(waits.next().toDocument());
        }
        return new Document("title", title)
                .append("eventType", eventType)
                .append("date", date)
                .append("location", location)
                .append("capacity", capacity)
                .append("status", state.getName())
                .append("registrations", regDocs)
                .append("waitingList", waitDocs);
    }
}
