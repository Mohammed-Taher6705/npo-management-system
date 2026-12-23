package com.npo.command;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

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
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Volunteer already assigned to this task");
            }
        }

        if (!task.assignVolunteer(volunteer)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Volunteer is unavailable on the task's date");
        }
    }

    @Override
    public void undo() {
        // read the task again, so later changes to its date or place are kept
        VolunteerTask current = new VolunteerTask().read(task.getId());

        if (current == null) {
            throw new IllegalStateException("Task '" + task.getTitle() + "' was deleted, so this cannot be undone");
        }
        current.removeVolunteer(volunteer);
    }

    @Override
    public String describe() {
        return "Assigned " + volunteer.getName() + " to task '" + task.getTitle() + "'";
    }
}
