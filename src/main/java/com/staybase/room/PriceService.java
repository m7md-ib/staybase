package com.staybase.room;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;

import com.staybase.hotel.Hotel;
import com.staybase.hotel.HotelRepository;
import com.staybase.shared.NotFoundException;
import com.staybase.shared.RuleException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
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
        Room room = rooms.findById(roomId).orElseThrow(NotFoundException::new);
        return pricesOf(List.of(room), checkIn, checkOut).get(roomId);
    }

    /** Prices of several rooms for the same dates, by room id. */
    @Transactional(readOnly = true)
    public Map<Long, StayPrice> pricesOf(List<Room> priced, LocalDate checkIn, LocalDate checkOut) {
        checkDates(checkIn, checkOut);
        Hotel hotel = hotels.get();
        Map<Long, List<SeasonalRate>> seasonsByType = seasons.findOverlapping(checkIn, checkOut.minusDays(1)).stream()
                .collect(groupingBy(season -> season.getRoomType().getId()));
        return priced.stream()
                .collect(toMap(
                        Room::getId,
                        room -> StayPrice.calculate(
                                room.getPricePerNight(),
                                seasonsByType.getOrDefault(room.getRoomType().getId(), List.of()),
                                checkIn,
                                checkOut,
                                hotel.taxRate(),
                                hotel.moneyDigits())));
    }

    public static void checkDates(LocalDate checkIn, LocalDate checkOut) {
        if (!checkOut.isAfter(checkIn)) {
            throw new RuleException("checkOut", "stay.order");
        }
        if (checkOut.isAfter(checkIn.plusDays(LONGEST_STAY))) {
            throw new RuleException("checkOut", "stay.long");
        }
    }
}
