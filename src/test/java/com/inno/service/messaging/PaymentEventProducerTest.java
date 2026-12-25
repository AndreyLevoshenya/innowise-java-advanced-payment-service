package com.inno.service.messaging;

import com.inno.service.dto.CreatePaymentEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PaymentEventProducerTest {

    @Mock
    private KafkaTemplate<String, CreatePaymentEvent> kafkaTemplate;

    private PaymentEventProducer producer;

    private final String topic = "payment-events";

    @BeforeEach
    void setUp() {
        producer = new PaymentEventProducer(kafkaTemplate);

        ReflectionTestUtils.setField(producer, "topic", topic);
    }

    @Test
    void sendPaymentCreatedEvent_shouldSendEventToKafka() {
        CreatePaymentEvent event = new CreatePaymentEvent(
                "payment-id",
                100L,
                UUID.randomUUID(),
                "SUCCESS",
                Instant.parse("2026-12-10T10:00:00Z"),
                new BigDecimal("150.00")
        );

        producer.sendPaymentCreatedEvent(event);

        ArgumentCaptor<String> topicCaptor =
                ArgumentCaptor.forClass(String.class);

        ArgumentCaptor<String> keyCaptor =
                ArgumentCaptor.forClass(String.class);

        ArgumentCaptor<CreatePaymentEvent> eventCaptor =
                ArgumentCaptor.forClass(CreatePaymentEvent.class);

        verify(kafkaTemplate).send(
                topicCaptor.capture(),
                keyCaptor.capture(),
                eventCaptor.capture()
        );

        assertEquals(topic, topicCaptor.getValue());
        assertEquals("100", keyCaptor.getValue());
        assertEquals(event, eventCaptor.getValue());
    }

    @Test
    void sendPaymentCreatedEvent_shouldUseOrderIdAsKafkaKey() {
        Long orderId = 500L;

        CreatePaymentEvent event = new CreatePaymentEvent(
                "payment-id",
                orderId,
                UUID.randomUUID(),
                "FAILED",
                Instant.now(),
                new BigDecimal("200.00")
        );

        producer.sendPaymentCreatedEvent(event);

        verify(kafkaTemplate).send(
                topic,
                orderId.toString(),
                event
        );
    }

    @Test
    void sendPaymentCreatedEvent_shouldSendOnlyOnce() {
        CreatePaymentEvent event = new CreatePaymentEvent(
                "payment-id",
                100L,
                UUID.randomUUID(),
                "SUCCESS",
                Instant.now(),
                BigDecimal.TEN
        );

        producer.sendPaymentCreatedEvent(event);

        verify(kafkaTemplate, times(1))
                .send(topic, "100", event);
    }
}
