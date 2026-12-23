package com.staybase.room;

import com.staybase.hotel.HotelRepository;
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

    public RoomService(RoomRepository rooms, RoomTypeRepository types, HotelRepository hotels) {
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
     * @return false when the room is occupied and so cannot be taken out of service
     */
    @Transactional
    public boolean setOutOfService(Long id, boolean outOfService) {
        Room room = rooms.findAndLock(id).orElseThrow(NotFoundException::new);
        if (outOfService) {
            if (room.getStatus() == RoomStatus.OCCUPIED) {
                return false;
            }
            room.setStatus(RoomStatus.OUT_OF_SERVICE);
        } else if (room.getStatus() == RoomStatus.OUT_OF_SERVICE) {
            room.setStatus(RoomStatus.AVAILABLE);
        }
        return true;
    }

    /** Reception confirms the cleaning after a check-out (D8). Other states stay as they are. */
    @Transactional
    public void confirmClean(Long id) {
        Room room = rooms.findAndLock(id).orElseThrow(NotFoundException::new);
        if (room.getStatus() == RoomStatus.NEEDS_CLEANING) {
            room.setStatus(RoomStatus.AVAILABLE);
        }
    }
}
