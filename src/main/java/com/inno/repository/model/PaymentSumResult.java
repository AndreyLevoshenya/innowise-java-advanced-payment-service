package com.inno.repository.model;

import java.math.BigDecimal;

public class PaymentSumResult {

    private BigDecimal total;

    public PaymentSumResult() {
    }

    public BigDecimal getTotal() {
        return total;
    }

    public void setTotal(BigDecimal total) {
        this.total = total;
    }
}