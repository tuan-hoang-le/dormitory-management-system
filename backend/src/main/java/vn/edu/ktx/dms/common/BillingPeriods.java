package vn.edu.ktx.dms.common;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;

public final class BillingPeriods {

    private BillingPeriods() {
    }

    public static YearMonth parse(String period) {
        if (period == null) throw BusinessException.badRequest("Kỳ thanh toán không được để trống");
        try {
            return YearMonth.parse(period.trim());
        } catch (DateTimeParseException ex) {
            throw BusinessException.badRequest("Kỳ thanh toán phải có dạng YYYY-MM");
        }
    }

    public static String format(YearMonth period) {
        return period.toString();
    }
}
