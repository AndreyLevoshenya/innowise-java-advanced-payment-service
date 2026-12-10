package com.inno.service;

import com.inno.service.dto.PaymentDtoRequest;
import com.inno.service.dto.PaymentDtoResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface PaymentService {

    PaymentDtoResponse createPayment(PaymentDtoRequest request, UUID userId);

    List<PaymentDtoResponse> getPayments(UUID userId, Long orderId, String status);

    BigDecimal getUserPaymentsTotal(UUID userId, Instant from, Instant to);

    BigDecimal getAllPaymentsTotal(Instant from, Instant to);
}