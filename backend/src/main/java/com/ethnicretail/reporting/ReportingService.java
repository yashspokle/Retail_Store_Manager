package com.ethnicretail.reporting;

import com.ethnicretail.billing.Sale.SaleStatus;
import com.ethnicretail.common.MoneyUtil;
import com.ethnicretail.payment.Payment.PaymentMethod;
import com.ethnicretail.payment.Payment.PaymentStatus;
import com.ethnicretail.reporting.ReportingDtos.*;
import com.ethnicretail.security.SecurityUtils;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

@Service
public class ReportingService {

    private static final ZoneId STORE_ZONE = ZoneId.of("Asia/Kolkata");
    private static final List<SaleStatus> REVENUE_STATUSES =
            List.of(SaleStatus.COMPLETED, SaleStatus.PARTIALLY_RETURNED, SaleStatus.RETURNED);

    @PersistenceContext
    private EntityManager em;

    private final ExpenseRepository expenseRepository;

    public ReportingService(ExpenseRepository expenseRepository) {
        this.expenseRepository = expenseRepository;
    }

    @Transactional(readOnly = true)
    public DailyReportDto getDailyReport(LocalDate date) {
        UUID storeId = SecurityUtils.currentStoreId();
        LocalDate target = date != null ? date : LocalDate.now(STORE_ZONE);
        OffsetDateTime from = target.atStartOfDay(STORE_ZONE).toOffsetDateTime();
        OffsetDateTime to = target.plusDays(1).atStartOfDay(STORE_ZONE).toOffsetDateTime();

        Object[] salesAgg = aggregateSalesRange(storeId, from, to);
        long totalInvoices = ((Number) salesAgg[0]).longValue();
        BigDecimal grossSales = toMoney(salesAgg[1]);
        BigDecimal discounts = toMoney(salesAgg[2]);
        BigDecimal taxCollected = toMoney(salesAgg[3]);
        BigDecimal netSales = toMoney(salesAgg[4]);

        long productsSold = countProductsSold(storeId, from, to);
        Map<PaymentMethod, BigDecimal> paymentSums = aggregatePaymentsByMethod(storeId, from, to);

        Object[] retAgg = aggregateReturnsRange(storeId, from, to);
        long returnsCount = ((Number) retAgg[0]).longValue();
        BigDecimal refundsTotal = toMoney(retAgg[1]);

        long returningCustomers = countReturningCustomers(storeId, from, to);
        long lowStockCount = countLowStock(storeId);

        return new DailyReportDto(
                target,
                totalInvoices,
                grossSales,
                discounts,
                taxCollected,
                netSales,
                paymentSums.getOrDefault(PaymentMethod.CASH, MoneyUtil.ZERO),
                paymentSums.getOrDefault(PaymentMethod.UPI, MoneyUtil.ZERO),
                paymentSums.getOrDefault(PaymentMethod.CARD, MoneyUtil.ZERO),
                paymentSums.getOrDefault(PaymentMethod.BANK_TRANSFER, MoneyUtil.ZERO),
                paymentSums.getOrDefault(PaymentMethod.CREDIT, MoneyUtil.ZERO),
                productsSold,
                returnsCount,
                refundsTotal,
                MoneyUtil.scale(netSales.subtract(refundsTotal)),
                returningCustomers,
                lowStockCount
        );
    }

