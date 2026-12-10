package com.inno.repository.impl;

import com.inno.repository.PaymentRepositoryCustom;
import com.inno.repository.model.Payment;
import com.inno.repository.model.PaymentSumResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Repository
public class PaymentRepositoryCustomImpl implements PaymentRepositoryCustom {

    private final MongoTemplate mongoTemplate;

    @Autowired
    public PaymentRepositoryCustomImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public List<Payment> findPayments(UUID userId, Long orderId, String status) {
        List<Criteria> filters = new ArrayList<>();

        if (userId != null) {
            filters.add(Criteria.where("userId").is(userId));
        }

        if (orderId != null) {
            filters.add(Criteria.where("orderId").is(orderId));
        }

        if (status != null && !status.isBlank()) {
            filters.add(Criteria.where("status").is(status));
        }

        if (filters.isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one search parameter must be provided"
            );
        }

        Criteria criteria = new Criteria().andOperator(
                filters.toArray(new Criteria[0])
        );

        Query query = new Query(criteria);

        return mongoTemplate.find(query, Payment.class);
    }

    @Override
    public BigDecimal getTotalAmountByUserIdAndDateRange(UUID userId, Instant startDate, Instant endDate) {
        validateDateRange(startDate, endDate);

        Criteria criteria = new Criteria().andOperator(
                Criteria.where("userId").is(
                        Objects.requireNonNull(userId, "userId must not be null")
                ),
                Criteria.where("timestamp")
                        .gte(startDate)
                        .lte(endDate),
                Criteria.where("status")
                        .is("SUCCESS")
        );

        return calculateTotal(criteria);
    }

    @Override
    public BigDecimal getTotalAmountByDateRange(Instant startDate, Instant endDate) {
        validateDateRange(startDate, endDate);

        Criteria criteria = new Criteria().andOperator(
                Criteria.where("timestamp")
                        .gte(startDate)
                        .lte(endDate),
                Criteria.where("status")
                        .is("SUCCESS"));

        return calculateTotal(criteria);
    }

    private BigDecimal calculateTotal(Criteria criteria) {
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(criteria),
                Aggregation.group()
                        .sum("paymentAmount")
                        .as("total")
        );

        AggregationResults<PaymentSumResult> results =
                mongoTemplate.aggregate(
                        aggregation,
                        Payment.class,
                        PaymentSumResult.class
                );

        return results.getMappedResults()
                .stream()
                .findFirst()
                .map(PaymentSumResult::getTotal)
                .orElse(BigDecimal.ZERO);
    }

    private void validateDateRange(Instant startDate, Instant endDate) {
        Objects.requireNonNull(startDate, "startDate must not be null");
        Objects.requireNonNull(endDate, "endDate must not be null");

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "Start date must not be after end date"
            );
        }
    }
}