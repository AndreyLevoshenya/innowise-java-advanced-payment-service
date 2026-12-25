package com.inno.service.impl;

import com.inno.repository.PaymentRepository;
import com.inno.repository.model.Payment;
import com.inno.service.PaymentProcessor;
import com.inno.service.dto.CreatePaymentEvent;
import com.inno.service.dto.PaymentCreatedApplicationEvent;
import com.inno.service.dto.PaymentDtoRequest;
import com.inno.service.dto.PaymentDtoResponse;
import com.inno.service.mapper.PaymentDtoMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentDtoMapper paymentMapper;

    @Mock
    private PaymentProcessor paymentProcessor;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private PaymentServiceImpl paymentService;

    private PaymentDtoRequest request;
    private PaymentDtoResponse response;
    private Payment payment;

    private UUID userId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();

        request = mock(PaymentDtoRequest.class);
        response = mock(PaymentDtoResponse.class);
        payment = mock(Payment.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SUCCESS", "FAILED"})
    void createPayment_shouldSavePaymentAndPublishEvent(String status) {
        when(paymentMapper.dtoToModel(request))
                .thenReturn(payment);

        when(paymentRepository.save(payment))
                .thenReturn(payment);

        when(paymentMapper.modelToDto(payment))
                .thenReturn(response);

        when(paymentProcessor.processPayment())
                .thenReturn(status);

        when(payment.getId()).thenReturn("payment-id");
        when(payment.getOrderId()).thenReturn(100L);
        when(payment.getUserId()).thenReturn(userId);
        when(payment.getStatus()).thenReturn(status);
        when(payment.getTimestamp()).thenReturn(Instant.MIN);
        when(payment.getPaymentAmount())
                .thenReturn(new BigDecimal("150.00"));

        ArgumentCaptor<Instant> timestampCaptor =
                ArgumentCaptor.forClass(Instant.class);

        PaymentDtoResponse result =
                paymentService.createPayment(request, userId);

        assertSame(response, result);

        verify(paymentMapper).dtoToModel(request);
        verify(payment).setUserId(userId);
        verify(paymentProcessor).processPayment();
        verify(payment).setStatus(status);
        verify(payment).setTimestamp(timestampCaptor.capture());

        Instant timestamp = timestampCaptor.getValue();

        assertNotNull(timestamp);
        assertFalse(timestamp.isAfter(Instant.now()));

        InOrder inOrder = inOrder(paymentRepository, eventPublisher);

        inOrder.verify(paymentRepository).save(payment);
        inOrder.verify(eventPublisher)
                .publishEvent(any(PaymentCreatedApplicationEvent.class));

        verify(paymentMapper).modelToDto(payment);
    }

    @Test
    void createPayment_shouldNotPublishEventWhenSaveFails() {
        when(paymentMapper.dtoToModel(request))
                .thenReturn(payment);

        when(paymentRepository.save(payment))
                .thenReturn(payment);

        when(paymentProcessor.processPayment()).thenReturn("SUCCESS");

        when(paymentRepository.save(payment))
                .thenThrow(new RuntimeException("Database error"));

        assertThrows(
                RuntimeException.class,
                () -> paymentService.createPayment(request, userId)
        );

        verify(eventPublisher, never()).publishEvent(any());
        verify(paymentMapper, never()).modelToDto(any());
    }

    @Test
    void createPayment_shouldNotSavePaymentWhenProcessorFails() {
        when(paymentMapper.dtoToModel(request))
                .thenReturn(payment);

        when(paymentProcessor.processPayment())
                .thenThrow(new RuntimeException("External API error"));

        assertThrows(
                RuntimeException.class,
                () -> paymentService.createPayment(request, userId)
        );

        verify(paymentRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void createPayment_shouldPublishEventWithCorrectData() {
        when(paymentMapper.dtoToModel(request))
                .thenReturn(payment);

        when(paymentRepository.save(payment))
                .thenReturn(payment);

        when(paymentMapper.modelToDto(payment))
                .thenReturn(response);

        when(paymentProcessor.processPayment()).thenReturn("SUCCESS");

        when(payment.getId()).thenReturn("payment-id");
        when(payment.getOrderId()).thenReturn(100L);
        when(payment.getUserId()).thenReturn(userId);
        when(payment.getStatus()).thenReturn("SUCCESS");
        when(payment.getTimestamp()).thenReturn(Instant.MIN);

        BigDecimal amount = new BigDecimal("150.00");
        when(payment.getPaymentAmount()).thenReturn(amount);

        paymentService.createPayment(request, userId);

        ArgumentCaptor<PaymentCreatedApplicationEvent> captor =
                ArgumentCaptor.forClass(PaymentCreatedApplicationEvent.class);

        verify(eventPublisher).publishEvent(captor.capture());

        CreatePaymentEvent event = captor.getValue().event();

        assertEquals("payment-id", event.paymentId());
        assertEquals(100L, event.orderId());
        assertEquals(userId, event.userId());
        assertEquals("SUCCESS", event.status());
        assertEquals(amount, event.paymentAmount());
        assertNotNull(event.timestamp());
    }

    @Test
    void getPayments_shouldReturnMappedPayments() {
        UUID filterUserId = UUID.randomUUID();
        Long orderId = 100L;
        String status = "SUCCESS";

        Payment firstPayment = mock(Payment.class);
        Payment secondPayment = mock(Payment.class);

        PaymentDtoResponse firstResponse =
                mock(PaymentDtoResponse.class);

        PaymentDtoResponse secondResponse =
                mock(PaymentDtoResponse.class);

        when(paymentRepository.findPayments(
                filterUserId, orderId, status
        )).thenReturn(List.of(firstPayment, secondPayment));

        when(paymentMapper.modelToDto(firstPayment))
                .thenReturn(firstResponse);

        when(paymentMapper.modelToDto(secondPayment))
                .thenReturn(secondResponse);

        List<PaymentDtoResponse> result =
                paymentService.getPayments(filterUserId, orderId, status);

        assertEquals(2, result.size());
        assertEquals(firstResponse, result.get(0));
        assertEquals(secondResponse, result.get(1));

        verify(paymentRepository)
                .findPayments(filterUserId, orderId, status);

        verify(paymentMapper).modelToDto(firstPayment);
        verify(paymentMapper).modelToDto(secondPayment);
    }

    @Test
    void getPayments_shouldReturnEmptyListWhenNoPaymentsFound() {
        when(paymentRepository.findPayments(null, null, "SUCCESS"))
                .thenReturn(List.of());

        List<PaymentDtoResponse> result =
                paymentService.getPayments(null, null, "SUCCESS");

        assertNotNull(result);
        assertTrue(result.isEmpty());

        verify(paymentRepository).findPayments(null, null, "SUCCESS");
        verifyNoInteractions(paymentMapper);
    }

    @Test
    void getPayments_shouldSupportNullFilters() {
        when(paymentRepository.findPayments(userId, null, null))
                .thenReturn(List.of(payment));

        when(paymentMapper.modelToDto(payment))
                .thenReturn(response);

        List<PaymentDtoResponse> result =
                paymentService.getPayments(userId, null, null);

        assertEquals(1, result.size());

        verify(paymentRepository).findPayments(userId, null, null);
    }

    @Test
    void getUserPaymentsTotal_shouldReturnRepositoryResult() {
        Instant from = Instant.parse("2026-12-01T00:00:00Z");
        Instant to = Instant.parse("2026-12-10T00:00:00Z");

        BigDecimal expectedTotal = new BigDecimal("450.50");

        when(paymentRepository.getTotalAmountByUserIdAndDateRange(
                userId, from, to
        )).thenReturn(expectedTotal);

        BigDecimal result =
                paymentService.getUserPaymentsTotal(userId, from, to);

        assertEquals(expectedTotal, result);

        verify(paymentRepository)
                .getTotalAmountByUserIdAndDateRange(userId, from, to);
    }

    @Test
    void getUserPaymentsTotal_shouldReturnZeroWhenNoPaymentsExist() {
        Instant from = Instant.parse("2026-12-01T00:00:00Z");
        Instant to = Instant.parse("2026-12-10T00:00:00Z");

        when(paymentRepository.getTotalAmountByUserIdAndDateRange(
                userId, from, to
        )).thenReturn(BigDecimal.ZERO);

        BigDecimal result =
                paymentService.getUserPaymentsTotal(userId, from, to);

        assertEquals(BigDecimal.ZERO, result);
    }

    @Test
    void getAllPaymentsTotal_shouldReturnRepositoryResult() {
        Instant from = Instant.parse("2026-12-01T00:00:00Z");
        Instant to = Instant.parse("2026-12-10T00:00:00Z");

        BigDecimal expectedTotal = new BigDecimal("1250.75");

        when(paymentRepository.getTotalAmountByDateRange(from, to))
                .thenReturn(expectedTotal);

        BigDecimal result =
                paymentService.getAllPaymentsTotal(from, to);

        assertEquals(expectedTotal, result);

        verify(paymentRepository)
                .getTotalAmountByDateRange(from, to);
    }
}
