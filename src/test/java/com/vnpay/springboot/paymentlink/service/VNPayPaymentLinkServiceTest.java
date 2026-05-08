package com.vnpay.springboot.paymentlink.service;

import com.vnpay.springboot.Config.VNPayPaymentLinkConfig;
import com.vnpay.springboot.audit.service.VNPayAuditLogService;
import com.vnpay.springboot.paymentlink.entity.PaymentLinkTransaction;
import com.vnpay.springboot.paymentlink.repository.PaymentLinkTransactionRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class VNPayPaymentLinkServiceTest {

    @Test
    void defaultFromDateNow_shouldBe14Digits_yyyyMMddHHmmss() {
        VNPayPaymentLinkService svc = new VNPayPaymentLinkService(
                minimalConfig(),
                WebClient.builder().exchangeFunction(req -> Mono.error(new IllegalStateException("no http"))).build(),
                mock(PaymentLinkTransactionRepository.class),
                mock(VNPayAuditLogService.class)
        );

        String fromDate = svc.defaultFromDateNow();
        assertThat(fromDate).matches("\\d{14}");
    }

    @Test
    void createPaymentLink_shouldRejectInvalidFromDateFormat() {
        PaymentLinkTransactionRepository repo = mock(PaymentLinkTransactionRepository.class);
        when(repo.existsByReqId(any())).thenReturn(false);

        VNPayPaymentLinkService svc = new VNPayPaymentLinkService(
                minimalConfig(),
                WebClient.builder().exchangeFunction(req -> Mono.error(new IllegalStateException("no http"))).build(),
                repo,
                mock(VNPayAuditLogService.class)
        );

        VNPayPaymentLinkService.CreatePaymentLinkRequest req = baseCreateRequest();
        req.setFromDate("25-02-2026 12:00:00"); // wrong per 03/2024 techspec

        assertThatThrownBy(() -> svc.createPaymentLink(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fromDate")
                .hasMessageContaining("yyyyMMddHHmmss");
        verify(repo, never()).save(any());
    }

    @Test
    void createPaymentLink_shouldSucceed_whenAuthResponseHasNoRspCodeButHasTokenData() {
        PaymentLinkTransactionRepository repo = mock(PaymentLinkTransactionRepository.class);
        when(repo.existsByReqId(any())).thenReturn(false);
        when(repo.save(any(PaymentLinkTransaction.class))).thenAnswer(inv -> inv.getArgument(0));

        VNPayAuditLogService audit = mock(VNPayAuditLogService.class);

        ExchangeFunction exchange = new ExchangeFunction() {
            @Override
            public Mono<ClientResponse> exchange(ClientRequest request) {
                String path = request.url().getPath();
                if (path.endsWith("/authenticate")) {
                    String body = """
                            {"data":{"accessToken":"token123","refreshToken":"ref123","tokenType":"Bearer","expiresIn":900}}
                            """;
                    return Mono.just(jsonResponse(body));
                }
                if (path.endsWith("/create-payment-link")) {
                    String body = """
                            {"rspCode":"00","rspMessage":"Success","data":{"btnId":"abcdefgh07","payLink":"https://sandbox.vnpayment.vn/payment-link/order-confirm?id=abcdefgh07&token=zzz"}}
                            """;
                    return Mono.just(jsonResponse(body));
                }
                return Mono.just(ClientResponse.create(HttpStatus.NOT_FOUND).build());
            }
        };

        WebClient wc = WebClient.builder()
                .baseUrl(minimalConfig().getApiUrl())
                .exchangeFunction(exchange)
                .build();

        VNPayPaymentLinkService svc = new VNPayPaymentLinkService(
                minimalConfig(),
                wc,
                repo,
                audit
        );

        VNPayPaymentLinkService.CreatePaymentLinkRequest req = baseCreateRequest();
        req.setLocale("xx"); // should normalize to vn

        VNPayPaymentLinkService.CreatePaymentLinkResult result = svc.createPaymentLink(req);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getRspCode()).isEqualTo("00");
        assertThat(result.getBtnId()).isEqualTo("abcdefgh07");
        assertThat(result.getPayLink()).contains("payment-link/order-confirm");

        ArgumentCaptor<PaymentLinkTransaction> captor = ArgumentCaptor.forClass(PaymentLinkTransaction.class);
        verify(repo, atLeastOnce()).save(captor.capture());
        List<PaymentLinkTransaction> saves = captor.getAllValues();
        assertThat(saves.get(0).getLocale()).isEqualTo("vn");
    }

    private static ClientResponse jsonResponse(String json) {
        return ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(json)
                .build();
    }

    private static VNPayPaymentLinkConfig minimalConfig() {
        VNPayPaymentLinkConfig c = new VNPayPaymentLinkConfig();
        c.setApiUrl("https://sandbox.vnpayment.vn/pl-svc");
        c.setClientId("0437843520XYZ");
        c.setUsername("sanglv");
        c.setPassword("Cttvnpay@2026");
        c.setClientSecret("3EBJ5BVMG9BUG3DJ4RFDMM7B3NK4KI");
        c.setTmnCode("OREDTEST");
        c.setSecretKey("HCDEW5K3A4PLRDZIIYJX5RN3VTZ0ASF7");
        c.setVersion("2.1.0");
        return c;
    }

    private static VNPayPaymentLinkService.CreatePaymentLinkRequest baseCreateRequest() {
        VNPayPaymentLinkService.CreatePaymentLinkRequest req = new VNPayPaymentLinkService.CreatePaymentLinkRequest();
        req.setReqId("11111111-1111-4111-8111-111111111111");
        req.setProdId("PROD01");
        req.setProdName("San pham demo");
        req.setAmountVnd(10000);
        req.setCurrCode("VND");
        req.setFromDate("20260225120000");
        req.setToDate("");
        req.setLocale("vn");
        req.setCreatedBy("demo");
        req.setCustName("Demo User");
        req.setCustEmail("demo@example.com");
        req.setCustMobile("0987654321");
        req.setCustAddress("Ha Noi");
        return req;
    }
}

