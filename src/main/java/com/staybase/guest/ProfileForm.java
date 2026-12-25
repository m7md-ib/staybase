package com.staybase.guest;

import jakarta.validation.constraints.Size;

/** The optional part of a guest record, which guests can also fill in themselves. */
public class ProfileForm {

    private String nationality;
    private Diet diet;

    @Size(max = 300, message = "{form.long}")
    private String allergies;

    public String getNationality() {
        return nationality;
    }

    public void setNationality(String nationality) {
        this.nationality = textOrNull(nationality);
    }

    public Diet getDiet() {
        return diet;
    }

    public void setDiet(Diet diet) {
        this.diet = diet;
    }

    public String getAllergies() {
        return allergies;
    }

    public void setAllergies(String allergies) {
        this.allergies = textOrNull(allergies);
    }

    static String textOrNull(String input) {
        return input == null || input.isBlank() ? null : input.strip();
    }
}
