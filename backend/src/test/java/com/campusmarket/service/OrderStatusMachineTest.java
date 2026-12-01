package com.campusmarket.service;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static com.campusmarket.service.OrderStatusMachine.Action.ACCEPT;
import static com.campusmarket.service.OrderStatusMachine.Action.AUTO_CANCEL;
import static com.campusmarket.service.OrderStatusMachine.Action.AUTO_COMPLETE;
import static com.campusmarket.service.OrderStatusMachine.Action.CANCEL;
import static com.campusmarket.service.OrderStatusMachine.Action.COMPLETE;
import static com.campusmarket.service.OrderStatusMachine.Action.CREATE;
import static com.campusmarket.service.OrderStatusMachine.Action.EXPIRE;
import static com.campusmarket.service.OrderStatusMachine.Action.INVALIDATE;
import static com.campusmarket.service.OrderStatusMachine.Action.REJECT;
import static com.campusmarket.service.OrderStatusMachine.Action.WITHDRAW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 认领单状态机纯单元测试：只验配置表本身，不启动 Spring。
 */
class OrderStatusMachineTest {

    @Test
    @DisplayName("正常链路：新建 → 待处理 → 已接受 → 已完成")
    void happyPath() {
        String pending = OrderStatusMachine.next(OrderStatusMachine.NEW, CREATE);
        assertThat(pending).isEqualTo(OrderStatusMachine.PENDING);

        String accepted = OrderStatusMachine.next(pending, ACCEPT);
        assertThat(accepted).isEqualTo(OrderStatusMachine.ACCEPTED);

        String completed = OrderStatusMachine.next(accepted, COMPLETE);
        assertThat(completed).isEqualTo(OrderStatusMachine.COMPLETED);
    }

    @Test
    @DisplayName("拒绝与撤回都从待处理出发")
    void rejectAndWithdraw() {
        assertThat(OrderStatusMachine.next(OrderStatusMachine.PENDING, REJECT))
                .isEqualTo(OrderStatusMachine.REJECTED);
        assertThat(OrderStatusMachine.next(OrderStatusMachine.PENDING, WITHDRAW))
                .isEqualTo(OrderStatusMachine.CANCELLED);
    }

    @Test
    @DisplayName("系统联动：竞单落败自动取消、超时失效、信息下架失效")
    void systemTransitions() {
        assertThat(OrderStatusMachine.next(OrderStatusMachine.PENDING, AUTO_CANCEL))
                .isEqualTo(OrderStatusMachine.CANCELLED);
        assertThat(OrderStatusMachine.next(OrderStatusMachine.PENDING, EXPIRE))
                .isEqualTo(OrderStatusMachine.EXPIRED);
        assertThat(OrderStatusMachine.next(OrderStatusMachine.PENDING, INVALIDATE))
                .isEqualTo(OrderStatusMachine.EXPIRED);
    }

    @Test
    @DisplayName("已接受后取消交接、超时自动完成")
    void acceptedTransitions() {
        assertThat(OrderStatusMachine.next(OrderStatusMachine.ACCEPTED, CANCEL))
                .isEqualTo(OrderStatusMachine.CANCELLED);
        assertThat(OrderStatusMachine.next(OrderStatusMachine.ACCEPTED, AUTO_COMPLETE))
                .isEqualTo(OrderStatusMachine.COMPLETED);
    }

    @Test
    @DisplayName("终态不可再流转，抛 40901")
    void terminalStatesAreLocked() {
        assertThat(OrderStatusMachine.canGo(OrderStatusMachine.COMPLETED, ACCEPT)).isFalse();
        assertThat(OrderStatusMachine.canGo(OrderStatusMachine.CANCELLED, ACCEPT)).isFalse();

        assertThatThrownBy(() -> OrderStatusMachine.next(OrderStatusMachine.COMPLETED, ACCEPT))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT));
    }

    @Test
    @DisplayName("待处理不能直接完成，必须先被接受")
    void pendingCannotComplete() {
        assertThatThrownBy(() -> OrderStatusMachine.next(OrderStatusMachine.PENDING, COMPLETE))
                .isInstanceOf(BizException.class);
    }

    @ParameterizedTest
    @EnumSource(OrderStatusMachine.Action.class)
    @DisplayName("每个动作至少有一条配置规则，且目标状态都有中文标签")
    void everyActionIsDeclared(OrderStatusMachine.Action action) {
        List<OrderStatusMachine.Rule> rules = OrderStatusMachine.rules().stream()
                .filter(rule -> rule.action() == action)
                .toList();
        assertThat(rules).isNotEmpty();
        rules.forEach(rule -> {
            assertThat(OrderStatusMachine.label(rule.from())).isNotBlank();
            assertThat(OrderStatusMachine.label(rule.to())).isNotBlank();
        });
    }

    @Test
    @DisplayName("配置表共 10 条且 (from, action) 组合唯一")
    void rulesAreUnique() {
        List<OrderStatusMachine.Rule> rules = OrderStatusMachine.rules();
        assertThat(rules).hasSize(10);
        assertThat(rules.stream().map(rule -> rule.action() + "@" + rule.from()).distinct())
                .hasSize(rules.size());
    }
}
