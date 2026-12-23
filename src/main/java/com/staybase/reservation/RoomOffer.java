package com.staybase.reservation;

import com.staybase.room.Room;
import com.staybase.room.StayPrice;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** @param rooms how many equal rooms are free; the offer books the first of them */
public record RoomOffer(Room room, StayPrice price, int rooms) {

    private record Same(Long typeId, int capacity, BigDecimal total) {}

    /** Guests choose a kind of room, not a room number: equal rooms become one offer. */
    public static List<RoomOffer> grouped(List<RoomOffer> offers) {
        Map<Same, RoomOffer> groups = new LinkedHashMap<>();
        for (RoomOffer offer : offers) {
            var same = new Same(offer.room.getRoomType().getId(), offer.room.getCapacity(), offer.price.total());
            groups.merge(
                    same, offer, (first, next) -> new RoomOffer(first.room, first.price, first.rooms + next.rooms));
        }
        return List.copyOf(groups.values());
    }
}
