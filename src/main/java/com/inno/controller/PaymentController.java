package com.inno.controller;

import com.inno.service.PaymentService;
import com.inno.service.dto.PaymentDtoRequest;
import com.inno.service.dto.PaymentDtoResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
@Validated
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    private static UUID getUserIdFromJwt(Jwt jwt) {
        String userId = jwt.getClaimAsString("userId");
        if (userId == null) {
            throw new RuntimeException("Authentication failed");
        }
        return UUID.fromString(userId);
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('ADMIN', 'USER')")
    public ResponseEntity<PaymentDtoResponse> createPayment(
            @Valid @RequestBody PaymentDtoRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        PaymentDtoResponse response = paymentService.createPayment(
                request,
                getUserIdFromJwt(jwt)
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("me")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'USER')")
    public ResponseEntity<List<PaymentDtoResponse>> getMyPayments(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Long orderId,
            @RequestParam(required = false) String status
    ) {
        UUID userId = getUserIdFromJwt(jwt);

        return ResponseEntity.ok(
                paymentService.getPayments(userId, orderId, status)
        );
    }

    @GetMapping("/me/total")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'USER')")
    public ResponseEntity<BigDecimal> getMyPaymentsTotal(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam Instant from,
            @RequestParam Instant to
    ) {
        UUID userId = getUserIdFromJwt(jwt);

        return ResponseEntity.ok(
                paymentService.getUserPaymentsTotal(userId, from, to)
        );
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<List<PaymentDtoResponse>> getPayments(
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) Long orderId,
            @RequestParam(required = false) String status
    ) {
        return ResponseEntity.ok(
                paymentService.getPayments(userId, orderId, status)
        );
    }

    @GetMapping("/total/user/{userId}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<BigDecimal> getUserPaymentsTotal(
            @PathVariable UUID userId,
            @RequestParam Instant from,
            @RequestParam Instant to
    ) {
        return ResponseEntity.ok(
                paymentService.getUserPaymentsTotal(userId, from, to)
        );
    }

    @GetMapping("/total")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<BigDecimal> getAllPaymentsTotal(
            @RequestParam Instant from,
            @RequestParam Instant to
    ) {
        return ResponseEntity.ok(
                paymentService.getAllPaymentsTotal(from, to)
        );
    }
}