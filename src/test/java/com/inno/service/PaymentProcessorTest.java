package com.inno.service;

import com.inno.service.client.RandomNumberClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentProcessorTest {

    @Mock
    private RandomNumberClient randomNumberClient;

    @InjectMocks
    private PaymentProcessor paymentProcessor;

    @Test
    void shouldReturnSuccessWhenNumberIsEven() {
        when(randomNumberClient.generateRandomNumber()).thenReturn(42);

        String result = paymentProcessor.processPayment();

        assertEquals("SUCCESS", result);
        verify(randomNumberClient).generateRandomNumber();
    }

    @Test
    void shouldReturnFailedWhenNumberIsOdd() {
        when(randomNumberClient.generateRandomNumber()).thenReturn(7);

        String result = paymentProcessor.processPayment();

        assertEquals("FAILED", result);
        verify(randomNumberClient).generateRandomNumber();
    }
}