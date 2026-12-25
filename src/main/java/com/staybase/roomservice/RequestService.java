package com.staybase.roomservice;

import com.staybase.account.SignedInUser;
import com.staybase.reservation.AmountDueChanged;
import com.staybase.reservation.Reservation;
import com.staybase.reservation.ReservationService;
import com.staybase.reservation.ReservationStatus;
import com.staybase.shared.NotFoundException;
import com.staybase.shared.RuleException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Room service (F21 to F23).
 *
 * <p>Orders are part of the bill, so placing and changing one locks the booking first, like payments and
 * check-out. No order can slip in after the invoice was made.
 */
@Service
public class RequestService {

    static final int MOST_OF_ONE_ITEM = 20;

    private final RequestRepository requests;
    private final ServiceItemRepository items;
    private final ReservationService reservations;
    private final ApplicationEventPublisher events;

    RequestService(
            RequestRepository requests,
            ServiceItemRepository items,
            ReservationService reservations,
            ApplicationEventPublisher events) {
        this.requests = requests;
        this.items = items;
        this.reservations = reservations;
        this.events = events;
    }

    /** By the guest, or by reception for a guest who calls. Sending the same form twice orders once. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void order(String number, OrderForm form, SignedInUser user) {
        Reservation reservation = reservations.lock(number, user);
        if (requests.exists(form.getKey())) {
            return;
        }
        if (reservation.getStatus() != ReservationStatus.CHECKED_IN) {
            throw new RuleException("quantities", "request.closed");
        }
        Map<Boolean, Map<ServiceItem, Integer>> chosen = chosen(form).entrySet().stream()
                .collect(Collectors.partitioningBy(
                        entry -> entry.getKey().category() == ServiceItem.Category.FOOD,
                        Collectors.toMap(
                                Map.Entry::getKey, Map.Entry::getValue, (one, same) -> one, LinkedHashMap::new)));
        // The kitchen finishes the food, and reception the rest, so each part is an order of its own.
        String key = form.getKey();
        for (boolean food : new boolean[] {false, true}) {
            if (!chosen.get(food).isEmpty()) {
                requests.add(reservation.getId(), key, form.getNote(), chosen.get(food));
                key = UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8))
                        .toString();
            }
        }
    }

    private Map<ServiceItem, Integer> chosen(OrderForm form) {
        Map<Long, ServiceItem> offered = items.all().stream()
                .filter(ServiceItem::active)
                .collect(Collectors.toMap(ServiceItem::id, Function.identity()));
        var chosen = new LinkedHashMap<ServiceItem, Integer>();
        form.getQuantities().forEach((id, quantity) -> {
            if (quantity == null || quantity == 0) {
                return;
            }
            if (quantity < 0 || quantity > MOST_OF_ONE_ITEM) {
                throw new RuleException("quantities", "request.quantity");
            }
            if (!offered.containsKey(id)) {
                throw new RuleException("quantities", "request.item.gone");
            }
            chosen.put(offered.get(id), quantity);
        });
        if (chosen.isEmpty()) {
            throw new RuleException("quantities", "request.empty");
        }
        return chosen;
    }

    /** Repeating a step, or a step backwards, changes nothing and tells the guest nothing. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void setStatus(long id, RequestStatus next, SignedInUser receptionist) {
        long reservationId =
                requests.state(id).orElseThrow(NotFoundException::new).reservationId();
        Reservation reservation = reservations.lock(reservationId);
        if (!requests.state(id).orElseThrow().status().canBecome(next)) {
            return;
        }
        requests.setStatus(id, next, receptionist.getId());
        Long guestAccount = reservation.getGuest().getUserId();
        if (guestAccount != null) {
            requests.notify(guestAccount, id, next);
        }
        if (next == RequestStatus.CANCELLED) {
            events.publishEvent(new AmountDueChanged(reservation));
        }
    }

    /** For check-out: orders that are neither delivered nor cancelled. */
    public int countOpen(Reservation reservation) {
        return requests.countOpen(reservation.getId());
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> open() {
        return requests.open();
    }

    /** Open orders with something to eat, the oldest first. */
    @Transactional(readOnly = true)
    public List<ServiceRequest> kitchen() {
        return requests.open().stream().filter(ServiceRequest::food).toList();
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> latestClosed() {
        return requests.latestClosed();
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> of(Reservation reservation) {
        return requests.ofReservation(reservation.getId());
    }

    /** Shown once as new, then as read. */
    @Transactional
    public List<Notification> readNotifications(SignedInUser guest, Locale locale) {
        List<Notification> latest = requests.notifications(guest.getId(), locale);
        if (!latest.isEmpty()) {
            requests.markRead(guest.getId(), latest.getFirst().id());
        }
        return latest;
    }

    /** New orders for reception, unread notifications for a guest. */
    public int alerts(SignedInUser user) {
        return switch (user.getRole()) {
            case RECEPTIONIST -> requests.countReceived();
            case GUEST -> requests.countUnread(user.getId());
            case MANAGER -> 0;
        };
    }
}
