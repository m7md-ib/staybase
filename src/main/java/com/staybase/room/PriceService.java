package com.staybase.room;

import com.staybase.hotel.Hotel;
import com.staybase.hotel.HotelRepository;
import com.staybase.shared.NotFoundException;
import com.staybase.shared.RuleException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Seasonal rates, and the one place that calculates what a stay costs. */
@Service
public class PriceService {

    static final int LONGEST_STAY = 90;

    private final SeasonalRateRepository seasons;
    private final RoomTypeRepository types;
    private final RoomRepository rooms;
    private final HotelRepository hotels;

    public PriceService(
            SeasonalRateRepository seasons, RoomTypeRepository types, RoomRepository rooms, HotelRepository hotels) {
        this.seasons = seasons;
        this.types = types;
        this.rooms = rooms;
        this.hotels = hotels;
    }

    @Transactional(readOnly = true)
    public List<SeasonalRate> seasons() {
        return seasons.findAllInOrder();
    }

    @Transactional(readOnly = true)
    public SeasonalRate season(Long id) {
        return seasons.findById(id).orElseThrow(NotFoundException::new);
    }

    /**
     * Two seasons of one type may not share a night: the price would be ambiguous. The type is locked before
     * looking for overlaps, so two managers saving together cannot both pass the check.
     *
     * @param id null to add a season
     */
    @Transactional
    public void saveSeason(Long id, SeasonForm form) {
        if (form.getLastNight().isBefore(form.getFirstNight())) {
            throw new RuleException("lastNight", "season.order");
        }
        RoomType type = types.findAndLock(form.getRoomTypeId()).orElseThrow(NotFoundException::new);
        boolean overlaps = seasons.findOverlapping(type.getId(), form.getFirstNight(), form.getLastNight()).stream()
                .anyMatch(other -> !other.getId().equals(id));
        if (overlaps) {
            throw new RuleException("firstNight", "season.overlap");
        }
        SeasonalRate season = id == null ? new SeasonalRate() : season(id);
        season.update(type, form.getName(), form.getFirstNight(), form.getLastNight(), form.getChangePercent());
        seasons.save(season);
    }

    /** Safe for existing bookings: every booked night keeps the price it was booked at. */
    @Transactional
    public void deleteSeason(Long id) {
        seasons.delete(season(id));
    }

    @Transactional(readOnly = true)
    public StayPrice priceOf(Long roomId, LocalDate checkIn, LocalDate checkOut) {
        if (!checkOut.isAfter(checkIn)) {
            throw new RuleException("checkOut", "stay.order");
        }
        if (checkOut.isAfter(checkIn.plusDays(LONGEST_STAY))) {
            throw new RuleException("checkOut", "stay.long");
        }
        Room room = rooms.findById(roomId).orElseThrow(NotFoundException::new);
        Hotel hotel = hotels.get();
        List<SeasonalRate> applicable =
                seasons.findOverlapping(room.getRoomType().getId(), checkIn, checkOut.minusDays(1));
        return StayPrice.calculate(
                room.getPricePerNight(), applicable, checkIn, checkOut, hotel.taxRate(), hotel.moneyDigits());
    }
}
