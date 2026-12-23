package com.staybase.reservation;

import com.staybase.hotel.Hotel;
import com.staybase.hotel.HotelRepository;
import com.staybase.mail.Mailer;
import com.staybase.reservation.BookingEmailQueue.Waiting;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Sends waiting booking emails (F11: within one minute). */
@Component
class BookingEmailJob {

    private static final Logger log = LoggerFactory.getLogger(BookingEmailJob.class);
    private static final Locale ARABIC = Locale.forLanguageTag("ar-u-nu-latn");

    private final BookingEmailQueue queue;
    private final ReservationService reservations;
    private final HotelRepository hotels;
    private final Mailer mailer;
    private final MessageSource messages;

    BookingEmailJob(
            BookingEmailQueue queue,
            ReservationService reservations,
            HotelRepository hotels,
            Mailer mailer,
            MessageSource messages) {
        this.queue = queue;
        this.reservations = reservations;
        this.hotels = hotels;
        this.mailer = mailer;
        this.messages = messages;
    }

    @Scheduled(
            initialDelayString = "${staybase.booking-email-interval}",
            fixedDelayString = "${staybase.booking-email-interval}")
    void sendDue() {
        for (Waiting email : queue.due()) {
            try {
                send(email);
                queue.sent(email.id());
            } catch (RuntimeException e) {
                // The cause can contain the guest's address, so only its type is logged.
                log.error(
                        "Booking email {} failed: {}", email.id(), e.getClass().getName());
                queue.failed(email.id());
            }
        }
    }

    /** Without an account we do not know the guest's language, so the email has both. */
    private void send(Waiting email) {
        BookingDetails booking = reservations.details(email.bookingNumber());
        Hotel hotel = hotels.get();
        List<Locale> languages = email.language() == null
                ? List.of(ARABIC, Locale.ENGLISH)
                : List.of(email.language().equals("en") ? Locale.ENGLISH : ARABIC);
        String key = "mail.booking." + email.kind();
        String subject = languages.stream()
                .map(language -> messages.getMessage(
                        key + ".subject", new Object[] {email.bookingNumber(), hotel.name()}, language))
                .collect(Collectors.joining(" | "));
        String text = languages.stream()
                .map(language ->
                        messages.getMessage(key + ".intro", null, language) + "\n\n" + facts(booking, hotel, language))
                .collect(Collectors.joining("\n\n----------\n\n"));
        mailer.send(booking.reservation().getGuest().getEmail(), subject, text);
    }

    private String facts(BookingDetails booking, Hotel hotel, Locale language) {
        Reservation reservation = booking.reservation();
        var date = DateTimeFormatter.ofPattern("d MMMM yyyy", language);
        return messages.getMessage(
                "mail.booking.facts",
                new Object[] {
                    reservation.getBookingNumber(),
                    reservation.getCheckInDate().format(date),
                    hotel.checkInTime().toString(),
                    reservation.getCheckOutDate().format(date),
                    hotel.checkOutTime().toString(),
                    reservation.getRoom().getRoomType().name(language),
                    String.valueOf(reservation.getGuestCount()),
                    hotel.money(booking.price().total()),
                    hotel.name(),
                    hotel.location()
                },
                language);
    }
}