    @Transactional(readOnly = true)
    public WeeklyReportDto getWeeklyReport(LocalDate startDate) {
        UUID storeId = SecurityUtils.currentStoreId();
        LocalDate start = startDate != null ? startDate : LocalDate.now(STORE_ZONE).minusDays(6);
        LocalDate end = start.plusDays(6);
        OffsetDateTime from = start.atStartOfDay(STORE_ZONE).toOffsetDateTime();
        OffsetDateTime to = end.plusDays(1).atStartOfDay(STORE_ZONE).toOffsetDateTime();

        Object[] salesAgg = aggregateSalesRange(storeId, from, to);
        long totalTransactions = ((Number) salesAgg[0]).longValue();
        BigDecimal discountExpenditure = toMoney(salesAgg[2]);
        BigDecimal weeklyRevenue = toMoney(salesAgg[4]);

        Object[] retAgg = aggregateReturnsRange(storeId, from, to);
        BigDecimal refundsTotal = toMoney(retAgg[1]);

        long returningCustomers = countReturningCustomers(storeId, from, to);
        long newCustomers = countNewCustomers(storeId, from, to);

        List<TrendPointDto> dailySeries = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate d = start.plusDays(i);
            OffsetDateTime dFrom = d.atStartOfDay(STORE_ZONE).toOffsetDateTime();
            OffsetDateTime dTo = d.plusDays(1).atStartOfDay(STORE_ZONE).toOffsetDateTime();
            Object[] dAgg = aggregateSalesRange(storeId, dFrom, dTo);
            dailySeries.add(new TrendPointDto(d.toString(), toMoney(dAgg[4]), ((Number) dAgg[0]).longValue()));
        }

        List<BestSellerDto> bestSellers = topProducts(storeId, from, to, 10);

