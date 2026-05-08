package com.vnpay.springboot.Config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {

    @Bean
    @Qualifier("vnpayPaymentLinkWebClient")
    public WebClient vnpayPaymentLinkWebClient(VNPayPaymentLinkConfig paymentLinkConfig, WebClient.Builder webClientBuilder) {
        return webClientBuilder.baseUrl(paymentLinkConfig.getApiUrl()).build();
    }
}