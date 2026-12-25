package com.staybase.account;

public record StaffMember(
        Long id,
        String firstName,
        String lastName,
        String jobTitle,
        String email,
        String phone,
        Role role,
        boolean enabled) {}
