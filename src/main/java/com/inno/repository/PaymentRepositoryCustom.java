package com.inno.repository;

import com.inno.repository.model.Payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface PaymentRepositoryCustom {

    List<Payment> findPayments(UUID userId, Long orderId, String status);

    BigDecimal getTotalAmountByUserIdAndDateRange(UUID userId, Instant startDate, Instant endDate);

    BigDecimal getTotalAmountByDateRange(Instant startDate, Instant endDate);
}