package com.npo.event;

import java.util.Date;
import java.util.concurrent.TimeUnit;

import org.bson.Document;

import com.npo.common.DatabaseConnection;

/**
 * Extra feature: a reminder sent to every attendee of an upcoming event.
 * The attendees are reached through the event's observers (Observer pattern),
 * and each reminder is saved in the "event_reminders" collection.
 */
public class EventReminder {
    private String id;
    private Event event;
    private Date sendDate;
    private long daysBefore;
    private String message;
    private int recipients;
    private String status = "PENDING";

    public EventReminder(Event event, String message) {
        this.event = event;
        this.message = message == null ? "" : message.trim();
    }

    /** Sends the reminder to all attendees, then saves it. Throws if the event state does not allow it. */
    public void sendToAll() {
        recipients = event.remind(message);       // State decides; Observer delivers
        sendDate = new Date();
        long ms = event.getDate().getTime() - sendDate.getTime();
        daysBefore = Math.max(0, TimeUnit.MILLISECONDS.toDays(ms));
        status = "SENT";
        create();
    }

    public void create() {
        id = DatabaseConnection.getInstance().insert("event_reminders", toDocument());
    }

    public Document toDocument() {
        return new Document("eventId", event.getId())
                .append("eventTitle", event.getTitle())
                .append("sendDate", sendDate)
                .append("daysBefore", daysBefore)
                .append("message", message)
                .append("recipients", recipients)
                .append("status", status);
    }

    public String getId() { return id; }
    public Event getEvent() { return event; }
    public Date getSendDate() { return sendDate; }
    public long getDaysBefore() { return daysBefore; }
    public String getMessage() { return message; }
    public int getRecipients() { return recipients; }
    public String getStatus() { return status; }
}
