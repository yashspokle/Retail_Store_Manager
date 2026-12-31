package com.ethnicretail.invoice;

import com.ethnicretail.invoice.InvoiceDtos.InvoiceFormat;
import com.ethnicretail.invoice.InvoiceDtos.InvoiceSnapshot;
import com.ethnicretail.invoice.InvoiceDtos.InvoiceSnapshotItem;
import com.ethnicretail.invoice.InvoiceDtos.InvoiceSnapshotPayment;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Service
public class InvoicePdfService {

    private static final Color MAROON = new Color(120, 31, 59);      // #781F3B
    private static final Color GOLD = new Color(214, 166, 66);       // #D6A642
    private static final Color IVORY = new Color(248, 235, 217);     // #F8EBD9
    private static final Color CHARCOAL = new Color(36, 26, 30);
    private static final Color MUTED = new Color(100, 90, 95);
    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a").withZone(ZoneId.of("Asia/Kolkata"));

    public byte[] renderPdf(InvoiceSnapshot snapshot, InvoiceFormat format) {
        if (format == InvoiceFormat.THERMAL_80MM) {
            return renderThermal80mm(snapshot);
        }
        return renderA4(snapshot);
    }

    private byte[] renderA4(InvoiceSnapshot s) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 32, 32, 28, 28);
        try {
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font titleFont = new Font(Font.HELVETICA, 18, Font.BOLD, Color.WHITE);
            Font tagFont = new Font(Font.HELVETICA, 9, Font.ITALIC, IVORY);
            Font headerLabel = new Font(Font.HELVETICA, 10, Font.BOLD, MAROON);
            Font bodyFont = new Font(Font.HELVETICA, 9, Font.NORMAL, CHARCOAL);
            Font boldFont = new Font(Font.HELVETICA, 9, Font.BOLD, CHARCOAL);
            Font smallMuted = new Font(Font.HELVETICA, 8, Font.NORMAL, MUTED);
            Font thFont = new Font(Font.HELVETICA, 8.5f, Font.BOLD, Color.WHITE);

            // Header Banner
            PdfPTable banner = new PdfPTable(new float[]{2.2f, 1.3f});
            banner.setWidthPercentage(100);

            PdfPCell brandCell = new PdfPCell();
            brandCell.setBackgroundColor(MAROON);
            brandCell.setPadding(14);
            brandCell.setBorderColor(GOLD);
            brandCell.setBorderWidthBottom(2.5f);
            brandCell.setBorderWidthTop(0);
            brandCell.setBorderWidthLeft(0);
            brandCell.setBorderWidthRight(0);
            brandCell.addElement(new Paragraph(s.shopName(), titleFont));
            if (s.tagline() != null && !s.tagline().isBlank()) {
                brandCell.addElement(new Paragraph(s.tagline(), tagFont));
            }
            if (s.shopAddress() != null) {
                brandCell.addElement(new Paragraph(s.shopAddress(), new Font(Font.HELVETICA, 8, Font.NORMAL, IVORY)));
            }
            if (s.shopPhone() != null || s.gstin() != null) {
                String contactLine = (s.shopPhone() != null ? "Ph: " + s.shopPhone() + "  " : "")
                        + (s.gstEnabled() && s.gstin() != null ? "GSTIN: " + s.gstin() : "");
                brandCell.addElement(new Paragraph(contactLine.trim(), new Font(Font.HELVETICA, 8, Font.BOLD, GOLD)));
            }
            banner.addCell(brandCell);

            PdfPCell invCell = new PdfPCell();
            invCell.setBackgroundColor(MAROON);
            invCell.setPadding(14);
            invCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            invCell.setBorderColor(GOLD);
            invCell.setBorderWidthBottom(2.5f);
            invCell.setBorderWidthTop(0);
            invCell.setBorderWidthLeft(0);
            invCell.setBorderWidthRight(0);
            Paragraph invHeading = new Paragraph(s.gstEnabled() ? "TAX INVOICE" : "RETAIL INVOICE",
                    new Font(Font.HELVETICA, 12, Font.BOLD, GOLD));
            invHeading.setAlignment(Element.ALIGN_RIGHT);
            invCell.addElement(invHeading);

            Paragraph invNo = new Paragraph("No: " + s.invoiceNumber(),
                    new Font(Font.HELVETICA, 10, Font.BOLD, Color.WHITE));
            invNo.setAlignment(Element.ALIGN_RIGHT);
            invCell.addElement(invNo);

            Paragraph invDate = new Paragraph("Date: " + DATE_FMT.format(s.issuedAt()),
                    new Font(Font.HELVETICA, 8, Font.NORMAL, IVORY));
            invDate.setAlignment(Element.ALIGN_RIGHT);
            invCell.addElement(invDate);

            Paragraph cashierP = new Paragraph("Cashier: " + s.cashierName(),
                    new Font(Font.HELVETICA, 8, Font.NORMAL, IVORY));
            cashierP.setAlignment(Element.ALIGN_RIGHT);
            invCell.addElement(cashierP);

            banner.addCell(invCell);
            doc.add(banner);
            doc.add(Chunk.NEWLINE);

            // Customer & Billing Meta
            PdfPTable meta = new PdfPTable(new float[]{1.5f, 1.5f});
            meta.setWidthPercentage(100);
            PdfPCell custBox = new PdfPCell();
            custBox.setBackgroundColor(IVORY);
            custBox.setPadding(8);
            custBox.setBorderColor(GOLD);
            custBox.addElement(new Paragraph("Billed To", headerLabel));
            custBox.addElement(new Paragraph(s.customerName() != null ? s.customerName() : "Walk-in Customer", boldFont));
            if (s.customerMobile() != null) {
                custBox.addElement(new Paragraph("Mobile: " + s.customerMobile(), bodyFont));
            }
            if (s.customerAddress() != null && !s.customerAddress().isBlank()) {
                custBox.addElement(new Paragraph(s.customerAddress(), smallMuted));
            }
            meta.addCell(custBox);

            PdfPCell taxMetaBox = new PdfPCell();
            taxMetaBox.setBackgroundColor(IVORY);
            taxMetaBox.setPadding(8);
            taxMetaBox.setBorderColor(GOLD);
            taxMetaBox.addElement(new Paragraph("Invoice Details", headerLabel));
            taxMetaBox.addElement(new Paragraph("Pricing Mode: " + s.pricingMode(), bodyFont));
            taxMetaBox.addElement(new Paragraph("Supply Type: " + (s.interState() ? "Inter-State (IGST)" : "Intra-State (CGST/SGST)"), bodyFont));
            taxMetaBox.addElement(new Paragraph("GST Status: " + (s.gstEnabled() ? "GST Applicable" : "Non-GST / Exempt"), bodyFont));
            meta.addCell(taxMetaBox);
            doc.add(meta);
            doc.add(Chunk.NEWLINE);

            // Line items table
            PdfPTable itemsTable = new PdfPTable(new float[]{0.5f, 2.7f, 0.9f, 0.6f, 1.0f, 0.9f, 0.8f, 1.1f});
            itemsTable.setWidthPercentage(100);
            String[] headers = {"#", "Item / Variant", "HSN", "Qty", "Rate (INR)", "Disc.", "GST %", "Amount (INR)"};
            for (int i = 0; i < headers.length; i++) {
                PdfPCell hCell = new PdfPCell(new Phrase(headers[i], thFont));
                hCell.setBackgroundColor(MAROON);
                hCell.setPadding(6);
                hCell.setBorderColor(GOLD);
                hCell.setHorizontalAlignment(i >= 3 ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
                itemsTable.addCell(hCell);
            }

            int idx = 1;
            for (InvoiceSnapshotItem item : s.items()) {
                String variantDesc = item.productName()
                        + "\nSKU: " + item.sku()
                        + (item.colour() != null ? " | " + item.colour() : "")
                        + (item.size() != null ? " | " + item.size() : "");
                addCell(itemsTable, String.valueOf(idx++), bodyFont, Element.ALIGN_LEFT);
                addCell(itemsTable, variantDesc, bodyFont, Element.ALIGN_LEFT);
                addCell(itemsTable, item.hsnCode() != null ? item.hsnCode() : "-", bodyFont, Element.ALIGN_LEFT);
                addCell(itemsTable, String.valueOf(item.quantity()), bodyFont, Element.ALIGN_RIGHT);
                addCell(itemsTable, fmt(item.unitPrice()), bodyFont, Element.ALIGN_RIGHT);
                addCell(itemsTable, fmt(item.itemDiscount()), bodyFont, Element.ALIGN_RIGHT);
                addCell(itemsTable, s.gstEnabled() ? item.gstRate().toPlainString() + "%" : "0%", bodyFont, Element.ALIGN_RIGHT);
                addCell(itemsTable, fmt(item.lineTotal()), boldFont, Element.ALIGN_RIGHT);
            }
            doc.add(itemsTable);
            doc.add(Chunk.NEWLINE);

            // Totals & Payment Breakdown
            PdfPTable bottom = new PdfPTable(new float[]{1.4f, 1.2f});
            bottom.setWidthPercentage(100);

            PdfPCell leftCell = new PdfPCell();
            leftCell.setBorder(Rectangle.NO_BORDER);
            leftCell.setPaddingRight(12);
            leftCell.addElement(new Paragraph("Amount in Words:", headerLabel));
            leftCell.addElement(new Paragraph(s.amountInWords(), boldFont));
            leftCell.addElement(Chunk.NEWLINE);
            leftCell.addElement(new Paragraph("Payment Details:", headerLabel));
            for (InvoiceSnapshotPayment p : s.payments()) {
                leftCell.addElement(new Paragraph(
                        p.method() + ": INR " + fmt(p.amount()) + " (" + p.status() + ")"
                                + (p.reference() != null && !p.reference().isBlank() ? " Ref: " + p.reference() : ""),
                        bodyFont));
            }
            bottom.addCell(leftCell);

            PdfPCell rightCell = new PdfPCell();
            rightCell.setBackgroundColor(IVORY);
            rightCell.setBorderColor(GOLD);
            rightCell.setPadding(8);
            PdfPTable sumTable = new PdfPTable(new float[]{1.4f, 1.0f});
            sumTable.setWidthPercentage(100);
            addSummaryRow(sumTable, "Gross Total", "INR " + fmt(s.grossAmount()), bodyFont);
            if (s.totalDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
                addSummaryRow(sumTable, "Total Discounts", "- INR " + fmt(s.totalDiscountAmount()), bodyFont);
            }
            addSummaryRow(sumTable, "Taxable Value", "INR " + fmt(s.taxableAmount()), bodyFont);
            if (s.gstEnabled()) {
                if (s.igstAmount().compareTo(BigDecimal.ZERO) > 0) {
                    addSummaryRow(sumTable, "IGST", "INR " + fmt(s.igstAmount()), bodyFont);
                } else {
                    addSummaryRow(sumTable, "CGST", "INR " + fmt(s.cgstAmount()), bodyFont);
                    addSummaryRow(sumTable, "SGST", "INR " + fmt(s.sgstAmount()), bodyFont);
                }
            }
            addSummaryRow(sumTable, "Net Payable", "INR " + fmt(s.netPayableAmount()),
                    new Font(Font.HELVETICA, 11, Font.BOLD, MAROON));
            addSummaryRow(sumTable, "Amount Paid", "INR " + fmt(s.paidAmount()), boldFont);
            rightCell.addElement(sumTable);
            bottom.addCell(rightCell);

            doc.add(bottom);
            doc.add(Chunk.NEWLINE);

            // Policies & Footer
            if (s.returnPolicy() != null && !s.returnPolicy().isBlank()) {
                doc.add(new Paragraph("Return & Exchange Policy: " + s.returnPolicy(), smallMuted));
            }
            if (s.termsAndConditions() != null && !s.termsAndConditions().isBlank()) {
                doc.add(new Paragraph("Terms & Conditions: " + s.termsAndConditions(), smallMuted));
            }
            if (s.receiptFooterMessage() != null && !s.receiptFooterMessage().isBlank()) {
                Paragraph foot = new Paragraph(s.receiptFooterMessage(), new Font(Font.HELVETICA, 9, Font.BOLD, MAROON));
                foot.setAlignment(Element.ALIGN_CENTER);
                foot.setSpacingBefore(10);
                doc.add(foot);
            }

            doc.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("Failed to generate A4 PDF invoice", e);
        }
        return baos.toByteArray();
    }

    private byte[] renderThermal80mm(InvoiceSnapshot s) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        // 80mm ≈ 226.77pt width; generous height for thermal roll
        Rectangle thermalSize = new Rectangle(226f, 780f);
        Document doc = new Document(thermalSize, 10, 10, 12, 12);
        try {
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font shopFont = new Font(Font.HELVETICA, 11, Font.BOLD, Color.BLACK);
            Font bold = new Font(Font.HELVETICA, 8, Font.BOLD, Color.BLACK);
            Font normal = new Font(Font.HELVETICA, 7.5f, Font.NORMAL, Color.BLACK);
            Font small = new Font(Font.HELVETICA, 6.8f, Font.NORMAL, Color.DARK_GRAY);

            Paragraph shop = new Paragraph(s.shopName(), shopFont);
            shop.setAlignment(Element.ALIGN_CENTER);
            doc.add(shop);

            if (s.shopAddress() != null && !s.shopAddress().isBlank()) {
                Paragraph addr = new Paragraph(s.shopAddress(), small);
                addr.setAlignment(Element.ALIGN_CENTER);
                doc.add(addr);
            }
            if (s.shopPhone() != null) {
                Paragraph ph = new Paragraph("Tel: " + s.shopPhone(), small);
                ph.setAlignment(Element.ALIGN_CENTER);
                doc.add(ph);
            }
            if (s.gstEnabled() && s.gstin() != null) {
                Paragraph gst = new Paragraph("GSTIN: " + s.gstin(), bold);
                gst.setAlignment(Element.ALIGN_CENTER);
                doc.add(gst);
            }

            doc.add(new Paragraph("----------------------------------------", normal));
            doc.add(new Paragraph("Bill No: " + s.invoiceNumber(), bold));
            doc.add(new Paragraph("Date: " + DATE_FMT.format(s.issuedAt()), normal));
            doc.add(new Paragraph("Cashier: " + s.cashierName(), normal));
            doc.add(new Paragraph("Customer: " + (s.customerName() != null ? s.customerName() : "Walk-in")
                    + (s.customerMobile() != null ? " (" + s.customerMobile() + ")" : ""), normal));
            doc.add(new Paragraph("----------------------------------------", normal));

            PdfPTable table = new PdfPTable(new float[]{2.4f, 0.6f, 1.0f, 1.1f});
            table.setWidthPercentage(100);
            addThermalCell(table, "Item", bold, Element.ALIGN_LEFT);
            addThermalCell(table, "Qty", bold, Element.ALIGN_RIGHT);
            addThermalCell(table, "Rate", bold, Element.ALIGN_RIGHT);
            addThermalCell(table, "Total", bold, Element.ALIGN_RIGHT);

            for (InvoiceSnapshotItem item : s.items()) {
                String label = item.productName() + " (" + item.sku() + ")";
                addThermalCell(table, label, normal, Element.ALIGN_LEFT);
                addThermalCell(table, String.valueOf(item.quantity()), normal, Element.ALIGN_RIGHT);
                addThermalCell(table, fmt(item.unitPrice()), normal, Element.ALIGN_RIGHT);
                addThermalCell(table, fmt(item.lineTotal()), normal, Element.ALIGN_RIGHT);
            }
            doc.add(table);

            doc.add(new Paragraph("----------------------------------------", normal));
            doc.add(new Paragraph("Gross:        INR " + fmt(s.grossAmount()), normal));
            if (s.totalDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
                doc.add(new Paragraph("Discount:    -INR " + fmt(s.totalDiscountAmount()), normal));
            }
            if (s.gstEnabled()) {
                doc.add(new Paragraph("Taxable:      INR " + fmt(s.taxableAmount()), normal));
                if (s.igstAmount().compareTo(BigDecimal.ZERO) > 0) {
                    doc.add(new Paragraph("IGST:         INR " + fmt(s.igstAmount()), normal));
                } else {
                    doc.add(new Paragraph("CGST+SGST:    INR " + fmt(s.cgstAmount().add(s.sgstAmount())), normal));
                }
            }
            doc.add(new Paragraph("NET PAYABLE:  INR " + fmt(s.netPayableAmount()), new Font(Font.HELVETICA, 9.5f, Font.BOLD, Color.BLACK)));
            doc.add(new Paragraph("----------------------------------------", normal));

            for (InvoiceSnapshotPayment p : s.payments()) {
                doc.add(new Paragraph(p.method() + " [" + p.status() + "]: INR " + fmt(p.amount()), normal));
            }
            doc.add(new Paragraph("----------------------------------------", normal));

            if (s.returnPolicy() != null && !s.returnPolicy().isBlank()) {
                doc.add(new Paragraph(s.returnPolicy(), small));
            }
            if (s.receiptFooterMessage() != null && !s.receiptFooterMessage().isBlank()) {
                Paragraph thanks = new Paragraph(s.receiptFooterMessage(), bold);
                thanks.setAlignment(Element.ALIGN_CENTER);
                thanks.setSpacingBefore(4);
                doc.add(thanks);
            }
            doc.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("Failed to generate 80mm thermal receipt PDF", e);
        }
        return baos.toByteArray();
    }

    private void addCell(PdfPTable table, String text, Font font, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(5);
        cell.setBorderColor(new Color(230, 218, 200));
        cell.setHorizontalAlignment(align);
        table.addCell(cell);
    }

    private void addThermalCell(PdfPTable table, String text, Font font, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(2);
        cell.setHorizontalAlignment(align);
        table.addCell(cell);
    }

    private void addSummaryRow(PdfPTable table, String label, String value, Font font) {
        PdfPCell l = new PdfPCell(new Phrase(label, font));
        l.setBorder(Rectangle.NO_BORDER);
        l.setPadding(3);
        table.addCell(l);

        PdfPCell v = new PdfPCell(new Phrase(value, font));
        v.setBorder(Rectangle.NO_BORDER);
        v.setPadding(3);
        v.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.addCell(v);
    }

    private String fmt(BigDecimal val) {
        return val != null ? val.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString() : "0.00";
    }
}
