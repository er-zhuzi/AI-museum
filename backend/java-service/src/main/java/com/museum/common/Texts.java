package com.museum.common;

public final class Texts {

    private Texts() {
    }

    public static String maskPhone(String phone) {
        return phone.substring(0, 3) + "****" + phone.substring(7);
    }

    /** 拼 LIKE 的参数，输入里的 % 和 _ 按普通字符处理 */
    public static String like(String keyword) {
        return "%" + escapeLike(keyword) + "%";
    }

    public static String escapeLike(String keyword) {
        return keyword.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    public static int length(String text) {
        return text.codePointCount(0, text.length());
    }
}
