package com.inno.service;
import com.inno.service.dto.CreatePaymentEvent;
import com.inno.service.dto.PaymentCreatedApplicationEvent;
import com.inno.service.messaging.PaymentEventProducer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PaymentEventListenerTest {

    @Mock
    private PaymentEventProducer producer;

    @InjectMocks
    private PaymentEventListener listener;

    @Test
    void shouldSendPaymentCreatedEventToProducer() {
        CreatePaymentEvent event = new CreatePaymentEvent(
                "payment-1",
                10L,
                UUID.randomUUID(),
                "SUCCESS",
                Instant.now(),
                BigDecimal.valueOf(100)
        );

        PaymentCreatedApplicationEvent applicationEvent =
                new PaymentCreatedApplicationEvent(event);

        listener.handlePaymentCreated(applicationEvent);

        verify(producer).sendPaymentCreatedEvent(event);
    }

    @Test
    void shouldSendEventOnlyOnce() {
        CreatePaymentEvent event = new CreatePaymentEvent(
                "payment-1",
                10L,
                UUID.randomUUID(),
                "SUCCESS",
                Instant.now(),
                BigDecimal.valueOf(100)
        );

        listener.handlePaymentCreated(
                new PaymentCreatedApplicationEvent(event)
        );

        verify(producer, times(1)).sendPaymentCreatedEvent(any());
    }
}