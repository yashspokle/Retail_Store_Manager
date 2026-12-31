package com.ethnicretail.reporting;

import com.ethnicretail.reporting.ReportingDtos.*;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class ReportingController {

    private final ReportingService reportingService;

    public ReportingController(ReportingService reportingService) {
        this.reportingService = reportingService;
    }

    @GetMapping("/reports/daily")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public DailyReportDto daily(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return reportingService.getDailyReport(date);
    }

    @GetMapping("/reports/weekly")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public WeeklyReportDto weekly(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate
    ) {
        return reportingService.getWeeklyReport(startDate);
    }

    @GetMapping("/reports/monthly")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public MonthlyReportDto monthly(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month
    ) {
        return reportingService.getMonthlyReport(year, month);
    }

    @GetMapping("/reports/yearly")
    @PreAuthorize("hasRole('OWNER')")
    public YearlyReportDto yearly(@RequestParam(required = false) Integer year) {
        return reportingService.getYearlyReport(year);
    }

    @GetMapping("/reports/breakdown")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public BreakdownReportDto breakdown(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return reportingService.getBreakdownReport(from, to);
    }

    @GetMapping("/reports/export")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public ResponseEntity<byte[]> exportReport(
            @RequestParam(defaultValue = "DAILY") String type,
            @RequestParam(defaultValue = "CSV") String format,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month
    ) {
        if ("PDF".equalsIgnoreCase(format)) {
            byte[] pdf = reportingService.exportPdf(type, date, startDate, year, month);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"report-" + type.toLowerCase() + ".pdf\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdf);
        }
        byte[] csv = reportingService.exportCsv(type, date, startDate, year, month);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"report-" + type.toLowerCase() + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    @GetMapping("/expenses")
    @PreAuthorize("hasRole('OWNER')")
    public List<ExpenseDto> listExpenses(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return reportingService.listExpenses(from, to);
    }

    @PostMapping("/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OWNER')")
    public ExpenseDto createExpense(@Valid @RequestBody CreateExpenseRequest request) {
        return reportingService.createExpense(request);
    }
}
