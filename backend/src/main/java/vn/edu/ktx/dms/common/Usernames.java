package vn.edu.ktx.dms.common;

import java.util.Locale;

public final class Usernames {

    public static final String PATTERN = "^[a-z0-9]*$";
    public static final String MESSAGE = "Tên đăng nhập chỉ gồm chữ cái thường không dấu (a-z) và số, không có khoảng trắng hay ký tự đặc biệt";

    private Usernames() {
    }

    public static String fromCode(String code) {
        String username = code.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        if (username.isEmpty()) {
            throw BusinessException.badRequest("Không tạo được tên đăng nhập từ mã " + code + ", vui lòng nhập tên đăng nhập");
        }
        return username;
    }
}
