package com.inno.service;

import com.inno.service.dto.PaymentCreatedApplicationEvent;
import com.inno.service.messaging.PaymentEventProducer;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class PaymentEventListener {

    private final PaymentEventProducer producer;

    public PaymentEventListener(PaymentEventProducer producer) {
        this.producer = producer;
    }

    @EventListener
    public void handlePaymentCreated(PaymentCreatedApplicationEvent applicationEvent) {
        producer.sendPaymentCreatedEvent(applicationEvent.event());
    }
}