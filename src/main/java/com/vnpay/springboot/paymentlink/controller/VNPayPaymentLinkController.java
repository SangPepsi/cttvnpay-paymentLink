package com.vnpay.springboot.paymentlink.controller;

import com.vnpay.springboot.Config.VNPayPaymentLinkConfig;
import com.vnpay.springboot.paymentlink.service.VNPayPaymentLinkService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/vnpay/paymentlink")
public class VNPayPaymentLinkController {

    private final VNPayPaymentLinkService paymentLinkService;
    private final VNPayPaymentLinkConfig paymentLinkConfig;

    public VNPayPaymentLinkController(
            VNPayPaymentLinkService paymentLinkService,
            VNPayPaymentLinkConfig paymentLinkConfig) {
        this.paymentLinkService = paymentLinkService;
        this.paymentLinkConfig = paymentLinkConfig;
    }

    public static class CreatePaymentLinkForm {
        private String reqId;

        @NotBlank
        private String prodId;

        @NotBlank
        private String prodName;

        @Min(1000)
        private Long amountVnd;

        @NotBlank
        private String currCode;

        @NotBlank
        private String fromDate;

        private String toDate;

        @NotBlank
        private String locale;

        @NotBlank
        private String createdBy;

        @NotBlank
        private String custName;

        @NotBlank
        @Email
        private String custEmail;

        @NotBlank
        private String custMobile;

        @NotBlank
        private String custAddress;

        public String getReqId() { return reqId; }
        public void setReqId(String reqId) { this.reqId = reqId; }
        public String getProdId() { return prodId; }
        public void setProdId(String prodId) { this.prodId = prodId; }
        public String getProdName() { return prodName; }
        public void setProdName(String prodName) { this.prodName = prodName; }
        public Long getAmountVnd() { return amountVnd; }
        public void setAmountVnd(Long amountVnd) { this.amountVnd = amountVnd; }
        public String getCurrCode() { return currCode; }
        public void setCurrCode(String currCode) { this.currCode = currCode; }
        public String getFromDate() { return fromDate; }
        public void setFromDate(String fromDate) { this.fromDate = fromDate; }
        public String getToDate() { return toDate; }
        public void setToDate(String toDate) { this.toDate = toDate; }
        public String getLocale() { return locale; }
        public void setLocale(String locale) { this.locale = locale; }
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
    }

    @GetMapping("/create")
    public String showCreateForm(Model model) {
        model.addAttribute("form", defaultCreateForm());
        model.addAttribute("defaultVersion", paymentLinkConfig.getVersion());
        return "vnpay_paymentlink_create";
    }

    @PostMapping("/create")
    public String create(
            @Valid @ModelAttribute("form") CreatePaymentLinkForm form,
            BindingResult bindingResult,
            Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("error", "Vui lòng kiểm tra lại thông tin khởi tạo Payment Link.");
            model.addAttribute("defaultVersion", paymentLinkConfig.getVersion());
            return "vnpay_paymentlink_create";
        }
        try {
            VNPayPaymentLinkService.CreatePaymentLinkRequest req = new VNPayPaymentLinkService.CreatePaymentLinkRequest();
            req.setReqId(form.getReqId());
            req.setProdId(form.getProdId());
            req.setProdName(form.getProdName());
            req.setAmountVnd(form.getAmountVnd() == null ? 0 : form.getAmountVnd());
            req.setCurrCode(form.getCurrCode());
            req.setFromDate(form.getFromDate());
            req.setToDate(form.getToDate());
            req.setLocale(form.getLocale());
            req.setCreatedBy(form.getCreatedBy());
            req.setCustName(form.getCustName());
            req.setCustEmail(form.getCustEmail());
            req.setCustMobile(form.getCustMobile());
            req.setCustAddress(form.getCustAddress());

            VNPayPaymentLinkService.CreatePaymentLinkResult result = paymentLinkService.createPaymentLink(req);
            model.addAttribute("result", result);
            return "vnpay_paymentlink_create_result";
        } catch (RuntimeException ex) {
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("defaultVersion", paymentLinkConfig.getVersion());
            return "vnpay_paymentlink_create";
        }
    }

    public static class CancelPaymentLinkForm {
        @NotBlank
        private String btnId;
        @NotBlank
        private String modifiedBy;

        public String getBtnId() { return btnId; }
        public void setBtnId(String btnId) { this.btnId = btnId; }
        public String getModifiedBy() { return modifiedBy; }
        public void setModifiedBy(String modifiedBy) { this.modifiedBy = modifiedBy; }
    }

    @GetMapping("/cancel")
    public String showCancelForm(Model model) {
        CancelPaymentLinkForm f = new CancelPaymentLinkForm();
        f.setModifiedBy(paymentLinkConfig.getUsername());
        model.addAttribute("form", f);
        return "vnpay_paymentlink_cancel";
    }

    @PostMapping("/cancel")
    public String cancel(
            @Valid @ModelAttribute("form") CancelPaymentLinkForm form,
            BindingResult bindingResult,
            Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("error", "Vui lòng nhập btnId và modifiedBy.");
            return "vnpay_paymentlink_cancel";
        }
        try {
            VNPayPaymentLinkService.ActionResult result = paymentLinkService.cancelPaymentLink(form.getBtnId(), form.getModifiedBy());
            model.addAttribute("result", result);
            model.addAttribute("btnId", form.getBtnId());
            return "vnpay_paymentlink_action_result";
        } catch (RuntimeException ex) {
            model.addAttribute("error", ex.getMessage());
            return "vnpay_paymentlink_cancel";
        }
    }

    private CreatePaymentLinkForm defaultCreateForm() {
        CreatePaymentLinkForm f = new CreatePaymentLinkForm();
        f.setReqId(paymentLinkService.generateReqId());
        f.setProdId(paymentLinkService.generateProdId());
        f.setProdName("San pham demo");
        f.setAmountVnd(10000L);
        f.setCurrCode("VND");
        f.setFromDate(paymentLinkService.defaultFromDateNow());
        f.setToDate("");
        f.setLocale("vn");
        f.setCreatedBy(paymentLinkConfig.getUsername());
        f.setCustName("Demo User");
        f.setCustEmail("demo@example.com");
        f.setCustMobile("0987654321");
        f.setCustAddress("Ha Noi");
        return f;
    }
}

