package com.fintrack.service;

import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

@Component("fmt")
public class FormatHelper {

    private static final Map<String, String> CURRENCY_PREFIXES = Map.of(
            "LKR", "Rs. ",
            "USD", "$",
            "EUR", "€",
            "GBP", "£",
            "INR", "₹",
            "AUD", "A$"
    );

    public String money(BigDecimal amount, String currencyCode) {
        BigDecimal safeAmount = amount != null ? amount : BigDecimal.ZERO;
        String prefix = CURRENCY_PREFIXES.getOrDefault(
                currencyCode != null ? currencyCode : "LKR", "Rs. ");
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        DecimalFormat df = new DecimalFormat("#,##0.00", symbols);
        if (safeAmount.compareTo(BigDecimal.ZERO) < 0) {
            return "-" + prefix + df.format(safeAmount.abs());
        }
        return prefix + df.format(safeAmount);
    }

    public String date(LocalDate date, String pattern) {
        if (date == null) {
            return "";
        }
        String safePattern = (pattern != null && !pattern.isBlank()) ? pattern : "yyyy-MM-dd";
        try {
            return date.format(DateTimeFormatter.ofPattern(safePattern));
        } catch (IllegalArgumentException ex) {
            return date.toString();
        }
    }
}
