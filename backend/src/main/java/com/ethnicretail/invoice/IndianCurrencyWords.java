package com.ethnicretail.invoice;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class IndianCurrencyWords {

    private static final String[] UNITS = {
            "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
            "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
            "Seventeen", "Eighteen", "Nineteen"
    };

    private static final String[] TENS = {
            "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    };

    private IndianCurrencyWords() {}

    public static String convert(BigDecimal amount) {
        if (amount == null) {
            return "Rupees Zero Only";
        }
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        long rupees = scaled.longValue();
        int paise = scaled.remainder(BigDecimal.ONE).movePointRight(2).intValue();

        StringBuilder sb = new StringBuilder("Rupees ");
        sb.append(rupees == 0 ? "Zero" : convertNumber(rupees));
        if (paise > 0) {
            sb.append(" and ").append(convertNumber(paise)).append(" Paise");
        }
        sb.append(" Only");
        return sb.toString().replaceAll("\\s+", " ").trim();
    }

    private static String convertNumber(long n) {
        if (n < 20) {
            return UNITS[(int) n];
        }
        if (n < 100) {
            return TENS[(int) (n / 10)] + (n % 10 != 0 ? " " + UNITS[(int) (n % 10)] : "");
        }
        if (n < 1000) {
            return UNITS[(int) (n / 100)] + " Hundred" + (n % 100 != 0 ? " " + convertNumber(n % 100) : "");
        }
        if (n < 100_000) {
            return convertNumber(n / 1000) + " Thousand" + (n % 1000 != 0 ? " " + convertNumber(n % 1000) : "");
        }
        if (n < 10_000_000) {
            return convertNumber(n / 100_000) + " Lakh" + (n % 100_000 != 0 ? " " + convertNumber(n % 100_000) : "");
        }
        return convertNumber(n / 10_000_000) + " Crore" + (n % 10_000_000 != 0 ? " " + convertNumber(n % 10_000_000) : "");
    }
}
