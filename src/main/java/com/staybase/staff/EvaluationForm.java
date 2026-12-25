package com.staybase.staff;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class EvaluationForm {

    static final int BEST = 5;

    @NotNull(message = "{review.rating.missing}")
    @Min(value = 1, message = "{review.rating.missing}")
    @Max(value = BEST, message = "{review.rating.missing}")
    private Integer rating;

    @Size(max = 1000, message = "{form.long}")
    private String comment;

    public Integer getRating() {
        return rating;
    }

    public void setRating(Integer rating) {
        this.rating = rating;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = EmployeeForm.textOrNull(comment);
    }
}
