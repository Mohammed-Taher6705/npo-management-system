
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

    @Override
    public void execute() {

        for (Volunteer v : task.getAssignees()) {
            if (v.getId().equals(volunteer.getId())) {
                throw new IllegalStateException("Volunteer already assigned");
            }
        }

        if (!task.assignVolunteer(volunteer)) {
            throw new IllegalStateException("Volunteer is unavailable");
        }
    }

    @Override
    public void undo() {
        task.removeVolunteer(volunteer);
    }
}
