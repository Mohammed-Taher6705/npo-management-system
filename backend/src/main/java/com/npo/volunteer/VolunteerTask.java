package com.npo.volunteer;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.bson.Document;

import com.npo.common.DatabaseConnection;
import com.npo.common.IObserver;
import com.npo.common.ISubject;
import com.npo.event.Event;
import com.npo.lookup.Skill;
import com.npo.user.Volunteer;

/**
 * Observer pattern: the Subject.
 * Assigned volunteers are observers; they are notified whenever the task changes.
 */
public class VolunteerTask implements ISubject {
    private String id;
    private String title;
    private Date date;
    private String location;
    private Event event;                                      // optional: the event this task belongs to
    private Skill requiredSkill;                              // optional: only volunteers with it qualify
    private List<Volunteer> assignees = new ArrayList<>();
    private List<IObserver> observers = new ArrayList<>();   // not saved; rebuilt from assignees
    private String lastChange = "";                           // text sent to observers

    public VolunteerTask() {
    }

    public VolunteerTask(String title, Date date, String location) {
        this.title = title;
        this.date = date;
        this.location = location;
    }

    // ----- CRUD -----
    public void create() {
        id = DatabaseConnection.getInstance().insert("volunteerTasks", toDocument());
    }

    public VolunteerTask read(String id) {
        Document doc = DatabaseConnection.getInstance().selectById("volunteerTasks", id);
        if (doc == null) {
            return null;
        }
        this.id = id;
        this.title = doc.getString("title");
        this.date = doc.getDate("date");
        this.location = doc.getString("location");

        String eventId = doc.getString("eventId");            // null on tasks without an event
        this.event = eventId == null ? null : new Event().read(eventId);          // null again if it was deleted
        String skillId = doc.getString("requiredSkillId");
        Skill skill = new Skill();
        this.requiredSkill = skillId == null || skill.read(skillId) == null ? null : skill;

        assignees = new ArrayList<>();
        observers = new ArrayList<>();
        List<String> volunteerIds = doc.getList("volunteerIds", String.class);
        for (String volunteerId : volunteerIds) {
            Volunteer v = new Volunteer();
            if (volunteerId == null || v.read(volunteerId) == null) {
                continue;                 // the volunteer's account was deleted
            }
            assignees.add(v);
            attach(v);                    // every assignee observes the task
        }
        return this;
    }

    public void edit() {
        DatabaseConnection.getInstance().update("volunteerTasks", id, toDocument());
    }

    public void delete() {
        lastChange = "Task '" + title + "' was cancelled";
        notifyObservers();
        DatabaseConnection.getInstance().delete("volunteerTasks", id);
    }

    // ----- assignments -----
    public boolean assignVolunteer(Volunteer v) {
        if (!v.isAvailableOn(date) || !isQualified(v)) {
            return false;
        }
        assignees.add(v);
        attach(v);
        edit();
        lastChange = "You were assigned to task '" + title + "' on " + day(date) + " at " + location;
        v.update(this);
        return true;
    }

    /** A task that needs a skill is only for volunteers who have it. */
    public boolean isQualified(Volunteer v) {
        return requiredSkill == null || v.hasSkill(requiredSkill);
    }

    public void removeVolunteer(Volunteer v) {
        for (int i = 0; i < assignees.size(); i++) {
            if (assignees.get(i).getId().equals(v.getId())) {
                detach(assignees.get(i));
                assignees.remove(i);
                break;
            }
        }
        edit();
    }

    public List<Volunteer> getAssignees() {
        return assignees;
    }

    // ----- changes that notify all assignees -----
    public void changeDate(Date newDate) {
        for (Volunteer v : assignees) {   // client requirement: nobody works on an unavailable date
            if (!v.isAvailableOn(newDate)) {
                throw new IllegalStateException(v.getName() + " is unavailable on the new date");
            }
        }
        date = newDate;
        edit();
        lastChange = "Task '" + title + "' moved to " + day(date);
        notifyObservers();
    }

    public void changeLocation(String newLocation) {
        location = newLocation;
        edit();
        lastChange = "Task '" + title + "' moved to " + location;
        notifyObservers();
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
        for (IObserver o : observers) {
            o.update(this);
        }
    }

    @Override
    public String getUpdateMessage() {
        return lastChange;
    }

    // ----- getters -----
    public String getId() { return id; }
    public String getTitle() { return title; }
    public Date getDate() { return date; }
    public String getLocation() { return location; }
    public Event getEvent() { return event; }
    public Skill getRequiredSkill() { return requiredSkill; }

    public void setEvent(Event event) { this.event = event; }
    public void setRequiredSkill(Skill requiredSkill) { this.requiredSkill = requiredSkill; }

    // fields saved to MongoDB (volunteers as a list of ids)
    private Document toDocument() {
        List<String> volunteerIds = new ArrayList<>();
        for (Volunteer v : assignees) {
            volunteerIds.add(v.getId());
        }
        return new Document("title", title)
                .append("date", date)
                .append("location", location)
                .append("eventId", event == null ? null : event.getId())
                .append("requiredSkillId", requiredSkill == null ? null : requiredSkill.getId())
                .append("volunteerIds", volunteerIds);
    }
}
