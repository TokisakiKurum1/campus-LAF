package com.campusmarket.ai;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 隐私脱敏规则单测：这些正则一旦写错，学号/手机号就会进第三方提示词，必须有回归保护。
 */
class PiiMaskerTest {

    @Test
    @DisplayName("手机号与学号都会被替换成占位符")
    void masksPhoneAndStudentNo() {
        String masked = PiiMasker.mask("我的学号 2024001，手机 13812345678，捡到一张饭卡");
        assertThat(masked).contains("[学号已脱敏]").contains("[手机号已脱敏]")
                .doesNotContain("2024001").doesNotContain("13812345678");
    }

    @Test
    @DisplayName("普通短数字（如 7 号楼 302）不应被误伤")
    void keepsShortNumbers() {
        String masked = PiiMasker.mask("在 7 号楼 302 教室");
        assertThat(masked).isEqualTo("在 7 号楼 302 教室");
    }

    @Test
    @DisplayName("检出手机号与疑似学号，且互不重复")
    void collectsHits() {
        String text = "联系 13812345678 或 13900001111，学号 2024001、2024001";
        assertThat(PiiMasker.phones(text)).containsExactly("13812345678", "13900001111");
        assertThat(PiiMasker.studentNumbers(text)).containsExactly("2024001");
    }

    @Test
    @DisplayName("tail 只保留末四位")
    void tailKeepsLastFour() {
        assertThat(PiiMasker.tail("13812345678")).isEqualTo("****5678");
        assertThat(PiiMasker.tail("12")).isEqualTo("****");
        assertThat(PiiMasker.tail(null)).isEqualTo("****");
    }

    @Test
    @DisplayName("空文本安全返回")
    void handlesBlank() {
        assertThat(PiiMasker.mask(null)).isEmpty();
        assertThat(PiiMasker.mask("   ")).isEmpty();
        assertThat(PiiMasker.phones("")).isEmpty();
        assertThat(PiiMasker.studentNumbers(null)).isEqualTo(List.of());
    }
}
