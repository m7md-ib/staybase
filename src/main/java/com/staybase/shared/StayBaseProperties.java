package com.staybase.shared;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param baseUrl public address used in emailed links; never taken from the request
 * @param attemptsPerMinute how many account forms one network address may submit per minute
 */
@ConfigurationProperties("staybase")
public record StayBaseProperties(
        String baseUrl, int attemptsPerMinute, Mail mail, FirstManager firstManager, IdNumbers idNumbers) {

    /** @param directory when set, emails are written there as files instead of being sent */
    public record Mail(String from, String directory) {}

    /**
     * @param key 32 random bytes in Base64
     * @param keyFile development only: used, and created if missing, when there is no key
     */
    public record IdNumbers(String key, String keyFile) {}

    public record FirstManager(String email, String phone) {}
}
