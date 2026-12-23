package com.npo.command;

import com.npo.volunteer.VolunteerTask;
import com.npo.user.Volunteer;

public class AssignVolunteer implements Command {

    private VolunteerTask task;
    private Volunteer volunteer;

    public AssignVolunteer(VolunteerTask task, Volunteer volunteer) {
        this.task = task;
        this.volunteer = volunteer;
    }

    /** The task as execute() saved it. */
    public VolunteerTask getTask() {
        return task;
    }

    @Override
    public void execute() {

        // read it again inside the invoker's turn: another request may have saved it meanwhile
        VolunteerTask current = new VolunteerTask().read(task.getId());
        if (current == null) {
            throw new IllegalStateException("Task '" + task.getTitle() + "' was deleted");
        }
        task = current;

        if (isAssignedTo(task)) {
            throw new IllegalStateException("Volunteer already assigned to this task");
        }

        // the volunteer's skills may have changed since the request started
        volunteer = new Volunteer().read(volunteer.getId());
        if (volunteer == null) {
            throw new IllegalStateException("The volunteer's account was deleted");
        }
        if (!task.isQualified(volunteer)) {
            throw new IllegalStateException(volunteer.getName() + " does not have the required skill: "
                    + task.getRequiredSkill().getName());
        }

        if (!task.assignVolunteer(volunteer)) {
            throw new IllegalStateException("Volunteer is unavailable on the task's date");
        }
    }

    @Override
    public void undo() {
        // read the task again, so later changes to its date or place are kept
        VolunteerTask current = new VolunteerTask().read(task.getId());

        if (current == null) {
            throw new IllegalStateException("Task '" + task.getTitle() + "' was deleted, so this cannot be undone");
        }
        if (!isAssignedTo(current)) {
            throw new IllegalStateException(volunteer.getName() + " is no longer assigned to task '"
                    + task.getTitle() + "', so this cannot be undone");
        }
        current.removeVolunteer(volunteer);
    }

    private boolean isAssignedTo(VolunteerTask t) {
        for (Volunteer v : t.getAssignees()) {
            if (v.getId().equals(volunteer.getId())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String describe() {
        return "Assigned " + volunteer.getName() + " to task '" + task.getTitle() + "'";
    }
}
