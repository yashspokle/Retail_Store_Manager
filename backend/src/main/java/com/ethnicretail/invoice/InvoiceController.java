package com.ethnicretail.invoice;

import com.ethnicretail.invoice.InvoiceDtos.InvoiceDto;
import com.ethnicretail.invoice.InvoiceDtos.InvoiceFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @GetMapping("/{id}")
    public InvoiceDto getInvoice(@PathVariable UUID id) {
        return invoiceService.getInvoice(id);
    }

    @GetMapping("/by-sale/{saleId}")
    public InvoiceDto getBySaleId(@PathVariable UUID saleId) {
        return invoiceService.getBySaleId(saleId);
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> downloadPdf(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "A4") InvoiceFormat format
    ) {
        InvoiceDto meta = invoiceService.getInvoice(id);
        byte[] pdf = invoiceService.generatePdf(id, format);
        String filename = meta.invoiceNumber() + "-" + format.name() + ".pdf";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
