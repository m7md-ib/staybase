package com.staybase.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import java.time.Instant;

/** Money received, or given back. Only the last four card digits are ever stored (N20). */
@Entity
public class Payment {

    public enum Kind {
        CHARGE,
        REFUND
    }

    public enum Status {
        PENDING,
        SUCCEEDED,
        FAILED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long reservationId;

    @Enumerated(EnumType.STRING)
    private Kind kind;

    @Enumerated(EnumType.STRING)
    private PaymentMethod method;

    @Enumerated(EnumType.STRING)
    private Status status;

    private BigDecimal amount;
    private Long refundsPaymentId;
    private String providerReference;

    @Column(name = "card_last4")
    private String cardLast4;

    private String idempotencyKey;
    private Long recordedByUserId;

    @Column(insertable = false, updatable = false)
    private Instant createdAt;

    protected Payment() {}

    private Payment(Long reservationId, Kind kind, PaymentMethod method, Status status, BigDecimal amount, String key) {
        this.reservationId = reservationId;
        this.kind = kind;
        this.method = method;
        this.status = status;
        this.amount = amount;
        this.idempotencyKey = key;
    }

    static Payment onlineCharge(Long reservationId, BigDecimal amount, String key) {
        return new Payment(reservationId, Kind.CHARGE, PaymentMethod.CARD_ONLINE, Status.PENDING, amount, key);
    }

    static Payment deskCharge(
            Long reservationId, PaymentMethod method, BigDecimal amount, String key, Long receptionistId) {
        var payment = new Payment(reservationId, Kind.CHARGE, method, Status.SUCCEEDED, amount, key);
        payment.recordedByUserId = receptionistId;
        return payment;
    }

    /** An online refund waits for the provider; at the desk the money has already been handed over. */
    static Payment refundOf(Payment charge, BigDecimal amount, String key, Long receptionistId) {
        boolean online = charge.method == PaymentMethod.CARD_ONLINE;
        var refund = new Payment(
                charge.reservationId,
                Kind.REFUND,
                charge.method,
                online ? Status.PENDING : Status.SUCCEEDED,
                amount,
                key);
        refund.refundsPaymentId = charge.id;
        refund.cardLast4 = charge.cardLast4;
        refund.recordedByUserId = receptionistId;
        return refund;
    }

    void setProviderReference(String reference) {
        providerReference = reference;
    }

    void succeed(String last4) {
        status = Status.SUCCEEDED;
        cardLast4 = last4;
    }

    void fail() {
        status = Status.FAILED;
    }

    public Long getId() {
        return id;
    }

    public Long getReservationId() {
        return reservationId;
    }

    public Kind getKind() {
        return kind;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public Status getStatus() {
        return status;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Long getRefundsPaymentId() {
        return refundsPaymentId;
    }

    public String getProviderReference() {
        return providerReference;
    }

    public String getCardLast4() {
        return cardLast4;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
