package com.vnpay.springboot.Config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

@Configuration
@ConfigurationProperties(prefix = "vnpay.paymentlink")
@Validated
public class VNPayPaymentLinkConfig {

    @NotBlank
    private String clientId;

    @NotBlank
    private String username;

    @NotBlank
    private String password;

    @NotBlank
    private String clientSecret;

    @NotBlank
    private String tmnCode;

    @NotBlank
    private String secretKey;

    /**
     * Base URL for Payment Link service.
     * Techspec shows endpoints like /pl-svc/authenticate. In this project we set apiUrl = https://.../pl-svc
     * and call /authenticate, /create-payment-link, /cancel-payment-link.
     */
    @NotBlank
    private String apiUrl;

    @NotBlank
    private String version;

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getClientSecret() {
        return clientSecret;
    }

    public void setClientSecret(String clientSecret) {
        this.clientSecret = clientSecret;
    }

    public String getTmnCode() {
        return tmnCode;
    }

    public void setTmnCode(String tmnCode) {
        this.tmnCode = tmnCode;
    }

    public String getSecretKey() {
        return secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey;
    }

    public String getApiUrl() {
        return apiUrl;
    }

    public void setApiUrl(String apiUrl) {
        this.apiUrl = apiUrl;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }
}

