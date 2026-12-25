package com.staybase.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.staybase.HotelTestBase;
import com.staybase.account.Role;
import com.staybase.account.SignedInUser;
import com.staybase.hotel.HotelRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** Employee records, shifts, tasks and evaluations. */
class StaffIT extends HotelTestBase {

    @Autowired
    HotelRepository hotels;

    private SignedInUser lina;
    private LocalDate today;
    private String record;

    @BeforeEach
    void employees() {
        today = hotels.get().today();
        lina = account("lina", Role.RECEPTIONIST, 5);
        employee(reception, "Rami", "Desk");
        employee(lina, "Lina", "Saleh");
        employee(manager, "Hotel", "Manager");
        record = "/manage/staff/" + reception.getId();
    }

    @Test
    void ageAndYearlySalaryAreCalculated() throws Exception {
        save(today.minusYears(30).toString(), "2020-01-01", "500").andExpect(redirectedUrl(record + "?saved"));
        as(manager, get(record))
                .andExpect(content().string(containsString("<dd>30</dd>")))
                .andExpect(content().string(containsString("6,000.00 USD")));
        save(today.minusYears(30).plusDays(1).toString(), "2020-01-01", "500");
        as(manager, get(record)).andExpect(content().string(containsString("<dd>29</dd>")));
        as(manager, get("/manage/staff")).andExpect(content().string(containsString("Night receptionist")));
    }

    @Test
    void wrongDetailsAreExplained() throws Exception {
        save(today.toString(), "2020-01-01", "1").andExpect(content().string(containsString("must be in the past")));
        save("2000-01-01", "1999-01-01", "1").andExpect(content().string(containsString("after the birth date")));
        for (String salary : List.of("-1", "10.001", "123456789")) {
            save("", "2020-01-01", salary).andExpect(content().string(containsString("Enter zero or more")));
        }
        save("", "", "").andExpect(content().string(containsString("This field is required")));
        assertThat(count("employee WHERE monthly_salary IS NOT NULL")).isZero();
        as(manager, get("/manage/staff/" + sara.getId())).andExpect(status().isNotFound());
    }

    @Test
    void onlyTheManagerSeesSalariesAndEvaluations() throws Exception {
        save("", "2020-01-01", "512.34");
        evaluate("4", "Calm with guests").andExpect(redirectedUrl(record + "?saved"));
        as(manager, get(record))
                .andExpect(content().string(containsString("4 of 5")))
                .andExpect(content().string(containsString("Calm with guests")));
        for (SignedInUser who : List.of(reception, sara)) {
            for (String page : List.of(record, "/manage/staff", "/manage/staff/schedule")) {
                as(who, get(page)).andExpect(status().isForbidden());
            }
            as(who, post(record + "/evaluations").param("rating", "5")).andExpect(status().isForbidden());
        }
        as(reception, get("/desk/work"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("512"))))
                .andExpect(content().string(not(containsString("Calm"))));
        as(sara, get("/desk/work")).andExpect(status().isForbidden());

