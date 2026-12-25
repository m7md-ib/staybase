package com.staybase.staff;

import java.time.LocalDate;

/** {@code comment} may be null. */
public record Evaluation(long id, LocalDate evaluatedOn, int rating, String comment) {}
