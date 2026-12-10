package com.inno.service;

import com.inno.service.client.RandomNumberClient;
import org.springframework.stereotype.Component;

@Component
public class PaymentProcessor {

    private final RandomNumberClient randomNumberClient;

    public PaymentProcessor(RandomNumberClient randomNumberClient) {
        this.randomNumberClient = randomNumberClient;
    }

    public String processPayment() {
        int number = randomNumberClient.generateRandomNumber();

        return number % 2 == 0 ? "SUCCESS" : "FAILED";
    }
}
