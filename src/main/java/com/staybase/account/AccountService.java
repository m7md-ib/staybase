package com.staybase.account;

import com.staybase.guest.Guest;
import com.staybase.guest.GuestRepository;
import com.staybase.shared.NotFoundException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AppUserRepository users;
    private final GuestRepository guests;
    private final EmployeeRepository employees;
    private final PasswordEncoder passwords;
    private final PasswordLinkService links;
    private final UserSessions sessions;

    public AccountService(
            AppUserRepository users,
            GuestRepository guests,
            EmployeeRepository employees,
            PasswordEncoder passwords,
            PasswordLinkService links,
            UserSessions sessions) {
        this.users = users;
        this.guests = guests;
        this.employees = employees;
        this.passwords = passwords;
        this.links = links;
        this.sessions = sessions;
    }

    @Transactional
    public void registerGuest(RegistrationForm form, String language) {
        AppUser user = createUser(form.getEmail(), form.getPhone(), form.getPassword(), Role.GUEST, language);
        guests.save(new Guest(user.getId(), form.getFullName(), user.getEmail(), user.getPhone()));
    }

    /** The new employee chooses a password through an emailed link, so nobody else ever knows it. */
    @Transactional
    public void addReceptionist(StaffForm form, String language) {
        addStaff(
                form.getEmail(), form.getPhone(), form.getFirstName(), form.getLastName(), Role.RECEPTIONIST, language);
    }

    @Transactional
    public boolean addFirstManager(String email, String phone) {
        if (users.existsByRole(Role.MANAGER)) {
            return false;
        }
        addStaff(ContactDetails.email(email), ContactDetails.phone(phone), "Hotel", "Manager", Role.MANAGER, "ar");
        return true;
    }

    @Transactional(readOnly = true)
    public List<StaffMember> staff() {
        return users.findStaff();
    }

    /** Only receptionists can be switched off, so the hotel cannot lock out its manager. */
    @Transactional
    public void setReceptionistEnabled(Long userId, boolean enabled) {
        AppUser user = users.findById(userId)
                .filter(found -> found.getRole() == Role.RECEPTIONIST)
                .orElseThrow(NotFoundException::new);
        user.setEnabled(enabled);
        if (!enabled) {
            sessions.endAll(userId);
        }
    }

    private void addStaff(String email, String phone, String firstName, String lastName, Role role, String language) {
        AppUser user = createUser(email, phone, UUID.randomUUID().toString(), role, language);
        employees.save(new Employee(user.getId(), firstName, lastName, LocalDate.now()));
        links.sendInvitation(user);
    }

    private AppUser createUser(String email, String phone, String password, Role role, String language) {
        if (users.existsByEmail(email)) {
            throw new ContactTakenException("email");
        }
        if (users.existsByPhone(phone)) {
            throw new ContactTakenException("phone");
        }
        try {
            return users.saveAndFlush(new AppUser(email, phone, passwords.encode(password), role, language));
        } catch (DataIntegrityViolationException sameContactSavedMeanwhile) {
            throw new ContactTakenException("email");
        }
    }
}
