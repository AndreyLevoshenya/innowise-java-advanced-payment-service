package com.inno.service.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;


public record PaymentDtoResponse(
        String id,
        Long orderId,
        UUID userId,
        String status,
        Instant timestamp,
        BigDecimal paymentAmount
) {}
