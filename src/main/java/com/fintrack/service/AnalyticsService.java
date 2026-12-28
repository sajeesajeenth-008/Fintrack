package com.fintrack.service;

import com.fintrack.model.SavingsTransaction;
import com.fintrack.model.SavingsTransactionType;
import com.fintrack.model.User;
import com.fintrack.repository.ExpenseRepository;
import com.fintrack.repository.IncomeRepository;
import com.fintrack.repository.SavingsGoalRepository;
import com.fintrack.repository.SavingsTransactionRepository;
import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.*;
import java.util.List;

@Service
public class AnalyticsService {

    private final IncomeRepository incomeRepository;
    private final ExpenseRepository expenseRepository;
    private final SavingsGoalRepository savingsGoalRepository;
    private final SavingsTransactionRepository savingsTransactionRepository;
    private final FormatHelper formatHelper;

    public AnalyticsService(IncomeRepository incomeRepository,
                            ExpenseRepository expenseRepository,
                            SavingsGoalRepository savingsGoalRepository,
                            SavingsTransactionRepository savingsTransactionRepository,
                            FormatHelper formatHelper) {
        this.incomeRepository = incomeRepository;
        this.expenseRepository = expenseRepository;
        this.savingsGoalRepository = savingsGoalRepository;
        this.savingsTransactionRepository = savingsTransactionRepository;
        this.formatHelper = formatHelper;
    }

    public Map<String, Object> getAnalyticsData(User user, LocalDate startDate, LocalDate endDate) {
        List<String> monthLabels = new ArrayList<>();
        List<BigDecimal> monthlyIncomeSeries = new ArrayList<>();
        List<BigDecimal> monthlyExpenseSeries = new ArrayList<>();
        List<BigDecimal> savingsGrowthSeries = new ArrayList<>();

        YearMonth current = YearMonth.now();
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = current.minusMonths(i);
            LocalDate mStart = ym.atDay(1);
            LocalDate mEnd = ym.atEndOfMonth();
            String label = ym.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + ym.getYear();
            monthLabels.add(label);

            BigDecimal inc = safe(incomeRepository.sumByUserIdAndDateRange(user.getId(), mStart, mEnd));
            BigDecimal exp = safe(expenseRepository.sumByUserIdAndDateRange(user.getId(), mStart, mEnd));
            monthlyIncomeSeries.add(inc);
            monthlyExpenseSeries.add(exp);
            savingsGrowthSeries.add(calculateNetSavingsUpTo(user.getId(), mEnd));
        }

        List<Object[]> catRows = expenseRepository.sumByCategoryAndDateRange(user.getId(), startDate, endDate);
        List<String> categoryLabels = catRows.stream().map(r -> (String) r[0]).toList();
        List<BigDecimal> categoryValues = catRows.stream().map(r -> (BigDecimal) r[1]).toList();

