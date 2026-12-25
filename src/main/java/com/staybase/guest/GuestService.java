package com.staybase.guest;

import com.staybase.account.ContactDetails;
import com.staybase.shared.NotFoundException;
import com.staybase.shared.RuleException;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reception's guest records (F6). */
@Service
public class GuestService {

    private static final Limit LIST_SIZE = Limit.of(50);
    private static final int VISIBLE_DIGITS = 3;

    private final GuestRepository guests;
    private final PersonalDataCipher cipher;

    public GuestService(GuestRepository guests, PersonalDataCipher cipher) {
        this.guests = guests;
        this.cipher = cipher;
    }

    /** The newest matches; without a text, the newest guests. */
    @Transactional(readOnly = true)
    public List<Guest> search(String text) {
        String wanted = text == null ? "" : text.strip();
        if (wanted.isEmpty()) {
            return guests.findAllByOrderByIdDesc(LIST_SIZE);
        }
        String phone = ContactDetails.phone(wanted);
        return guests.search(wanted, phone.matches("\\+?[0-9]{3,}") ? phone : "", LIST_SIZE);
    }

    @Transactional(readOnly = true)
    public Guest guest(Long id) {
        return guests.findById(id).orElseThrow(NotFoundException::new);
    }

    @Transactional(readOnly = true)
    public Guest ofUser(Long userId) {
        return guests.findByUserId(userId).orElseThrow(NotFoundException::new);
    }

    /** Only the end of the number, enough to recognise the document. Null when none is stored. */
    public String idNumberEnding(Guest guest) {
        if (guest.getIdNumberCipher() == null) {
            return null;
        }
        String number = cipher.decrypt(guest.getIdNumberCipher());
        return number.substring(Math.max(0, number.length() - VISIBLE_DIGITS));
    }

    /** For reception only. */
    public GuestCare care(Guest guest) {
        return new GuestCare(guest.getDiet(), allergies(guest), guest.getStaffNote());
    }

    public ProfileForm profile(Guest guest) {
        var form = new ProfileForm();
        form.setNationality(guest.getNationality());
        form.setDiet(guest.getDiet());
        form.setAllergies(allergies(guest));
        return form;
    }

    /** By the guest. */
    @Transactional
    public void saveProfile(Long userId, ProfileForm form) {
        setProfile(ofUser(userId), form, "");
    }

    private void setProfile(Guest guest, ProfileForm form, String fieldPrefix) {
        if (form.getNationality() != null && !Countries.exists(form.getNationality())) {
            throw new RuleException(fieldPrefix + "nationality", "guest.nationality.invalid");
        }
        String allergies = form.getAllergies();
        guest.setProfile(form.getNationality(), form.getDiet(), allergies == null ? null : cipher.encrypt(allergies));
    }

    private String allergies(Guest guest) {
        return guest.getAllergiesCipher() == null ? null : cipher.decrypt(guest.getAllergiesCipher());
    }

    /** At check-in: stores the given document unless one is already on record (D4). */
    @Transactional
    public void requireId(Long guestId, IdType type, String number) {
        Guest guest = guest(guestId);
        if (guest.getIdType() != null) {
            return;
        }
        if (type == null) {
            throw new RuleException("idType", "guest.id.type.missing");
        }
        if (number.isEmpty()) {
            throw new RuleException("idNumber", "guest.id.number.missing");
        }
        guest.setIdDocument(type, cipher.encrypt(number));
    }

    /** @param id null to add a guest */
    @Transactional
    public Long save(Long id, GuestForm form) {
        Guest guest = id == null ? new Guest(null, form.getFullName(), form.getEmail(), form.getPhone()) : guest(id);
        guest.updateContact(form.getFullName(), form.getEmail(), form.getPhone());
        boolean numberGiven = !form.getIdNumber().isEmpty();
        if (numberGiven && form.getIdType() == null) {
            throw new RuleException("idType", "guest.id.type.missing");
        }
        if (!numberGiven && form.getIdType() != guest.getIdType()) {
            throw new RuleException("idNumber", "guest.id.number.missing");
        }
        if (numberGiven) {
            guest.setIdDocument(form.getIdType(), cipher.encrypt(form.getIdNumber()));
        }
        setProfile(guest, form.getProfile(), "profile.");
        guest.setStaffNote(form.getStaffNote());
        return guests.save(guest).getId();
    }
}
