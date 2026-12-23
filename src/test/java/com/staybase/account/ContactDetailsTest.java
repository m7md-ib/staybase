package com.staybase.account;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ContactDetailsTest {

    @ParameterizedTest
    @ValueSource(strings = {"+15550100200", "001 555 010 0200", "+1 (555) 010-0200", "+١٥٥٥٠١٠٠٢٠٠"})
    void differentSpellingsGiveTheSamePhone(String input) {
        assertThat(ContactDetails.phone(input)).isEqualTo("+15550100200");
        assertThat(ContactDetails.isValidPhone(ContactDetails.phone(input))).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "5550100200", "+123", "+1555010020x", "+0155501002", "+1555010020012345"})
    void incompletePhonesAreRejected(String input) {
        assertThat(ContactDetails.isValidPhone(ContactDetails.phone(input))).isFalse();
    }

    @Test
    void emailIgnoresCaseAndSpaces() {
        assertThat(ContactDetails.email(" Guest@Example.COM ")).isEqualTo("guest@example.com");
    }
}
