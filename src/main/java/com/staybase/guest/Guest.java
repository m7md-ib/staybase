package com.staybase.guest;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** A person who stays at the hotel. {@code userId} is null when reception created the record. */
@Entity
public class Guest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private String fullName;
    private String email;
    private String phone;

    @Enumerated(EnumType.STRING)
    private IdType idType;

    private byte[] idNumberCipher;

    protected Guest() {}

    public Guest(Long userId, String fullName, String email, String phone) {
        this.userId = userId;
        updateContact(fullName, email, phone);
    }

    public final void updateContact(String newName, String newEmail, String newPhone) {
        fullName = newName;
        email = newEmail;
        phone = newPhone;
    }

    void setIdDocument(IdType type, byte[] encryptedNumber) {
        idType = type;
        idNumberCipher = encryptedNumber;
    }

    byte[] getIdNumberCipher() {
        return idNumberCipher;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public IdType getIdType() {
        return idType;
    }
}
