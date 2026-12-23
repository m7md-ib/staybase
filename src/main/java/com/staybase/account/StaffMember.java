package com.staybase.account;

public record StaffMember(
        Long id, String firstName, String lastName, String email, String phone, Role role, boolean enabled) {}
