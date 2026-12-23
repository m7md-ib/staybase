package com.staybase.stay;

import com.staybase.stay.Invoice.Kind;
import com.staybase.stay.Invoice.Line;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Issued invoices. They are only ever added and read, never changed. */
@Repository
class InvoiceRepository {

    private final JdbcClient jdbc;

    InvoiceRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void add(Long reservationId, Invoice invoice) {
        jdbc.sql("""
                        INSERT INTO invoice (reservation_id, invoice_number, subtotal, tax, total, issued_at)
                        VALUES (?, ?, ?, ?, ?, UTC_TIMESTAMP(6))
                        """)
                .params(reservationId, invoice.number(), invoice.subtotal(), invoice.tax(), invoice.total())
                .update();
        int lineNumber = 0;
        for (Line line : invoice.lines()) {
            lineNumber++;
            jdbc.sql("""
                            INSERT INTO invoice_line (invoice_id, line_no, kind, description, quantity, unit_price)
                            SELECT id, ?, ?, ?, ?, ? FROM invoice WHERE reservation_id = ?
                            """)
                    .params(
                            lineNumber,
                            line.kind().name(),
                            line.description(),
                            line.quantity(),
                            line.unitPrice(),
                            reservationId)
                    .update();
        }
    }

    Optional<Invoice> find(Long reservationId) {
        List<Line> lines = jdbc.sql("""
                        SELECT l.kind, l.description, l.quantity, l.unit_price
                        FROM invoice_line l JOIN invoice i ON i.id = l.invoice_id
                        WHERE i.reservation_id = ? ORDER BY l.line_no
                        """)
                .param(reservationId)
                .query((row, index) -> new Line(
                        Kind.valueOf(row.getString("kind")),
                        row.getString("description"),
                        row.getInt("quantity"),
                        row.getBigDecimal("unit_price")))
                .list();
        return jdbc.sql("SELECT invoice_number, issued_at, subtotal, tax, total FROM invoice WHERE reservation_id = ?")
                .param(reservationId)
                .query((row, index) -> new Invoice(
                        row.getString("invoice_number"),
                        row.getObject("issued_at", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                        lines,
                        row.getBigDecimal("subtotal"),
                        row.getBigDecimal("tax"),
                        row.getBigDecimal("total")))
                .optional();
    }
}
