package com.staybase.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.staybase.report.Report.Day;
import com.staybase.report.Report.Money;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReportTest {

    private static final LocalDate DAY = LocalDate.of(2027, 7, 1);

    @Test
    void occupancyOfAPeriodCountsRoomNights() {
        // 1 of 2 and 3 of 10 are 4 of 12 room nights: 33.3%, not the average of 50% and 30%.
        var report = new Report(
                List.of(new Day(DAY, 1, 2, 1, Money.NONE), new Day(DAY.plusDays(1), 2, 10, 3, Money.NONE)),
                Map.of(),
                null);
        assertThat(report.occupancy()).isEqualByComparingTo("33.3");
        assertThat(report.bookings()).isEqualTo(3);
    }

    @Test
    void withoutRoomsThereIsNoRate() {
        assertThat(new Day(DAY, 0, 0, 0, Money.NONE).occupancy()).isNull();
    }

    @Test
    void refundsCanExceedWhatCameInOnADay() {
        assertThat(new Money(new BigDecimal("10.00"), new BigDecimal("12.50")).net())
                .isEqualByComparingTo("-2.50");
    }
}
