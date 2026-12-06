package com.campusmarket.ai;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 发往 AI 之前的隐私处理：手机号、学号一律替换成占位符。
 *
 * <p>这是硬约束而不是建议——模型服务在第三方，学号与手机号属于个人信息，
 * 任何情况下都不应该出现在提示词里。同时提供"检出"方法，供审核预检直接给出规则命中项。</p>
 */
public final class PiiMasker {

    private static final Pattern PHONE = Pattern.compile("(?<!\\d)1[3-9]\\d{9}(?!\\d)");
    private static final Pattern STUDENT_NO = Pattern.compile("(?<!\\d)\\d{7,12}(?!\\d)");

    private static final String PHONE_MASK = "[手机号已脱敏]";
    private static final String STUDENT_NO_MASK = "[学号已脱敏]";

    private PiiMasker() {
    }

    /** 脱敏文本：先替换手机号，再把剩余的长数字（学号等）替换掉。 */
    public static String mask(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String withoutPhone = PHONE.matcher(text).replaceAll(PHONE_MASK);
        return STUDENT_NO.matcher(withoutPhone).replaceAll(STUDENT_NO_MASK);
    }

    /** 检出文本中的手机号（去重保序）。 */
    public static List<String> phones(String text) {
        return findAll(PHONE, text);
    }

    /** 检出文本中的学号/长数字串（去重保序）。 */
    public static List<String> studentNumbers(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String withoutPhone = PHONE.matcher(text).replaceAll(" ");
        return findAll(STUDENT_NO, withoutPhone);
    }

    /** 脱敏展示用：保留末 4 位，例如 13812345678 → ****5678。 */
    public static String tail(String value) {
        if (value == null || value.length() <= 4) {
            return "****";
        }
        return "****" + value.substring(value.length() - 4);
    }

    private static List<String> findAll(Pattern pattern, String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        Set<String> hits = new LinkedHashSet<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            hits.add(matcher.group());
        }
        return new ArrayList<>(hits);
    }
}
