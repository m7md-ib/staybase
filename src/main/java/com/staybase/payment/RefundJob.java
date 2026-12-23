package com.staybase.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Sends recorded refunds to the provider, and tries again next time if the provider is down. */
@Component
class RefundJob {

    private static final Logger log = LoggerFactory.getLogger(RefundJob.class);

    private final PaymentService payments;

    RefundJob(PaymentService payments) {
        this.payments = payments;
    }

    @Scheduled(initialDelayString = "${staybase.refund-interval}", fixedDelayString = "${staybase.refund-interval}")
    void sendWaiting() {
        for (Payment refund : payments.waitingRefunds()) {
            try {
                payments.sendRefund(refund);
            } catch (RuntimeException e) {
                log.error("Refund {} was not accepted yet", refund.getId(), e);
            }
        }
    }
}
