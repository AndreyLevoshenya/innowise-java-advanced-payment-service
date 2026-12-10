package com.inno.service.messaging;

import com.inno.service.dto.CreatePaymentEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class PaymentEventProducer {

    private final KafkaTemplate<String, CreatePaymentEvent> kafkaTemplate;

    @Value("${app.kafka.topics.payment-created}")
    private String topic;

    public PaymentEventProducer(KafkaTemplate<String, CreatePaymentEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void sendPaymentCreatedEvent(CreatePaymentEvent event) {
        kafkaTemplate.send(
                topic,
                event.orderId().toString(),
                event
        );
    }
}
