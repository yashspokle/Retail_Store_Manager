package com.ethnicretail.reporting;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class ReportingDtos {

    private ReportingDtos() {}

    public record DailyReportDto(
            LocalDate date,
            long totalInvoices,
            BigDecimal grossSales,
            BigDecimal discounts,
            BigDecimal taxCollected,
            BigDecimal netSales,
            BigDecimal cashCollections,
            BigDecimal upiCollections,
            BigDecimal cardCollections,
            BigDecimal bankTransferCollections,
            BigDecimal creditCollections,
            long productsSold,
            long returnsCount,
            BigDecimal refundsTotal,
            BigDecimal netAfterRefunds,
            long returningCustomersToday,
            long lowStockAlertsCount
    ) {}

    public record TrendPointDto(
            String label,
            BigDecimal revenue,
            long transactions
    ) {}

    public record BestSellerDto(
            UUID variantId,
            String productName,
            String sku,
            long quantitySold,
            BigDecimal totalRevenue
    ) {}

    public record PaymentDistributionDto(
            String method,
            BigDecimal amount,
            long count
    ) {}

    public record WeeklyReportDto(
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal weeklyRevenue,
            long totalTransactions,
            long returningCustomers,
            long newCustomers,
            BigDecimal discountExpenditure,
            BigDecimal refundsTotal,
            List<TrendPointDto> dailySeries,
            List<BestSellerDto> bestSellingProducts
    ) {}

    public record MonthlyReportDto(
            int year,
            int month,
            BigDecimal monthlyRevenue,
            long totalTransactions,
            BigDecimal totalTax,
            BigDecimal totalDiscounts,
            BigDecimal totalRefunds,
            long newCustomers,
            List<TrendPointDto> dailyTrends,
            List<PaymentDistributionDto> paymentDistribution,
            List<BestSellerDto> topProducts
    ) {}

    public record YearlyReportDto(
            int year,
            BigDecimal yearlyRevenue,
            long totalTransactions,
            BigDecimal totalTax,
            BigDecimal totalDiscounts,
            BigDecimal totalRefunds,
            List<TrendPointDto> monthlyTrends
    ) {}

    public record CategorySalesDto(
            String categoryName,
            long unitsSold,
            BigDecimal revenue
    ) {}

    public record EmployeeSalesDto(
            UUID employeeId,
            String employeeName,
            long invoicesCount,
            BigDecimal totalSales
    ) {}

    public record CustomerSpendingDto(
            UUID customerId,
            String customerName,
            String mobileNumber,
            int completedVisits,
            BigDecimal totalSpent
    ) {}

    public record InventoryValuationDto(
            long totalSkus,
            long totalUnitsInStock,
            BigDecimal totalCostValuation,
            BigDecimal totalRetailValuation,
            long lowStockCount
    ) {}

    public record BreakdownReportDto(
            List<BestSellerDto> productWiseSales,
            List<CategorySalesDto> categoryWiseSales,
            List<EmployeeSalesDto> employeeWiseSales,
            List<CustomerSpendingDto> topCustomerSpending,
            InventoryValuationDto inventoryValuation
    ) {}

    public record ExpenseDto(
            UUID id,
            String category,
            String description,
            BigDecimal amount,
            LocalDate expenseDate,
            OffsetDateTime createdAt
    ) {
        public static ExpenseDto from(Expense e) {
            return new ExpenseDto(e.getId(), e.getCategory(), e.getDescription(),
                    e.getAmount(), e.getExpenseDate(), e.getCreatedAt());
        }
    }

    public record CreateExpenseRequest(
            @NotBlank String category,
            String description,
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            @NotNull LocalDate expenseDate
    ) {}
}
