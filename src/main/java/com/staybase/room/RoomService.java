package com.staybase.room;

import com.staybase.hotel.HotelRepository;
import com.staybase.room.RoomLogEntry.Kind;
import com.staybase.shared.NotFoundException;
import com.staybase.shared.RuleException;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Rooms and their types (F7, F8). Nothing is deleted, because bookings keep referring to it. */
@Service
public class RoomService {

    private final RoomRepository rooms;
    private final RoomTypeRepository types;
    private final HotelRepository hotels;
    private final RoomLogRepository log;

    RoomService(RoomRepository rooms, RoomTypeRepository types, HotelRepository hotels, RoomLogRepository log) {
        this.log = log;
        this.rooms = rooms;
        this.types = types;
        this.hotels = hotels;
    }

    @Transactional(readOnly = true)
    public List<Room> rooms() {
        return rooms.findAllInOrder();
    }

    @Transactional(readOnly = true)
    public Room room(Long id) {
        return rooms.findById(id).orElseThrow(NotFoundException::new);
    }

    @Transactional(readOnly = true)
    public List<RoomType> types() {
        return types.findAllByOrderByNameEn();
    }

    @Transactional(readOnly = true)
    public RoomType type(Long id) {
        return types.findById(id).orElseThrow(NotFoundException::new);
    }

    /** @param id null to add a type */
    @Transactional
    public void saveType(Long id, RoomTypeForm form) {
        if (types.arabicNameTaken(form.getNameAr(), id)) {
            throw new RuleException("nameAr", "type.taken");
        }
        if (types.englishNameTaken(form.getNameEn(), id)) {
            throw new RuleException("nameEn", "type.taken");
        }
        RoomType type = id == null ? new RoomType() : type(id);
        type.rename(form.getNameEn(), form.getNameAr());
        try {
            types.saveAndFlush(type);
        } catch (DataIntegrityViolationException sameNameSavedMeanwhile) {
            throw new RuleException("nameEn", "type.taken");
        }
    }

    /** @param id null to add a room, which starts as available */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void saveRoom(Long id, RoomForm form) {
        if (form.getPricePerNight().stripTrailingZeros().scale() > hotels.get().moneyDigits()) {
            throw new RuleException("pricePerNight", "room.price.digits");
        }
        if (rooms.numberTaken(form.getRoomNumber(), id)) {
            throw new RuleException("roomNumber", "room.number.taken");
        }
        RoomType type = type(form.getRoomTypeId());
        Room room = id == null ? new Room() : rooms.findAndLock(id).orElseThrow(NotFoundException::new);
        if (id != null && rooms.largestPartyFrom(id, hotels.get().today()) > form.getCapacity()) {
            throw new RuleException("capacity", "room.capacity.booked");
        }
        room.update(form.getRoomNumber(), type, form.getFloor(), form.getCapacity(), form.getPricePerNight());
        try {
            rooms.saveAndFlush(room);
        } catch (DataIntegrityViolationException sameNumberSavedMeanwhile) {
            throw new RuleException("roomNumber", "room.number.taken");
        }
    }

    /** Bookings that still need this room, today or later. */
    @Transactional(readOnly = true)
    public long upcomingBookings(Long id) {
        return rooms.countBookingsFrom(id, hotels.get().today());
    }

    /**
     * Occupied and needs-cleaning are set by check-in and check-out, never by hand. Returning a room to
     * service makes it available: the manager confirms that it is clean.
     *
     * @param reason needed to take the room out of service; may be null when it returns
     */
    @Transactional
    public void setOutOfService(Long id, boolean outOfService, String reason, Long userId) {
        Room room = rooms.findAndLock(id).orElseThrow(NotFoundException::new);
        if (outOfService == (room.getStatus() == RoomStatus.OUT_OF_SERVICE)) {
            return;
        }
        if (outOfService && room.getStatus() == RoomStatus.OCCUPIED) {
            throw new RuleException("reason", "room.occupied");
        }
        if (outOfService && reason == null) {
            throw new RuleException("reason", "form.required");
        }
        room.setStatus(outOfService ? RoomStatus.OUT_OF_SERVICE : RoomStatus.AVAILABLE);
        log.add(id, outOfService ? Kind.OUT_OF_SERVICE : Kind.RETURNED, reason, userId);
    }

    /** Reception confirms the cleaning after a check-out (D8). Other states stay as they are. */
    @Transactional
    public void confirmClean(Long id, Long userId) {
        Room room = rooms.findAndLock(id).orElseThrow(NotFoundException::new);
        if (room.getStatus() == RoomStatus.NEEDS_CLEANING) {
            clean(room, null, userId);
        }
    }

    /** Work in any room, also while a guest stays in it. Cleaning a room that waits for it makes it available. */
    @Transactional
    public void recordWork(Long id, Kind kind, String note, Long userId) {
        Room room = rooms.findAndLock(id).orElseThrow(NotFoundException::new);
        if (kind == Kind.CLEANED) {
            clean(room, note, userId);
        } else if (kind != Kind.REPAIRED) {
            throw new RuleException("kind", "form.required");
        } else if (note == null) {
            throw new RuleException("note", "room.log.repair.note");
        } else {
            log.add(id, kind, note, userId);
        }
    }

    @Transactional(readOnly = true)
    public List<RoomLogEntry> log(Long id) {
        return log.latest(id);
    }

    private void clean(Room room, String note, Long userId) {
        if (room.getStatus() == RoomStatus.NEEDS_CLEANING) {
            room.setStatus(RoomStatus.AVAILABLE);
        }
        log.add(room.getId(), Kind.CLEANED, note, userId);
    }
}
