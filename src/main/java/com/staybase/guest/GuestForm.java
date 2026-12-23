package com.staybase.guest;

import com.staybase.account.AccountForm;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.text.Normalizer;
import java.util.Locale;

public class GuestForm extends AccountForm {

    @NotBlank(message = "{form.required}")
    @Size(max = 120, message = "{form.long}")
    private String fullName;

    private IdType idType;

    /** Empty when editing means: keep the stored number. It is never sent back to the browser. */
    @Pattern(regexp = "|[A-Z0-9-]{4,30}", message = "{guest.id.invalid}")
    private String idNumber = "";

    public static GuestForm of(Guest guest) {
        var form = new GuestForm();
        form.fullName = guest.getFullName();
        form.setEmail(guest.getEmail());
        form.setPhone(guest.getPhone());
        form.idType = guest.getIdType();
        return form;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName == null ? null : fullName.strip();
    }

    public IdType getIdType() {
        return idType;
    }

    public void setIdType(IdType idType) {
        this.idType = idType;
    }

    public String getIdNumber() {
        return idNumber;
    }

    public void setIdNumber(String input) {
        var number = new StringBuilder();
        for (char c : Normalizer.normalize(input == null ? "" : input, Normalizer.Form.NFKC)
                .toCharArray()) {
            if (Character.isDigit(c)) {
                number.append(Character.getNumericValue(c));
            } else if (!Character.isWhitespace(c)) {
                number.append(c);
            }
        }
        idNumber = number.toString().toUpperCase(Locale.ROOT);
    }
}
