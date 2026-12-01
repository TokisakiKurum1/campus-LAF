package com.campusmarket.service;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;
import com.campusmarket.service.ItemStatusMachine.Action;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 状态机单元测试：这是纯逻辑，不需要数据库，用 mock 反而更慢。
 *
 * <p>覆盖三类：正向主链路、系统联动、非法流转。</p>
 */
class ItemStatusMachineTest {

    @Test
    @DisplayName("主链路：草稿→待审→公开→认领中→已归还")
    void mainFlow() {
        String pending = ItemStatusMachine.next(ItemStatusMachine.DRAFT, Action.SUBMIT);
        assertThat(pending).isEqualTo(ItemStatusMachine.PENDING_REVIEW);

        String published = ItemStatusMachine.next(pending, Action.APPROVE);
        assertThat(published).isEqualTo(ItemStatusMachine.PUBLISHED);

        String claiming = ItemStatusMachine.next(published, Action.RESERVE);
        assertThat(claiming).isEqualTo(ItemStatusMachine.CLAIMING);

        String returned = ItemStatusMachine.next(claiming, Action.SOLD);
        assertThat(returned).isEqualTo(ItemStatusMachine.RETURNED);
    }

    @Test
    @DisplayName("驳回链路：待审→驳回→重新提交→待审；驳回→关闭")
    void rejectFlow() {
        assertThat(ItemStatusMachine.next(ItemStatusMachine.PENDING_REVIEW, Action.REJECT))
                .isEqualTo(ItemStatusMachine.REJECTED);
        assertThat(ItemStatusMachine.next(ItemStatusMachine.REJECTED, Action.SUBMIT))
                .isEqualTo(ItemStatusMachine.PENDING_REVIEW);
        assertThat(ItemStatusMachine.next(ItemStatusMachine.REJECTED, Action.CLOSE))
                .isEqualTo(ItemStatusMachine.CLOSED);
    }

    @Test
    @DisplayName("系统联动：释放认领回公开、超时过期、下架后可重新上架")
    void systemFlow() {
        assertThat(ItemStatusMachine.next(ItemStatusMachine.CLAIMING, Action.RELEASE))
                .isEqualTo(ItemStatusMachine.PUBLISHED);
        assertThat(ItemStatusMachine.next(ItemStatusMachine.PUBLISHED, Action.EXPIRE))
                .isEqualTo(ItemStatusMachine.EXPIRED);
        assertThat(ItemStatusMachine.next(ItemStatusMachine.CLAIMING, Action.OFFLINE))
                .isEqualTo(ItemStatusMachine.TAKEN_DOWN);
        assertThat(ItemStatusMachine.next(ItemStatusMachine.TAKEN_DOWN, Action.RELIST))
                .isEqualTo(ItemStatusMachine.PENDING_REVIEW);
    }

    @Test
    @DisplayName("非法流转：已归还/已关闭/已过期不能再被审核或下架，抛 40901")
    void illegalTransitions() {
        for (String terminal : List.of(ItemStatusMachine.RETURNED,
                ItemStatusMachine.CLOSED,
                ItemStatusMachine.EXPIRED)) {
            for (Action action : List.of(Action.APPROVE, Action.OFFLINE, Action.REJECT, Action.SOLD)) {
                assertThat(ItemStatusMachine.canGo(terminal, action)).isFalse();
                assertThatThrownBy(() -> ItemStatusMachine.next(terminal, action))
                        .isInstanceOfSatisfying(BizException.class,
                                ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT));
            }
        }
    }

    @Test
    @DisplayName("待审核不能被下架：驳回才是待审环节的出口")
    void pendingCannotBeTakenDown() {
        assertThatThrownBy(() -> ItemStatusMachine.next(ItemStatusMachine.PENDING_REVIEW, Action.OFFLINE))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT));
    }

    @Test
    @DisplayName("规则表自洽：18 条流转，(动作, 起始状态) 不重复")
    void rulesAreConsistent() {
        List<ItemStatusMachine.Rule> rules = ItemStatusMachine.rules();
        assertThat(rules).hasSize(18);

        Set<String> keys = new HashSet<>();
        for (ItemStatusMachine.Rule rule : rules) {
            assertThat(keys.add(rule.action() + "@" + rule.from())).isTrue();
            assertThat(rule.to()).isNotBlank();
        }
    }

    @Test
    @DisplayName("状态有中文标签，未知状态回退原值")
    void labels() {
        assertThat(ItemStatusMachine.label(ItemStatusMachine.PENDING_REVIEW)).isEqualTo("待审核");
        assertThat(ItemStatusMachine.label("UNKNOWN")).isEqualTo("UNKNOWN");
        assertThat(ItemStatusMachine.PUBLIC_STATUSES)
                .containsExactly(ItemStatusMachine.PUBLISHED, ItemStatusMachine.CLAIMING);
    }
}
