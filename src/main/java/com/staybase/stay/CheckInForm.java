package com.staybase.stay;

import com.staybase.guest.GuestForm;
import com.staybase.guest.IdType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** The ID fields are only used when the guest has no ID on record yet. */
public class CheckInForm {

    @NotNull(message = "{stay.choose}")
    private Long roomId;

    private IdType idType;

    @Pattern(regexp = GuestForm.ID_NUMBER, message = "{guest.id.invalid}")
    private String idNumber = "";

    public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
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

    public void setIdNumber(String idNumber) {
        this.idNumber = GuestForm.cleanIdNumber(idNumber);
    }
}
