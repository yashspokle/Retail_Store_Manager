package com.ethnicretail.payment;

import com.ethnicretail.billing.BillingDtos.PaymentDto;
import com.ethnicretail.payment.PaymentDtos.AddPaymentRequest;
import com.ethnicretail.payment.PaymentDtos.UpiCallbackRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/sales/{id}/payments")
    public List<PaymentDto> listPayments(@PathVariable UUID id) {
        return paymentService.listSalePayments(id);
    }

    @PostMapping("/sales/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentDto addPayment(@PathVariable UUID id, @Valid @RequestBody AddPaymentRequest request) {
        return paymentService.addPayment(id, request);
    }

    @PostMapping("/payments/upi/callback")
    public PaymentDto upiCallback(
            @RequestHeader(value = "X-Signature", required = false) String signature,
            @Valid @RequestBody UpiCallbackRequest request
    ) {
        return paymentService.verifyUpiCallback(request, signature);
    }
}
