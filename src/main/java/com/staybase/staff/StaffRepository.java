package com.staybase.staff;

import com.staybase.shared.Choice;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class StaffRepository {

    private static final int LATEST = 50;

    private final JdbcClient jdbc;

    StaffRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<EmployeeRecord> employee(long id) {
        return jdbc.sql("""
                        SELECT user_id, first_name, last_name, job_title, birth_date, hired_on, monthly_salary
                        FROM employee WHERE user_id = ?
                        """)
                .param(id)
                .query((row, index) -> new EmployeeRecord(
                        row.getLong("user_id"),
                        row.getString("first_name"),
                        row.getString("last_name"),
                        row.getString("job_title"),
                        row.getObject("birth_date", LocalDate.class),
                        row.getObject("hired_on", LocalDate.class),
                        row.getBigDecimal("monthly_salary")))
                .optional();
    }

    void update(long id, EmployeeForm form) {
        jdbc.sql("""
                        UPDATE employee
                        SET first_name = ?, last_name = ?, job_title = ?, birth_date = ?, hired_on = ?,
                            monthly_salary = ?
                        WHERE user_id = ?
                        """)
                .params(
                        form.getFirstName(),
                        form.getLastName(),
                        form.getJobTitle(),
                        form.getBirthDate(),
                        form.getHiredOn(),
                        form.getMonthlySalary(),
                        id)
                .update();
    }

    List<Choice> active() {
        return jdbc.sql("""
                        SELECT e.user_id, CONCAT(e.first_name, ' ', e.last_name) AS name
                        FROM employee e JOIN app_user u ON u.id = e.user_id
                        WHERE u.enabled
                        ORDER BY name
                        """)
                .query((row, index) -> new Choice(row.getLong("user_id"), row.getString("name")))
                .list();
    }

    /** Shifts of one employee are planned one after another, so two managers cannot save overlapping ones. */
    boolean lockActive(long id) {
        return jdbc.sql("""
                        SELECT e.user_id FROM employee e JOIN app_user u ON u.id = e.user_id
                        WHERE e.user_id = ? AND u.enabled FOR UPDATE OF e
                        """).param(id).query(Long.class).optional().isPresent();
    }

    boolean hasShiftBetween(long employeeId, LocalDateTime start, LocalDateTime end) {
        return jdbc.sql("SELECT COUNT(*) FROM work_shift WHERE employee_id = ? AND starts_at < ? AND ends_at > ?")
                        .params(employeeId, end, start)
                        .query(Integer.class)
                        .single()
                > 0;
    }

    void addShift(long employeeId, LocalDateTime start, LocalDateTime end) {
        jdbc.sql("INSERT INTO work_shift (employee_id, starts_at, ends_at) VALUES (?, ?, ?)")
                .params(employeeId, start, end)
                .update();
    }

    void deleteShift(long id) {
        jdbc.sql("DELETE FROM work_shift WHERE id = ?").param(id).update();
    }

    /** Shifts that start on one of these days, both included. */
    List<Shift> shifts(LocalDate first, LocalDate last) {
        return jdbc.sql("""
                        SELECT s.id, s.employee_id, CONCAT(e.first_name, ' ', e.last_name) AS name, s.starts_at, s.ends_at
                        FROM work_shift s JOIN employee e ON e.user_id = s.employee_id
                        WHERE s.starts_at >= ? AND s.starts_at < ?
                        ORDER BY s.starts_at, name
                        """)
                .params(first.atStartOfDay(), last.plusDays(1).atStartOfDay())
                .query((row, index) -> shift(row))
                .list();
    }

    /** Also a night shift that started before {@code from} and has not ended by then. */
    List<Shift> shiftsOf(long employeeId, LocalDateTime from, LocalDateTime until) {
        return jdbc.sql("""
                        SELECT s.id, s.employee_id, CONCAT(e.first_name, ' ', e.last_name) AS name, s.starts_at, s.ends_at
                        FROM work_shift s JOIN employee e ON e.user_id = s.employee_id
                        WHERE s.employee_id = ? AND s.ends_at > ? AND s.starts_at < ?
                        ORDER BY s.starts_at
                        """)
                .params(employeeId, from, until)
                .query((row, index) -> shift(row))
                .list();
    }

    private static Shift shift(ResultSet row) throws SQLException {
        return new Shift(
                row.getLong("id"),
                row.getLong("employee_id"),
                row.getString("name"),
                row.getObject("starts_at", LocalDateTime.class),
                row.getObject("ends_at", LocalDateTime.class));
    }

    void addTask(long employeeId, TaskForm form) {
        jdbc.sql("INSERT INTO staff_task (employee_id, title, due_on) VALUES (?, ?, ?)")
                .params(employeeId, form.getTitle(), form.getDueOn())
                .update();
    }

    /** Open tasks first, the most urgent on top, then the ones finished last. */
    List<StaffTask> tasks(long employeeId) {
        return jdbc.sql("""
                        SELECT id, title, due_on, done_at IS NOT NULL AS done FROM staff_task
                        WHERE employee_id = ?
                        ORDER BY done, done_at DESC, due_on IS NULL, due_on, id
                        LIMIT ?
                        """)
                .params(employeeId, LATEST)
                .query((row, index) -> new StaffTask(
                        row.getLong("id"),
                        row.getString("title"),
                        row.getObject("due_on", LocalDate.class),
                        row.getBoolean("done")))
                .list();
    }

    boolean taskExists(long employeeId, long taskId) {
        return jdbc.sql("SELECT COUNT(*) FROM staff_task WHERE id = ? AND employee_id = ?")
                        .params(taskId, employeeId)
                        .query(Integer.class)
                        .single()
                > 0;
    }

    void setDone(long taskId, boolean done) {
        jdbc.sql("UPDATE staff_task SET done_at = IF(?, COALESCE(done_at, UTC_TIMESTAMP(6)), NULL) WHERE id = ?")
                .params(done, taskId)
                .update();
    }

    void deleteTask(long employeeId, long taskId) {
        jdbc.sql("DELETE FROM staff_task WHERE id = ? AND employee_id = ?")
                .params(taskId, employeeId)
                .update();
    }

    void addEvaluation(long employeeId, LocalDate day, EvaluationForm form) {
        jdbc.sql("INSERT INTO evaluation (employee_id, evaluated_on, rating, comment) VALUES (?, ?, ?, ?)")
                .params(employeeId, day, form.getRating(), form.getComment())
                .update();
    }

    List<Evaluation> evaluations(long employeeId) {
        return jdbc.sql("""
                        SELECT id, evaluated_on, rating, comment FROM evaluation
                        WHERE employee_id = ? ORDER BY evaluated_on DESC, id DESC LIMIT ?
                        """)
                .params(employeeId, LATEST)
                .query((row, index) -> new Evaluation(
                        row.getLong("id"),
                        row.getObject("evaluated_on", LocalDate.class),
                        row.getInt("rating"),
                        row.getString("comment")))
                .list();
    }

    void deleteEvaluation(long employeeId, long id) {
        jdbc.sql("DELETE FROM evaluation WHERE id = ? AND employee_id = ?")
                .params(id, employeeId)
                .update();
    }
}
