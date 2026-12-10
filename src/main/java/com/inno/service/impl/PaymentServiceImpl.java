package com.inno.service.impl;

import com.inno.repository.PaymentRepository;
import com.inno.repository.model.Payment;
import com.inno.service.PaymentProcessor;
import com.inno.service.dto.PaymentCreatedApplicationEvent;
import com.inno.service.PaymentService;
import com.inno.service.dto.CreatePaymentEvent;
import com.inno.service.dto.PaymentDtoRequest;
import com.inno.service.dto.PaymentDtoResponse;
import com.inno.service.mapper.PaymentDtoMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentDtoMapper paymentMapper;
    private final PaymentProcessor paymentProcessor;
    private final ApplicationEventPublisher eventPublisher;

    public PaymentServiceImpl(PaymentRepository paymentRepository, PaymentDtoMapper paymentMapper, PaymentProcessor paymentProcessor, ApplicationEventPublisher eventPublisher) {
        this.paymentRepository = paymentRepository;
        this.paymentMapper = paymentMapper;
        this.paymentProcessor = paymentProcessor;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public PaymentDtoResponse createPayment(PaymentDtoRequest request, UUID userId) {
        Payment payment = paymentMapper.dtoToModel(request);
        payment.setUserId(userId);

        payment.setStatus(paymentProcessor.processPayment());
        payment.setTimestamp(Instant.now());

        Payment savedPayment = paymentRepository.save(payment);

        CreatePaymentEvent event = new CreatePaymentEvent(
                savedPayment.getId(),
                savedPayment.getOrderId(),
                savedPayment.getUserId(),
                savedPayment.getStatus(),
                savedPayment.getTimestamp(),
                savedPayment.getPaymentAmount()
        );

        eventPublisher.publishEvent(
                new PaymentCreatedApplicationEvent(event)
        );

        return paymentMapper.modelToDto(savedPayment);
    }

    @Override
    public List<PaymentDtoResponse> getPayments(UUID userId, Long orderId, String status) {
        return paymentRepository.findPayments(userId, orderId, status)
                .stream()
                .map(paymentMapper::modelToDto)
                .toList();
    }

    @Override
    public BigDecimal getUserPaymentsTotal(UUID userId, Instant from, Instant to) {
        return paymentRepository.getTotalAmountByUserIdAndDateRange(userId, from, to);
    }

    @Override
    public BigDecimal getAllPaymentsTotal(Instant from, Instant to) {
        return paymentRepository.getTotalAmountByDateRange(from, to);
    }
}