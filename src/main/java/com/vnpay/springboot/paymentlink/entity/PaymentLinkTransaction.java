package com.vnpay.springboot.paymentlink.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "payment_link_transactions", indexes = {
        @Index(name = "idx_pl_req_id", columnList = "req_id", unique = true),
        @Index(name = "idx_pl_btn_id", columnList = "btn_id"),
        @Index(name = "idx_pl_status_created", columnList = "status, created_at")
})
public class PaymentLinkTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "req_id", nullable = false, length = 64, unique = true)
    private String reqId;

    @Column(name = "btn_id", length = 32)
    private String btnId;

    @Column(name = "tmn_code", length = 20)
    private String tmnCode;

    @Column(name = "prod_id", length = 20)
    private String prodId;

    @Column(name = "prod_name", length = 255)
    private String prodName;

    @Column(name = "amount_minor")
    private Long amountMinor;

    @Column(name = "curr_code", length = 10)
    private String currCode;

    @Column(name = "from_date", length = 30)
    private String fromDate;

    @Column(name = "to_date", length = 30)
    private String toDate;

    @Column(name = "locale", length = 5)
    private String locale;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "cust_name", length = 255)
    private String custName;

    @Column(name = "cust_email", length = 255)
    private String custEmail;

    @Column(name = "cust_mobile", length = 30)
    private String custMobile;

    @Column(name = "cust_address", length = 500)
    private String custAddress;

    @Column(name = "pay_link", length = 2000)
    private String payLink;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PaymentLinkStatus status = PaymentLinkStatus.CREATED;

    @Column(name = "rsp_code", length = 10)
    private String rspCode;

    @Column(name = "rsp_message", length = 255)
    private String rspMessage;

    @Lob
    @Column(name = "raw_create", columnDefinition = "TEXT")
    private String rawCreate;

    @Lob
    @Column(name = "raw_cancel", columnDefinition = "TEXT")
    private String rawCancel;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getReqId() {
        return reqId;
    }

    public void setReqId(String reqId) {
        this.reqId = reqId;
    }

    public String getBtnId() {
        return btnId;
    }

    public void setBtnId(String btnId) {
        this.btnId = btnId;
    }

    public String getTmnCode() {
        return tmnCode;
    }

    public void setTmnCode(String tmnCode) {
        this.tmnCode = tmnCode;
    }

    public String getProdId() {
        return prodId;
    }

    public void setProdId(String prodId) {
        this.prodId = prodId;
    }

    public String getProdName() {
        return prodName;
    }

    public void setProdName(String prodName) {
        this.prodName = prodName;
    }

    public Long getAmountMinor() {
        return amountMinor;
    }

    public void setAmountMinor(Long amountMinor) {
        this.amountMinor = amountMinor;
    }

    public String getCurrCode() {
        return currCode;
    }

    public void setCurrCode(String currCode) {
        this.currCode = currCode;
    }

    public String getFromDate() {
        return fromDate;
    }

    public void setFromDate(String fromDate) {
        this.fromDate = fromDate;
    }

    public String getToDate() {
        return toDate;
    }

    public void setToDate(String toDate) {
        this.toDate = toDate;
    }

    public String getLocale() {
        return locale;
    }

    public void setLocale(String locale) {
        this.locale = locale;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getCustName() {
        return custName;
    }

    public void setCustName(String custName) {
        this.custName = custName;
    }

    public String getCustEmail() {
        return custEmail;
    }

    public void setCustEmail(String custEmail) {
        this.custEmail = custEmail;
    }

    public String getCustMobile() {
        return custMobile;
    }

    public void setCustMobile(String custMobile) {
        this.custMobile = custMobile;
    }

    public String getCustAddress() {
        return custAddress;
    }

    public void setCustAddress(String custAddress) {
        this.custAddress = custAddress;
    }

    public String getPayLink() {
        return payLink;
    }

    public void setPayLink(String payLink) {
        this.payLink = payLink;
    }

    public PaymentLinkStatus getStatus() {
        return status;
    }

    public void setStatus(PaymentLinkStatus status) {
        this.status = status;
    }

    public String getRspCode() {
        return rspCode;
    }

    public void setRspCode(String rspCode) {
        this.rspCode = rspCode;
    }

    public String getRspMessage() {
        return rspMessage;
    }

    public void setRspMessage(String rspMessage) {
        this.rspMessage = rspMessage;
    }

    public String getRawCreate() {
        return rawCreate;
    }

    public void setRawCreate(String rawCreate) {
        this.rawCreate = rawCreate;
    }

    public String getRawCancel() {
        return rawCancel;
    }

    public void setRawCancel(String rawCancel) {
        this.rawCancel = rawCancel;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}

