package com.vnpay.springboot.paymentlink.service;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.vnpay.springboot.Config.VNPayPaymentLinkConfig;
import com.vnpay.springboot.audit.entity.VNPayAuditFlow;
import com.vnpay.springboot.audit.service.VNPayAuditLogService;
import com.vnpay.springboot.paymentlink.entity.PaymentLinkStatus;
import com.vnpay.springboot.paymentlink.entity.PaymentLinkTransaction;
import com.vnpay.springboot.paymentlink.repository.PaymentLinkTransactionRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class VNPayPaymentLinkService {
    // Techspec 3/2024: yyyyMMddHHmmss
    private static final DateTimeFormatter PL_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final Pattern PL_DATE_YYYYMMDDHHMMSS = Pattern.compile("^\\d{14}$");
    private static final SecureRandom RAND = new SecureRandom();

    private final VNPayPaymentLinkConfig config;
    private final WebClient plWebClient;
    private final PaymentLinkTransactionRepository txRepository;
    private final VNPayAuditLogService auditLogService;

    public VNPayPaymentLinkService(
            VNPayPaymentLinkConfig config,
            @Qualifier("vnpayPaymentLinkWebClient") WebClient plWebClient,
            PaymentLinkTransactionRepository txRepository,
            VNPayAuditLogService auditLogService) {
        this.config = config;
        this.plWebClient = plWebClient;
        this.txRepository = txRepository;
        this.auditLogService = auditLogService;
    }

    public String generateReqId() {
        return UUID.randomUUID().toString();
    }

    public String defaultFromDateNow() {
        return LocalDateTime.now().format(PL_DATE_FMT);
    }

    /**
     * prodId max 10 chars in demo UI. Use format PROD + 6 digits.
     */
    public String generateProdId() {
        StringBuilder sb = new StringBuilder(10);
        sb.append("PROD");
        for (int i = 0; i < 6; i++) {
            sb.append(RAND.nextInt(10));
        }
        return sb.toString();
    }

    @Transactional
    public CreatePaymentLinkResult createPaymentLink(CreatePaymentLinkRequest request) {
        String reqId = request.getReqId();
        if (reqId == null || reqId.isBlank()) {
            reqId = generateReqId();
        }
        if (txRepository.existsByReqId(reqId)) {
            throw new IllegalArgumentException("reqId đã tồn tại, vui lòng tạo reqId khác.");
        }
        final String finalReqId = reqId;

        long amountMinor = request.getAmountVnd() * 100;
        String currCode = normalizeCurrCode(request.getCurrCode());
        String fromDate = defaultString(request.getFromDate(), "");
        String toDate = defaultString(request.getToDate(), "");
        String locale = normalizeLocale(request.getLocale());

        if (!PL_DATE_YYYYMMDDHHMMSS.matcher(fromDate).matches()) {
            throw new IllegalArgumentException("fromDate không hợp lệ. Định dạng yêu cầu: yyyyMMddHHmmss (14 chữ số).");
        }
        if (!toDate.isBlank() && !PL_DATE_YYYYMMDDHHMMSS.matcher(toDate).matches()) {
            throw new IllegalArgumentException("toDate không hợp lệ. Định dạng yêu cầu: yyyyMMddHHmmss (14 chữ số) hoặc để trống.");
        }

        PaymentLinkTransaction tx = new PaymentLinkTransaction();
        tx.setReqId(finalReqId);
        tx.setTmnCode(config.getTmnCode());
        tx.setProdId(request.getProdId());
        tx.setProdName(request.getProdName());
        tx.setAmountMinor(amountMinor);
        tx.setCurrCode(currCode);
        tx.setFromDate(fromDate);
        tx.setToDate(toDate.isBlank() ? null : toDate);
        tx.setLocale(locale);
        tx.setCreatedBy(request.getCreatedBy());
        tx.setCustName(request.getCustName());
        tx.setCustEmail(request.getCustEmail());
        tx.setCustMobile(request.getCustMobile());
        tx.setCustAddress(request.getCustAddress());
        tx.setStatus(PaymentLinkStatus.CREATED);
        txRepository.save(tx);

        String jwt = authenticate();

        JsonObject payload = new JsonObject();
        payload.addProperty("reqId", finalReqId);
        payload.addProperty("prodId", request.getProdId());
        payload.addProperty("prodName", request.getProdName());
        payload.addProperty("tmnCode", config.getTmnCode());
        payload.addProperty("amount", amountMinor);
        payload.addProperty("currCode", currCode);
        payload.addProperty("fromDate", fromDate);
        if (!toDate.isBlank()) {
            payload.addProperty("toDate", toDate);
        }
        payload.addProperty("version", config.getVersion());
        payload.addProperty("createdBy", request.getCreatedBy());
        payload.addProperty("custName", request.getCustName());
        payload.addProperty("custEmail", request.getCustEmail());
        payload.addProperty("custMobile", request.getCustMobile());
        payload.addProperty("custAddress", request.getCustAddress());
        payload.addProperty("locale", locale);

        long startMs = System.currentTimeMillis();
        String url = config.getApiUrl() + "/create-payment-link";
        String responseJson = plWebClient.post()
                .uri("/create-payment-link")
                .header("Authorization", jwt)
                .header("Content-Type", "application/json")
                .bodyValue(payload.toString())
                .exchangeToMono(response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("")
                        .map(body -> {
                            auditLogService.logOutbound(
                                    VNPayAuditFlow.PAYMENTLINK,
                                    "PL_CREATE_PAYMENT_LINK",
                                    finalReqId,
                                    url,
                                    "POST",
                                    payload.toString(),
                                    response.statusCode().value(),
                                    body,
                                    System.currentTimeMillis() - startMs,
                                    response.statusCode().isError() ? "HTTP " + response.statusCode().value() : null
                            );
                            return body;
                        }))
                .block();

        tx.setRawCreate(responseJson);

        CreatePaymentLinkResult result = new CreatePaymentLinkResult();
        result.setReqId(finalReqId);
        result.setRawResponse(responseJson);

        if (responseJson == null || responseJson.isBlank()) {
            tx.setStatus(PaymentLinkStatus.FAILED);
            tx.setRspCode("99");
            tx.setRspMessage("Empty response from VNPAY");
            txRepository.save(tx);
            result.setSuccess(false);
            result.setRspCode("99");
            result.setRspMessage("Empty response from VNPAY");
            return result;
        }

        JsonObject resp;
        try {
            resp = JsonParser.parseString(responseJson).getAsJsonObject();
        } catch (Exception ex) {
            tx.setStatus(PaymentLinkStatus.FAILED);
            tx.setRspCode("99");
            tx.setRspMessage("Invalid JSON response from VNPAY");
            txRepository.save(tx);
            result.setSuccess(false);
            result.setRspCode("99");
            result.setRspMessage("Invalid JSON response from VNPAY");
            return result;
        }
        String rspCode = getString(resp, "rspCode");
        String rspMessage = getString(resp, "rspMessage");
        result.setRspCode(rspCode);
        result.setRspMessage(rspMessage);
        result.setSuccess("00".equals(rspCode));

        tx.setRspCode(rspCode);
        tx.setRspMessage(rspMessage);

        if (!result.isSuccess()) {
            tx.setStatus(PaymentLinkStatus.FAILED);
            txRepository.save(tx);
            return result;
        }

        if (resp.has("data") && resp.get("data").isJsonObject()) {
            JsonObject data = resp.getAsJsonObject("data");
            result.setBtnId(getString(data, "btnId"));
            result.setPayLink(getString(data, "payLink"));
            tx.setBtnId(result.getBtnId());
            tx.setPayLink(result.getPayLink());
        }
        txRepository.save(tx);
        return result;
    }

    @Transactional
    public ActionResult cancelPaymentLink(String btnId, String modifiedBy) {
        if (btnId == null || btnId.isBlank()) {
            throw new IllegalArgumentException("btnId không được để trống.");
        }
        String reqId = generateReqId();
        String jwt = authenticate();

        JsonObject payload = new JsonObject();
        payload.addProperty("reqId", reqId);
        payload.addProperty("btnId", btnId);
        payload.addProperty("modifiedBy", defaultString(modifiedBy, "demo"));

        long startMs = System.currentTimeMillis();
        String url = config.getApiUrl() + "/cancel-payment-link";
        String responseJson = plWebClient.post()
                .uri("/cancel-payment-link")
                .header("Authorization", jwt)
                .header("Content-Type", "application/json")
                .bodyValue(payload.toString())
                .exchangeToMono(response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("")
                        .map(body -> {
                            auditLogService.logOutbound(
                                    VNPayAuditFlow.PAYMENTLINK,
                                    "PL_CANCEL_PAYMENT_LINK",
                                    btnId,
                                    url,
                                    "POST",
                                    payload.toString(),
                                    response.statusCode().value(),
                                    body,
                                    System.currentTimeMillis() - startMs,
                                    response.statusCode().isError() ? "HTTP " + response.statusCode().value() : null
                            );
                            return body;
                        }))
                .block();

        ActionResult result = new ActionResult();
        result.setRawResponse(responseJson);

        if (responseJson == null || responseJson.isBlank()) {
            result.setSuccess(false);
            result.setRspCode("99");
            result.setRspMessage("Empty response from VNPAY");
            return result;
        }

        JsonObject resp;
        try {
            resp = JsonParser.parseString(responseJson).getAsJsonObject();
        } catch (Exception ex) {
            result.setSuccess(false);
            result.setRspCode("99");
            result.setRspMessage("Invalid JSON response from VNPAY");
            return result;
        }
        String rspCode = getString(resp, "rspCode");
        String rspMessage = getString(resp, "rspMessage");
        result.setRspCode(rspCode);
        result.setRspMessage(rspMessage);
        result.setSuccess("00".equals(rspCode));

        Optional<PaymentLinkTransaction> txOpt = txRepository.findByBtnId(btnId);
        txOpt.ifPresent(tx -> {
            tx.setRawCancel(responseJson);
            tx.setRspCode(rspCode);
            tx.setRspMessage(rspMessage);
            if ("00".equals(rspCode)) {
                tx.setStatus(PaymentLinkStatus.CANCELLED);
            }
            txRepository.save(tx);
        });

        return result;
    }

    private String authenticate() {
        long startMs = System.currentTimeMillis();
        JsonObject json = new JsonObject();
        json.addProperty("clientId", config.getClientId());
        json.addProperty("username", config.getUsername());
        json.addProperty("password", config.getPassword());
        json.addProperty("clientSecret", config.getClientSecret());

        String url = config.getApiUrl() + "/authenticate";
        String responseJson = plWebClient.post()
                .uri("/authenticate")
                .header("Content-Type", "application/json")
                .bodyValue(json.toString())
                .exchangeToMono(response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("")
                        .map(body -> {
                            auditLogService.logOutbound(
                                    VNPayAuditFlow.PAYMENTLINK,
                                    "PL_AUTH",
                                    null,
                                    url,
                                    "POST",
                                    json.toString(),
                                    response.statusCode().value(),
                                    body,
                                    System.currentTimeMillis() - startMs,
                                    response.statusCode().isError() ? "HTTP " + response.statusCode().value() : null
                            );
                            return body;
                        }))
                .block();

        if (responseJson == null || responseJson.isBlank()) {
            throw new IllegalStateException("Empty auth response from VNPAY.");
        }
        JsonObject resp;
        try {
            resp = JsonParser.parseString(responseJson).getAsJsonObject();
        } catch (Exception ex) {
            throw new IllegalStateException("Invalid JSON auth response from VNPAY.");
        }
        String rspCode = getString(resp, "rspCode");
        String rspMsg = getString(resp, "rspMsg");
        JsonObject data = resp.has("data") && resp.get("data").isJsonObject() ? resp.getAsJsonObject("data") : null;
        String accessToken = getString(data, "accessToken");
        String tokenType = getString(data, "tokenType");

        // Some sandbox responses return only { data: { accessToken, ... } } without rspCode.
        boolean successByRspCode = "00".equals(rspCode);
        boolean successByToken = (rspCode == null || rspCode.isBlank())
                && accessToken != null && !accessToken.isBlank()
                && tokenType != null && !tokenType.isBlank();

        if (successByRspCode || successByToken) {
            return tokenType + " " + accessToken;
        }

        String safeRaw = maskAuthTokens(responseJson);
        String msg = (rspMsg == null || rspMsg.isBlank())
                ? ("Auth failed with rspCode=" + rspCode + ". Raw response=" + safeRaw)
                : ("Auth failed with rspCode=" + rspCode + " rspMsg=" + rspMsg + ". Raw response=" + safeRaw);
        throw new IllegalStateException(msg);
    }

    private String maskAuthTokens(String responseJson) {
        if (responseJson == null || responseJson.isBlank()) {
            return responseJson;
        }
        try {
            JsonObject obj = JsonParser.parseString(responseJson).getAsJsonObject();
            if (obj.has("data") && obj.get("data").isJsonObject()) {
                JsonObject data = obj.getAsJsonObject("data");
                if (data.has("accessToken")) {
                    data.addProperty("accessToken", "****");
                }
                if (data.has("refreshToken")) {
                    data.addProperty("refreshToken", "****");
                }
            }
            return obj.toString();
        } catch (Exception ex) {
            return responseJson;
        }
    }

    private String getString(JsonObject obj, String key) {
        if (obj == null || !obj.has(key)) {
            return null;
        }
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return null;
        }
        try {
            return el.getAsString();
        } catch (Exception ex) {
            return null;
        }
    }

    private String normalizeCurrCode(String currCode) {
        if (currCode == null || currCode.isBlank()) {
            return "VND";
        }
        String upper = currCode.trim().toUpperCase(Locale.ROOT);
        return upper.length() > 5 ? "VND" : upper;
    }

    private String normalizeLocale(String locale) {
        if (locale == null || locale.isBlank()) {
            return "vn";
        }
        String v = locale.trim().toLowerCase(Locale.ROOT);
        return ("en".equals(v) || "vn".equals(v)) ? v : "vn";
    }

    private String defaultString(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value;
    }

    // --- DTOs ---
    public static class CreatePaymentLinkRequest {
        private String reqId;
        private String prodId;
        private String prodName;
        private long amountVnd;
        private String currCode;
        private String fromDate;
        private String toDate;
        private String version;
        private String createdBy;
        private String custName;
        private String custEmail;
        private String custMobile;
        private String custAddress;
        private String locale;

        public String getReqId() { return reqId; }
        public void setReqId(String reqId) { this.reqId = reqId; }
        public String getProdId() { return prodId; }
        public void setProdId(String prodId) { this.prodId = prodId; }
        public String getProdName() { return prodName; }
        public void setProdName(String prodName) { this.prodName = prodName; }
        public long getAmountVnd() { return amountVnd; }
        public void setAmountVnd(long amountVnd) { this.amountVnd = amountVnd; }
        public String getCurrCode() { return currCode; }
        public void setCurrCode(String currCode) { this.currCode = currCode; }
        public String getFromDate() { return fromDate; }
        public void setFromDate(String fromDate) { this.fromDate = fromDate; }
        public String getToDate() { return toDate; }
        public void setToDate(String toDate) { this.toDate = toDate; }
        public String getVersion() { return version; }
        public void setVersion(String version) { this.version = version; }
        public String getCreatedBy() { return createdBy; }
        public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
        public String getCustName() { return custName; }
        public void setCustName(String custName) { this.custName = custName; }
        public String getCustEmail() { return custEmail; }
        public void setCustEmail(String custEmail) { this.custEmail = custEmail; }
        public String getCustMobile() { return custMobile; }
        public void setCustMobile(String custMobile) { this.custMobile = custMobile; }
        public String getCustAddress() { return custAddress; }
        public void setCustAddress(String custAddress) { this.custAddress = custAddress; }
        public String getLocale() { return locale; }
        public void setLocale(String locale) { this.locale = locale; }
    }

    public static class CreatePaymentLinkResult {
        private boolean success;
        private String reqId;
        private String rspCode;
        private String rspMessage;
        private String btnId;
        private String payLink;
        private String rawResponse;

        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        public String getReqId() { return reqId; }
        public void setReqId(String reqId) { this.reqId = reqId; }
        public String getRspCode() { return rspCode; }
        public void setRspCode(String rspCode) { this.rspCode = rspCode; }
        public String getRspMessage() { return rspMessage; }
        public void setRspMessage(String rspMessage) { this.rspMessage = rspMessage; }
        public String getBtnId() { return btnId; }
        public void setBtnId(String btnId) { this.btnId = btnId; }
        public String getPayLink() { return payLink; }
        public void setPayLink(String payLink) { this.payLink = payLink; }
        public String getRawResponse() { return rawResponse; }
        public void setRawResponse(String rawResponse) { this.rawResponse = rawResponse; }
    }

    public static class ActionResult {
        private boolean success;
        private String rspCode;
        private String rspMessage;
        private String rawResponse;

        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        public String getRspCode() { return rspCode; }
        public void setRspCode(String rspCode) { this.rspCode = rspCode; }
        public String getRspMessage() { return rspMessage; }
        public void setRspMessage(String rspMessage) { this.rspMessage = rspMessage; }
        public String getRawResponse() { return rawResponse; }
        public void setRawResponse(String rawResponse) { this.rawResponse = rawResponse; }
    }
}