        return new WeeklyReportDto(
                start,
                end,
                weeklyRevenue,
                totalTransactions,
                returningCustomers,
                newCustomers,
                discountExpenditure,
                refundsTotal,
                dailySeries,
                bestSellers
        );
    }

    @Transactional(readOnly = true)
    public MonthlyReportDto getMonthlyReport(Integer year, Integer month) {
        UUID storeId = SecurityUtils.currentStoreId();
        LocalDate now = LocalDate.now(STORE_ZONE);
        int y = year != null ? year : now.getYear();
        int m = month != null ? month : now.getMonthValue();
        YearMonth ym = YearMonth.of(y, m);
        OffsetDateTime from = ym.atDay(1).atStartOfDay(STORE_ZONE).toOffsetDateTime();
        OffsetDateTime to = ym.plusMonths(1).atDay(1).atStartOfDay(STORE_ZONE).toOffsetDateTime();

        Object[] salesAgg = aggregateSalesRange(storeId, from, to);
        long totalTransactions = ((Number) salesAgg[0]).longValue();
        BigDecimal totalDiscounts = toMoney(salesAgg[2]);
        BigDecimal totalTax = toMoney(salesAgg[3]);
        BigDecimal monthlyRevenue = toMoney(salesAgg[4]);

        Object[] retAgg = aggregateReturnsRange(storeId, from, to);
        BigDecimal totalRefunds = toMoney(retAgg[1]);
        long newCustomers = countNewCustomers(storeId, from, to);

        List<TrendPointDto> dailyTrends = new ArrayList<>();
        for (int day = 1; day <= ym.lengthOfMonth(); day++) {
            LocalDate d = ym.atDay(day);
            OffsetDateTime dFrom = d.atStartOfDay(STORE_ZONE).toOffsetDateTime();
            OffsetDateTime dTo = d.plusDays(1).atStartOfDay(STORE_ZONE).toOffsetDateTime();
            Object[] dAgg = aggregateSalesRange(storeId, dFrom, dTo);
            dailyTrends.add(new TrendPointDto(String.format("%02d", day), toMoney(dAgg[4]), ((Number) dAgg[0]).longValue()));
        }

        List<PaymentDistributionDto> paymentDistribution = aggregatePaymentDistribution(storeId, from, to);
        List<BestSellerDto> topProducts = topProducts(storeId, from, to, 10);

        return new MonthlyReportDto(
                y, m, monthlyRevenue, totalTransactions, totalTax, totalDiscounts, totalRefunds,
                newCustomers, dailyTrends, paymentDistribution, topProducts
        );
    }

    @Transactional(readOnly = true)
    public YearlyReportDto getYearlyReport(Integer year) {
        UUID storeId = SecurityUtils.currentStoreId();
        int y = year != null ? year : LocalDate.now(STORE_ZONE).getYear();
        OffsetDateTime from = LocalDate.of(y, 1, 1).atStartOfDay(STORE_ZONE).toOffsetDateTime();
        OffsetDateTime to = LocalDate.of(y + 1, 1, 1).atStartOfDay(STORE_ZONE).toOffsetDateTime();

        Object[] salesAgg = aggregateSalesRange(storeId, from, to);
        long totalTransactions = ((Number) salesAgg[0]).longValue();
        BigDecimal totalDiscounts = toMoney(salesAgg[2]);
        BigDecimal totalTax = toMoney(salesAgg[3]);
        BigDecimal yearlyRevenue = toMoney(salesAgg[4]);

        Object[] retAgg = aggregateReturnsRange(storeId, from, to);
        BigDecimal totalRefunds = toMoney(retAgg[1]);

        List<TrendPointDto> monthlyTrends = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            YearMonth ym = YearMonth.of(y, m);
            OffsetDateTime mFrom = ym.atDay(1).atStartOfDay(STORE_ZONE).toOffsetDateTime();
            OffsetDateTime mTo = ym.plusMonths(1).atDay(1).atStartOfDay(STORE_ZONE).toOffsetDateTime();
            Object[] mAgg = aggregateSalesRange(storeId, mFrom, mTo);
            monthlyTrends.add(new TrendPointDto(ym.getMonth().name().substring(0, 3), toMoney(mAgg[4]), ((Number) mAgg[0]).longValue()));
        }

        return new YearlyReportDto(y, yearlyRevenue, totalTransactions, totalTax, totalDiscounts, totalRefunds, monthlyTrends);
    }

    @Transactional(readOnly = true)
    public BreakdownReportDto getBreakdownReport(LocalDate fromDate, LocalDate toDate) {
        UUID storeId = SecurityUtils.currentStoreId();
        LocalDate end = toDate != null ? toDate : LocalDate.now(STORE_ZONE);
        LocalDate start = fromDate != null ? fromDate : end.minusDays(29);
        OffsetDateTime from = start.atStartOfDay(STORE_ZONE).toOffsetDateTime();
        OffsetDateTime to = end.plusDays(1).atStartOfDay(STORE_ZONE).toOffsetDateTime();

        List<BestSellerDto> productWise = topProducts(storeId, from, to, 25);

        @SuppressWarnings("unchecked")
        List<Object[]> catRows = em.createQuery("""
                SELECT c.name, COALESCE(SUM(si.quantity), 0), COALESCE(SUM(si.lineTotal), 0)
                FROM SaleItem si
                JOIN Sale s ON s.id = si.saleId
                JOIN ProductVariant v ON v.id = si.variantId
                JOIN Product p ON p.id = v.productId
                JOIN Category c ON c.id = p.categoryId
                WHERE s.storeId = :storeId
                  AND s.status IN :statuses
                  AND s.saleDate >= :from AND s.saleDate < :to
                GROUP BY c.name
                ORDER BY SUM(si.lineTotal) DESC
                """)
                .setParameter("storeId", storeId)
                .setParameter("statuses", REVENUE_STATUSES)
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList();
        List<CategorySalesDto> categoryWise = catRows.stream()
                .map(r -> new CategorySalesDto((String) r[0], ((Number) r[1]).longValue(), toMoney(r[2])))
                .toList();

        @SuppressWarnings("unchecked")
        List<Object[]> empRows = em.createQuery("""
                SELECT u.id, u.fullName, COUNT(s.id), COALESCE(SUM(s.netPayableAmount), 0)
                FROM Sale s
                JOIN User u ON u.id = s.cashierId
                WHERE s.storeId = :storeId
                  AND s.status IN :statuses
                  AND s.saleDate >= :from AND s.saleDate < :to
                GROUP BY u.id, u.fullName
                ORDER BY SUM(s.netPayableAmount) DESC
                """)
                .setParameter("storeId", storeId)
                .setParameter("statuses", REVENUE_STATUSES)
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList();
        List<EmployeeSalesDto> employeeWise = empRows.stream()
                .map(r -> new EmployeeSalesDto((UUID) r[0], (String) r[1], ((Number) r[2]).longValue(), toMoney(r[3])))
                .toList();

        @SuppressWarnings("unchecked")
        List<Object[]> custRows = em.createQuery("""
                SELECT c.id, c.name, c.mobileNumber, l.completedVisits, l.totalAmountSpent
                FROM CustomerLoyalty l
                JOIN Customer c ON c.id = l.customerId
                WHERE l.storeId = :storeId
                ORDER BY l.totalAmountSpent DESC
                """)
                .setParameter("storeId", storeId)
                .setMaxResults(15)
                .getResultList();
        List<CustomerSpendingDto> customerSpending = custRows.stream()
                .map(r -> new CustomerSpendingDto((UUID) r[0], (String) r[1], (String) r[2],
                        ((Number) r[3]).intValue(), toMoney(r[4])))
                .toList();

        Object[] valRow = (Object[]) em.createQuery("""
                SELECT COUNT(i.id),
                       COALESCE(SUM(i.quantityOnHand), 0),
                       COALESCE(SUM(i.quantityOnHand * v.purchasePrice), 0),
                       COALESCE(SUM(i.quantityOnHand * v.sellingPrice), 0)
                FROM Inventory i
                JOIN ProductVariant v ON v.id = i.variantId
                WHERE i.storeId = :storeId AND v.deletedAt IS NULL AND v.active = true
                """)
                .setParameter("storeId", storeId)
                .getSingleResult();

        long lowStock = countLowStock(storeId);
        InventoryValuationDto valuation = new InventoryValuationDto(
                ((Number) valRow[0]).longValue(),
                ((Number) valRow[1]).longValue(),
                toMoney(valRow[2]),
                toMoney(valRow[3]),
                lowStock
        );

        return new BreakdownReportDto(productWise, categoryWise, employeeWise, customerSpending, valuation);
    }

    @Transactional(readOnly = true)
    public byte[] exportCsv(String type, LocalDate date, LocalDate startDate, Integer year, Integer month) {
        StringBuilder sb = new StringBuilder();
        switch (type.toUpperCase()) {
            case "DAILY" -> {
                DailyReportDto r = getDailyReport(date);
                sb.append("Metric,Value\n")
                        .append("Date,").append(r.date()).append("\n")
                        .append("Total Invoices,").append(r.totalInvoices()).append("\n")
                        .append("Gross Sales,").append(r.grossSales()).append("\n")
                        .append("Discounts,").append(r.discounts()).append("\n")
                        .append("Tax Collected,").append(r.taxCollected()).append("\n")
                        .append("Net Sales,").append(r.netSales()).append("\n")
                        .append("Cash Collections,").append(r.cashCollections()).append("\n")
                        .append("UPI Collections,").append(r.upiCollections()).append("\n")
                        .append("Card Collections,").append(r.cardCollections()).append("\n")
                        .append("Products Sold,").append(r.productsSold()).append("\n")
                        .append("Returns Count,").append(r.returnsCount()).append("\n")
                        .append("Refunds Total,").append(r.refundsTotal()).append("\n")
                        .append("Net After Refunds,").append(r.netAfterRefunds()).append("\n");
            }
            case "WEEKLY" -> {
                WeeklyReportDto r = getWeeklyReport(startDate);
                sb.append("Date,Transactions,Revenue\n");
                for (TrendPointDto pt : r.dailySeries()) {
                    sb.append(pt.label()).append(",").append(pt.transactions()).append(",").append(pt.revenue()).append("\n");
                }
            }
            case "MONTHLY" -> {
                MonthlyReportDto r = getMonthlyReport(year, month);
                sb.append("Day,Transactions,Revenue\n");
                for (TrendPointDto pt : r.dailyTrends()) {
                    sb.append(pt.label()).append(",").append(pt.transactions()).append(",").append(pt.revenue()).append("\n");
                }
            }
            case "YEARLY" -> {
                YearlyReportDto r = getYearlyReport(year);
                sb.append("Month,Transactions,Revenue\n");
                for (TrendPointDto pt : r.monthlyTrends()) {
                    sb.append(pt.label()).append(",").append(pt.transactions()).append(",").append(pt.revenue()).append("\n");
                }
            }
            default -> throw com.ethnicretail.common.ApiException.badRequest("Unsupported export type: " + type);
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public byte[] exportPdf(String type, LocalDate date, LocalDate startDate, Integer year, Integer month) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
        try {
            PdfWriter.getInstance(doc, baos);
            doc.open();
            Font title = new Font(Font.HELVETICA, 16, Font.BOLD, new Color(120, 31, 59));
            Font body = new Font(Font.HELVETICA, 10, Font.NORMAL, Color.DARK_GRAY);

            doc.add(new Paragraph("Ethnic Retail POS - " + type.toUpperCase() + " Sales Report", title));
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100);
            if ("DAILY".equalsIgnoreCase(type)) {
                DailyReportDto r = getDailyReport(date);
                addRow(table, "Date", r.date().toString(), body);
                addRow(table, "Total Invoices", String.valueOf(r.totalInvoices()), body);
                addRow(table, "Gross Sales", "INR " + r.grossSales(), body);
                addRow(table, "Discounts", "INR " + r.discounts(), body);
                addRow(table, "Tax Collected", "INR " + r.taxCollected(), body);
                addRow(table, "Net Sales", "INR " + r.netSales(), body);
                addRow(table, "Cash Collections", "INR " + r.cashCollections(), body);
                addRow(table, "UPI Collections", "INR " + r.upiCollections(), body);
                addRow(table, "Card Collections", "INR " + r.cardCollections(), body);
                addRow(table, "Refunds Total", "INR " + r.refundsTotal(), body);
                addRow(table, "Net After Refunds", "INR " + r.netAfterRefunds(), body);
            } else if ("WEEKLY".equalsIgnoreCase(type)) {
                WeeklyReportDto r = getWeeklyReport(startDate);
                addRow(table, "Period", r.startDate() + " to " + r.endDate(), body);
                addRow(table, "Weekly Revenue", "INR " + r.weeklyRevenue(), body);
                addRow(table, "Transactions", String.valueOf(r.totalTransactions()), body);
                addRow(table, "New Customers", String.valueOf(r.newCustomers()), body);
                addRow(table, "Returning Customers", String.valueOf(r.returningCustomers()), body);
                addRow(table, "Discounts", "INR " + r.discountExpenditure(), body);
                addRow(table, "Refunds", "INR " + r.refundsTotal(), body);
            } else if ("MONTHLY".equalsIgnoreCase(type)) {
                MonthlyReportDto r = getMonthlyReport(year, month);
                addRow(table, "Month", r.year() + "-" + String.format("%02d", r.month()), body);
                addRow(table, "Monthly Revenue", "INR " + r.monthlyRevenue(), body);
                addRow(table, "Transactions", String.valueOf(r.totalTransactions()), body);
                addRow(table, "Total Tax", "INR " + r.totalTax(), body);
                addRow(table, "Total Discounts", "INR " + r.totalDiscounts(), body);
                addRow(table, "Total Refunds", "INR " + r.totalRefunds(), body);
            } else {
                YearlyReportDto r = getYearlyReport(year);
                addRow(table, "Year", String.valueOf(r.year()), body);
                addRow(table, "Yearly Revenue", "INR " + r.yearlyRevenue(), body);
                addRow(table, "Transactions", String.valueOf(r.totalTransactions()), body);
                addRow(table, "Total Tax", "INR " + r.totalTax(), body);
                addRow(table, "Total Discounts", "INR " + r.totalDiscounts(), body);
                addRow(table, "Total Refunds", "INR " + r.totalRefunds(), body);
            }
            doc.add(table);
            doc.close();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to export PDF report", e);
        }
        return baos.toByteArray();
    }

    @Transactional(readOnly = true)
    public List<ExpenseDto> listExpenses(LocalDate from, LocalDate to) {
        UUID storeId = SecurityUtils.currentStoreId();
        LocalDate end = to != null ? to : LocalDate.now(STORE_ZONE);
        LocalDate start = from != null ? from : end.minusDays(30);
        return expenseRepository.findByStoreIdAndExpenseDateBetweenOrderByExpenseDateDesc(storeId, start, end)
                .stream().map(ExpenseDto::from).toList();
    }

    @Transactional
    public ExpenseDto createExpense(CreateExpenseRequest request) {
        Expense e = new Expense();
        e.setId(UUID.randomUUID());
        e.setStoreId(SecurityUtils.currentStoreId());
        e.setCategory(request.category().trim());
        e.setDescription(request.description());
        e.setAmount(MoneyUtil.scale(request.amount()));
        e.setExpenseDate(request.expenseDate());
        e.setRecordedBy(SecurityUtils.currentUserId());
        e.setCreatedAt(OffsetDateTime.now());
        return ExpenseDto.from(expenseRepository.save(e));
    }

    private Object[] aggregateSalesRange(UUID storeId, OffsetDateTime from, OffsetDateTime to) {
        return (Object[]) em.createQuery("""
                SELECT COUNT(s.id),
                       COALESCE(SUM(s.grossAmount), 0),
                       COALESCE(SUM(s.totalDiscountAmount), 0),
                       COALESCE(SUM(s.totalTaxAmount), 0),
                       COALESCE(SUM(s.netPayableAmount), 0)
                FROM Sale s
                WHERE s.storeId = :storeId
                  AND s.status IN :statuses
                  AND s.saleDate >= :from AND s.saleDate < :to
                """)
                .setParameter("storeId", storeId)
                .setParameter("statuses", REVENUE_STATUSES)
                .setParameter("from", from)
                .setParameter("to", to)
                .getSingleResult();
    }

    private long countProductsSold(UUID storeId, OffsetDateTime from, OffsetDateTime to) {
        Number res = (Number) em.createQuery("""
                SELECT COALESCE(SUM(si.quantity), 0)
                FROM SaleItem si
                JOIN Sale s ON s.id = si.saleId
                WHERE s.storeId = :storeId
                  AND s.status IN :statuses
                  AND s.saleDate >= :from AND s.saleDate < :to
                """)
                .setParameter("storeId", storeId)
                .setParameter("statuses", REVENUE_STATUSES)
                .setParameter("from", from)
                .setParameter("to", to)
                .getSingleResult();
        return res.longValue();
    }

    private Map<PaymentMethod, BigDecimal> aggregatePaymentsByMethod(UUID storeId, OffsetDateTime from, OffsetDateTime to) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = em.createQuery("""
                SELECT p.paymentMethod, COALESCE(SUM(p.amount), 0)
                FROM Payment p
                JOIN Sale s ON s.id = p.saleId
                WHERE s.storeId = :storeId
                  AND s.status IN :statuses
                  AND p.status = :pStatus
                  AND s.saleDate >= :from AND s.saleDate < :to
                GROUP BY p.paymentMethod
                """)
                .setParameter("storeId", storeId)
                .setParameter("statuses", REVENUE_STATUSES)
                .setParameter("pStatus", PaymentStatus.SUCCESS)
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList();
        Map<PaymentMethod, BigDecimal> map = new EnumMap<>(PaymentMethod.class);
        for (Object[] r : rows) {
            map.put((PaymentMethod) r[0], toMoney(r[1]));
        }
        return map;
    }

    private List<PaymentDistributionDto> aggregatePaymentDistribution(UUID storeId, OffsetDateTime from, OffsetDateTime to) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = em.createQuery("""
                SELECT p.paymentMethod, COALESCE(SUM(p.amount), 0), COUNT(p.id)
                FROM Payment p
                JOIN Sale s ON s.id = p.saleId
                WHERE s.storeId = :storeId
                  AND s.status IN :statuses
                  AND p.status = :pStatus
                  AND s.saleDate >= :from AND s.saleDate < :to
                GROUP BY p.paymentMethod
                """)
                .setParameter("storeId", storeId)
                .setParameter("statuses", REVENUE_STATUSES)
                .setParameter("pStatus", PaymentStatus.SUCCESS)
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList();
        return rows.stream()
                .map(r -> new PaymentDistributionDto(((PaymentMethod) r[0]).name(), toMoney(r[1]), ((Number) r[2]).longValue()))
                .toList();
    }

    private Object[] aggregateReturnsRange(UUID storeId, OffsetDateTime from, OffsetDateTime to) {
        return (Object[]) em.createQuery("""
                SELECT COUNT(r.id), COALESCE(SUM(r.totalRefundAmount), 0)
                FROM SalesReturn r
                WHERE r.storeId = :storeId
                  AND r.createdAt >= :from AND r.createdAt < :to
                """)
                .setParameter("storeId", storeId)
                .setParameter("from", from)
                .setParameter("to", to)
                .getSingleResult();
    }

    private long countNewCustomers(UUID storeId, OffsetDateTime from, OffsetDateTime to) {
        Number res = (Number) em.createQuery("""
                SELECT COUNT(c.id)
                FROM Customer c
                WHERE c.storeId = :storeId
                  AND c.registrationDate >= :from AND c.registrationDate < :to
                """)
                .setParameter("storeId", storeId)
                .setParameter("from", from)
                .setParameter("to", to)
                .getSingleResult();
        return res.longValue();
    }

    private long countReturningCustomers(UUID storeId, OffsetDateTime from, OffsetDateTime to) {
        Number res = (Number) em.createQuery("""
                SELECT COUNT(DISTINCT s.customerId)
                FROM Sale s
                JOIN CustomerLoyalty cl ON cl.customerId = s.customerId
                WHERE s.storeId = :storeId
                  AND s.status IN :statuses
                  AND s.customerId IS NOT NULL
                  AND cl.completedVisits >= 2
                  AND s.saleDate >= :from AND s.saleDate < :to
                """)
                .setParameter("storeId", storeId)
                .setParameter("statuses", REVENUE_STATUSES)
                .setParameter("from", from)
                .setParameter("to", to)
                .getSingleResult();
        return res.longValue();
    }

    private long countLowStock(UUID storeId) {
        Number res = (Number) em.createQuery("""
                SELECT COUNT(i.id)
                FROM Inventory i
                JOIN ProductVariant v ON v.id = i.variantId
                WHERE i.storeId = :storeId
                  AND v.deletedAt IS NULL AND v.active = true
                  AND i.quantityOnHand <= i.lowStockThreshold
                """)
                .setParameter("storeId", storeId)
                .getSingleResult();
        return res.longValue();
    }

    private List<BestSellerDto> topProducts(UUID storeId, OffsetDateTime from, OffsetDateTime to, int limit) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = em.createQuery("""
                SELECT si.variantId, si.productNameSnapshot, si.skuSnapshot,
                       COALESCE(SUM(si.quantity), 0), COALESCE(SUM(si.lineTotal), 0)
                FROM SaleItem si
                JOIN Sale s ON s.id = si.saleId
                WHERE s.storeId = :storeId
                  AND s.status IN :statuses
                  AND s.saleDate >= :from AND s.saleDate < :to
                GROUP BY si.variantId, si.productNameSnapshot, si.skuSnapshot
                ORDER BY SUM(si.lineTotal) DESC
                """)
                .setParameter("storeId", storeId)
                .setParameter("statuses", REVENUE_STATUSES)
                .setParameter("from", from)
                .setParameter("to", to)
                .setMaxResults(limit)
                .getResultList();
        return rows.stream()
                .map(r -> new BestSellerDto((UUID) r[0], (String) r[1], (String) r[2],
                        ((Number) r[3]).longValue(), toMoney(r[4])))
                .toList();
    }

    private BigDecimal toMoney(Object val) {
        if (val == null) return MoneyUtil.ZERO;
        if (val instanceof BigDecimal bd) return MoneyUtil.scale(bd);
        return MoneyUtil.scale(new BigDecimal(val.toString()));
    }

    private void addRow(PdfPTable table, String k, String v, Font font) {
        table.addCell(new Paragraph(k, font));
        table.addCell(new Paragraph(v, font));
    }
}
