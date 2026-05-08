package com.vnpay.springboot.paymentlink.repository;

import com.vnpay.springboot.paymentlink.entity.PaymentLinkTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentLinkTransactionRepository extends JpaRepository<PaymentLinkTransaction, Long> {
    Optional<PaymentLinkTransaction> findByReqId(String reqId);
    Optional<PaymentLinkTransaction> findByBtnId(String btnId);
    boolean existsByReqId(String reqId);
}

