package com.staybase.account;

import com.staybase.shared.StayBaseProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** On first start, creates the manager named in the settings and emails a link to choose a password. */
@Component
class FirstManagerSetup implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(FirstManagerSetup.class);

    private final AccountService accounts;
    private final StayBaseProperties properties;

    FirstManagerSetup(AccountService accounts, StayBaseProperties properties) {
        this.accounts = accounts;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        var manager = properties.firstManager();
        if (manager == null || manager.email() == null || manager.email().isBlank()) {
            return;
        }
        if (!ContactDetails.isValidPhone(ContactDetails.phone(manager.phone()))) {
            throw new IllegalStateException("STAYBASE_MANAGER_PHONE must be a full international number");
        }
        if (accounts.addFirstManager(manager.email(), manager.phone())) {
            log.info("First manager account created; a link to choose a password was emailed");
        }
    }
}