        BigDecimal rangeIncome = safe(incomeRepository.sumByUserIdAndDateRange(user.getId(), startDate, endDate));
        BigDecimal rangeExpenses = safe(expenseRepository.sumByUserIdAndDateRange(user.getId(), startDate, endDate));
        BigDecimal netCashFlow = rangeIncome.subtract(rangeExpenses);
        BigDecimal totalSavings = safe(savingsGoalRepository.sumCurrentSavingsByUserId(user.getId()));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("monthLabels", monthLabels);
        data.put("monthlyIncomeSeries", monthlyIncomeSeries);
        data.put("monthlyExpenseSeries", monthlyExpenseSeries);
        data.put("savingsGrowthSeries", savingsGrowthSeries);
        data.put("categoryLabels", categoryLabels);
        data.put("categoryValues", categoryValues);
        data.put("rangeIncome", rangeIncome);
        data.put("rangeExpenses", rangeExpenses);
        data.put("netCashFlow", netCashFlow);
        data.put("totalSavings", totalSavings);
        data.put("categoryBreakdown", catRows);
        return data;
    }

    public byte[] generatePdfReport(User user, LocalDate startDate, LocalDate endDate) {
        Map<String, Object> analytics = getAnalyticsData(user, startDate, endDate);
        String currency = user.getPreferredCurrency();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, new Color(15, 61, 46));
        Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.DARK_GRAY);
        Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, new Color(15, 61, 46));
        Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
        Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);

        Paragraph title = new Paragraph("FinTrack - Personal Financial Report", titleFont);
        document.add(title);
        document.add(new Paragraph("Account: " + user.getFullName() + " (" + user.getEmail() + ")", subFont));
        document.add(new Paragraph("Period: " + startDate + " to " + endDate, subFont));
        document.add(Chunk.NEWLINE);

        Paragraph summaryHeading = new Paragraph("Financial Summary", sectionFont);
        summaryHeading.setSpacingAfter(8);
        document.add(summaryHeading);

        PdfPTable summaryTable = new PdfPTable(2);
        summaryTable.setWidthPercentage(100);
        addSummaryRow(summaryTable, "Total Income", formatHelper.money((BigDecimal) analytics.get("rangeIncome"), currency), cellFont);
        addSummaryRow(summaryTable, "Total Expenses", formatHelper.money((BigDecimal) analytics.get("rangeExpenses"), currency), cellFont);
        addSummaryRow(summaryTable, "Net Cash Flow", formatHelper.money((BigDecimal) analytics.get("netCashFlow"), currency), cellFont);
        addSummaryRow(summaryTable, "Total Goal Savings", formatHelper.money((BigDecimal) analytics.get("totalSavings"), currency), cellFont);
        document.add(summaryTable);
        document.add(Chunk.NEWLINE);

        Paragraph catHeading = new Paragraph("Expense Breakdown by Category", sectionFont);
        catHeading.setSpacingAfter(8);
        document.add(catHeading);

        PdfPTable catTable = new PdfPTable(2);
        catTable.setWidthPercentage(100);
        PdfPCell h1 = new PdfPCell(new Phrase("Category", headerFont));
        h1.setBackgroundColor(new Color(15, 61, 46));
        h1.setPadding(6);
        PdfPCell h2 = new PdfPCell(new Phrase("Amount Spent", headerFont));
        h2.setBackgroundColor(new Color(15, 61, 46));
        h2.setPadding(6);
        catTable.addCell(h1);
        catTable.addCell(h2);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = (List<Object[]>) analytics.get("categoryBreakdown");
        if (rows.isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("No expenses recorded in this period.", cellFont));
            empty.setColspan(2);
            empty.setPadding(6);
            catTable.addCell(empty);
        } else {
            for (Object[] row : rows) {
                PdfPCell c1 = new PdfPCell(new Phrase((String) row[0], cellFont));
                c1.setPadding(6);
                PdfPCell c2 = new PdfPCell(new Phrase(formatHelper.money((BigDecimal) row[1], currency), cellFont));
                c2.setPadding(6);
                catTable.addCell(c1);
                catTable.addCell(c2);
            }
        }
        document.add(catTable);
        document.close();
        return out.toByteArray();
    }

    private void addSummaryRow(PdfPTable table, String label, String value, Font font) {
        PdfPCell c1 = new PdfPCell(new Phrase(label, font));
        c1.setPadding(6);
        PdfPCell c2 = new PdfPCell(new Phrase(value, font));
        c2.setPadding(6);
        table.addCell(c1);
        table.addCell(c2);
    }

    private BigDecimal calculateNetSavingsUpTo(Long userId, LocalDate endDate) {
        List<SavingsTransaction> txs = savingsTransactionRepository.findByUserIdOrderByTransactionDateDescCreatedAtDesc(userId);
        BigDecimal total = BigDecimal.ZERO;
        for (SavingsTransaction tx : txs) {
            if (!tx.getTransactionDate().isAfter(endDate)) {
                if (tx.getTransactionType() == SavingsTransactionType.DEPOSIT) {
                    total = total.add(tx.getAmount());
                } else {
                    total = total.subtract(tx.getAmount());
                }
            }
        }
        return total.max(BigDecimal.ZERO);
    }

    private BigDecimal safe(BigDecimal val) {
        return val != null ? val : BigDecimal.ZERO;
    }
}
