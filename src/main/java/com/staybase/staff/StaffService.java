package com.staybase.staff;

import com.staybase.hotel.Hotel;
import com.staybase.hotel.HotelRepository;
import com.staybase.shared.Choice;
import com.staybase.shared.NotFoundException;
import com.staybase.shared.RuleException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Employee records, shifts, tasks and evaluations. The accounts themselves are in {@code AccountService}. */
@Service
public class StaffService {

    private static final int WEEKS_AHEAD = 2;

    private final StaffRepository staff;
    private final HotelRepository hotels;

    StaffService(StaffRepository staff, HotelRepository hotels) {
        this.staff = staff;
        this.hotels = hotels;
    }

    @Transactional(readOnly = true)
    public EmployeeRecord employee(long id) {
        return staff.employee(id).orElseThrow(NotFoundException::new);
    }

    @Transactional
    public void save(long id, EmployeeForm form) {
        employee(id);
        Hotel hotel = hotels.get();
        LocalDate birth = form.getBirthDate();
        if (birth != null && !birth.isBefore(hotel.today())) {
            throw new RuleException("birthDate", "employee.birth.future");
        }
        if (birth != null && !birth.isBefore(form.getHiredOn())) {
            throw new RuleException("hiredOn", "employee.hired.early");
        }
        if (form.getMonthlySalary() != null
                && form.getMonthlySalary().stripTrailingZeros().scale() > hotel.moneyDigits()) {
            throw new RuleException("monthlySalary", "employee.salary.invalid");
        }
        staff.update(id, form);
    }

    @Transactional(readOnly = true)
    public List<Choice> activeEmployees() {
        return staff.active();
    }

    @Transactional(readOnly = true)
    public Schedule schedule(Week week) {
        return new Schedule(week, staff.shifts(week.first(), week.last()));
    }

    /** Adds every day or none. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void addShifts(Week week, ShiftForm form) {
        if (form.getStart().equals(form.getEnd())) {
            throw new RuleException("end", "shift.end.same");
        }
        if (!week.days().containsAll(form.getDays())) {
            throw new RuleException("days", "shift.days.missing");
        }
        if (!staff.lockActive(form.getEmployeeId())) {
            throw new RuleException("employeeId", "shift.employee.gone");
        }
        for (LocalDate day : form.getDays()) {
            if (staff.hasShiftBetween(form.getEmployeeId(), form.startOn(day), form.endOn(day))) {
                throw new RuleException("days", "shift.overlap");
            }
            staff.addShift(form.getEmployeeId(), form.startOn(day), form.endOn(day));
        }
    }

    @Transactional
    public void deleteShift(long id) {
        staff.deleteShift(id);
    }

    /** From today, two weeks ahead. */
    @Transactional(readOnly = true)
    public List<Shift> nextShifts(long employeeId) {
        LocalDate today = hotels.get().today();
        return staff.shiftsOf(
                employeeId, today.atStartOfDay(), today.plusWeeks(WEEKS_AHEAD).atStartOfDay());
    }

    @Transactional(readOnly = true)
    public List<StaffTask> tasks(long employeeId) {
        return staff.tasks(employeeId);
    }

    @Transactional
    public void addTask(long employeeId, TaskForm form) {
        employee(employeeId);
        staff.addTask(employeeId, form);
    }

    /** Only a task of this employee. */
    @Transactional
    public void setDone(long employeeId, long taskId, boolean done) {
        if (!staff.taskExists(employeeId, taskId)) {
            throw new NotFoundException();
        }
        staff.setDone(taskId, done);
    }

    @Transactional
    public void deleteTask(long employeeId, long taskId) {
        staff.deleteTask(employeeId, taskId);
    }

    @Transactional(readOnly = true)
    public List<Evaluation> evaluations(long employeeId) {
        return staff.evaluations(employeeId);
    }

    @Transactional
    public void evaluate(long employeeId, EvaluationForm form) {
        employee(employeeId);
        staff.addEvaluation(employeeId, hotels.get().today(), form);
    }

    @Transactional
    public void deleteEvaluation(long employeeId, long id) {
        staff.deleteEvaluation(employeeId, id);
    }
}