        evaluate("6", "").andExpect(content().string(containsString("Choose a rating from 1 to 5")));
        as(manager, post(record + "/evaluations/" + lastId("evaluation") + "/delete"));
        assertThat(count("evaluation")).isZero();
    }

    @Test
    void employeesFinishTheirOwnTasksOnly() throws Exception {
        as(
                        manager,
                        post(record + "/tasks")
                                .param("title", "Count <b>keys</b>")
                                .param("dueOn", today.minusDays(1).toString()))
                .andExpect(redirectedUrl(record + "?saved"));
        as(reception, get("/desk/work"))
                .andExpect(content().string(containsString("Count &lt;b&gt;keys&lt;/b&gt;")))
                .andExpect(content().string(containsString("Late")));
        as(lina, get("/desk/work")).andExpect(content().string(not(containsString("keys"))));

        String done = "/desk/work/tasks/" + lastId("staff_task") + "/done";
        as(lina, post(done).param("done", "true")).andExpect(status().isNotFound());
        assertThat(count("staff_task WHERE done_at IS NOT NULL")).isZero();
        as(reception, post(done).param("done", "true")).andExpect(redirectedUrl("/desk/work"));
        assertThat(count("staff_task WHERE done_at IS NOT NULL")).isEqualTo(1);
        as(reception, post(done).param("done", "false"));
        assertThat(count("staff_task WHERE done_at IS NOT NULL")).isZero();

        as(manager, post(record + "/tasks").param("title", " "))
                .andExpect(content().string(containsString("This field is required")));
        as(manager, post(record + "/tasks/" + lastId("staff_task") + "/delete"));
        assertThat(count("staff_task")).isZero();
    }

    @Test
    void shiftsOfOnePersonCannotOverlap() throws Exception {
        shifts(reception, "08:00", "16:00", 0, 1, 2).andExpect(redirectedUrl(schedule() + "&saved"));
        assertThat(count("work_shift")).isEqualTo(3);
        // One of the two days is taken, so none is added.
        shifts(reception, "15:59", "20:00", 2, 3).andExpect(content().string(containsString("already has a shift")));
        assertThat(count("work_shift")).isEqualTo(3);
        // Directly after each other, and another person at the same time, is fine.
        shifts(reception, "16:00", "20:00", 2).andExpect(redirectedUrl(schedule() + "&saved"));
        shifts(lina, "08:00", "16:00", 0).andExpect(redirectedUrl(schedule() + "&saved"));
        as(manager, get(schedule()))
                .andExpect(content().string(containsString(">28 hours")))
                .andExpect(content().string(containsString(">8 hours")));
    }

    @Test
    void aNightShiftReachesIntoTheNextDay() throws Exception {
        shifts(reception, "22:00", "06:00", 0).andExpect(redirectedUrl(schedule() + "&saved"));
        as(manager, get(schedule())).andExpect(content().string(containsString("ends the next day")));
        shifts(reception, "05:00", "09:00", 1).andExpect(content().string(containsString("already has a shift")));
        shifts(reception, "06:00", "09:00", 1).andExpect(redirectedUrl(schedule() + "&saved"));
    }

    @Test
    void theSameShiftSentManyTimesAtOnceIsSavedOnce() throws Exception {
        List<Integer> answers = atOnce(IntStream.range(0, 10)
                .<Callable<Integer>>mapToObj(attempt -> () -> shifts(reception, "08:0" + attempt % 5, "16:00", 3)
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .toList());
        assertThat(answers).containsOnlyOnce(302).allMatch(answer -> answer == 200 || answer == 302);
        assertThat(count("work_shift")).isEqualTo(1);
    }

    @Test
    void employeesSeeTheirOwnShifts() throws Exception {
        jdbc.sql("INSERT INTO work_shift (employee_id, starts_at, ends_at) VALUES (?, ?, ?), (?, ?, ?), (?, ?, ?)")
                .params(
                        reception.getId(),
                        today.atTime(7, 11),
                        today.atTime(15, 0),
                        reception.getId(),
                        today.minusDays(3).atTime(7, 22),
                        today.minusDays(3).atTime(15, 0),
                        lina.getId(),
                        today.atTime(7, 33),
                        today.atTime(15, 0))
                .update();
        as(reception, get("/desk/work"))
                .andExpect(content().string(containsString("07:11")))
                .andExpect(content().string(not(containsString("07:22"))))
                .andExpect(content().string(not(containsString("07:33"))));
        as(
                        manager,
                        post("/manage/staff/schedule/" + lastId("work_shift") + "/delete")
                                .param("week", today.toString()))
                .andExpect(redirectedUrl(
                        "/manage/staff/schedule?week=" + Week.of(today).first() + "&saved"));
        assertThat(count("work_shift")).isEqualTo(2);
    }

    @Test
    void wrongShiftsAreExplained() throws Exception {
        shifts(reception, "08:00", "08:00", 0).andExpect(content().string(containsString("must differ")));
        shifts(reception, "08:00", "16:00").andExpect(content().string(containsString("Choose at least one day")));
        shifts(reception, "08:00", "16:00", 7).andExpect(content().string(containsString("Choose at least one day")));
        jdbc.sql("UPDATE app_user SET enabled = FALSE WHERE id = ?")
                .param(lina.getId())
                .update();
        shifts(lina, "08:00", "16:00", 0).andExpect(content().string(containsString("switched off")));
        assertThat(count("work_shift")).isZero();
        as(manager, get("/manage/staff/schedule?week=nonsense"))
                .andExpect(content().string(startsWith("<!DOCTYPE html>")));
    }

    /** @param days counted from the first day of the week of {@link #ARRIVAL} */
    private ResultActions shifts(SignedInUser who, String start, String end, int... days) throws Exception {
        LocalDate first = Week.of(ARRIVAL).first();
        return as(
                manager,
                post("/manage/staff/schedule")
                        .param("week", first.toString())
                        .param("employeeId", String.valueOf(who.getId()))
                        .param("start", start)
                        .param("end", end)
                        .param(
                                "days",
                                IntStream.of(days)
                                        .mapToObj(day -> first.plusDays(day).toString())
                                        .toArray(String[]::new)));
    }

    private static String schedule() {
        return "/manage/staff/schedule?week=" + Week.of(ARRIVAL).first();
    }

    private ResultActions save(String birthDate, String hiredOn, String salary) throws Exception {
        return as(
                manager,
                post(record)
                        .param("firstName", "Rami")
                        .param("lastName", "Desk")
                        .param("jobTitle", "Night receptionist")
                        .param("birthDate", birthDate)
                        .param("hiredOn", hiredOn)
                        .param("monthlySalary", salary));
    }

    private ResultActions evaluate(String rating, String comment) throws Exception {
        return as(manager, post(record + "/evaluations").param("rating", rating).param("comment", comment));
    }

    private void employee(SignedInUser account, String firstName, String lastName) {
        jdbc.sql("INSERT INTO employee (user_id, first_name, last_name, hired_on) VALUES (?, ?, ?, '2020-01-01')")
                .params(account.getId(), firstName, lastName)
                .update();
    }
}
