package com.campusmarket.service;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;

import java.util.List;
import java.util.Map;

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

/**
 * 认领单状态机（电商模板里叫"订单状态机"）。
 *
 * <p>命名按需求书里的 {@code OrderStatusMachine}，内容对应本项目的"认领单 claim"：
 * 订单 = 认领申请，商品 = 失物信息，卖家 = 发布者，买家 = 认领人。</p>
 *
 * <p>和 {@link ItemStatusMachine} 一样，这里是认领单状态流转的唯一事实来源：
 * 所有改 {@code claim.status} 的地方都必须调用 {@link #next(String, Action)}，
 * 非法流转统一抛 40901（对应需求里的 code 2001）。</p>
 *
 * <p>状态来自 {@code docs/01-需求.md} §4.2 与 {@code docs/03-状态机.md}：
 * PENDING 待处理、ACCEPTED 已接受、COMPLETED 已完成、REJECTED 已拒绝、
 * CANCELLED 已取消、EXPIRED 已失效。</p>
 */
public final class OrderStatusMachine {

    /** 内存起点：新建认领单时用，不落库。 */
    public static final String NEW = "NEW";

    public static final String PENDING = "PENDING";
    public static final String ACCEPTED = "ACCEPTED";
    public static final String COMPLETED = "COMPLETED";
    public static final String REJECTED = "REJECTED";
    public static final String CANCELLED = "CANCELLED";
    public static final String EXPIRED = "EXPIRED";

    private static final Map<String, String> LABELS = Map.of(
            NEW, "新建",
            PENDING, "待处理",
            ACCEPTED, "已接受",
            COMPLETED, "已完成",
            REJECTED, "已拒绝",
            CANCELLED, "已取消",
            EXPIRED, "已失效"
    );

    /** 认领单动作。 */
    public enum Action {
        /** 发起申请：新建 → 待处理 */
        CREATE("发起申请"),
        /** 发布者确认：待处理 → 已接受 */
        ACCEPT("确认认领"),
        /** 发布者拒绝：待处理 → 已拒绝（原因必填） */
        REJECT("拒绝认领"),
        /** 申请人撤回：待处理 → 已取消 */
        WITHDRAW("撤回申请"),
        /** 同一信息被别的申请抢先确认：其余待处理 → 已取消（系统联动） */
        AUTO_CANCEL("系统取消"),
        /** 已接受后双方取消交接：已接受 → 已取消 */
        CANCEL("取消交接"),
        /** 双确认完成：已接受 → 已完成 */
        COMPLETE("完成交接"),
        /** 一方确认后 48h 未响应：已接受 → 已完成（系统联动，标注 auto_completed） */
        AUTO_COMPLETE("超时自动完成"),
        /** 超过 48h 未处理：待处理 → 已失效（系统联动） */
        EXPIRE("超时失效"),
        /** 信息被下架/关闭：待处理 → 已失效（系统联动） */
        INVALIDATE("信息失效");

        private final String label;

        Action(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    /** 一条流转规则：动作 + 起始状态 → 目标状态。 */
    public record Rule(Action action, String from, String to) {
    }

    private static final List<Rule> RULES = List.of(
            new Rule(CREATE, NEW, PENDING),
            new Rule(ACCEPT, PENDING, ACCEPTED),
            new Rule(REJECT, PENDING, REJECTED),
            new Rule(WITHDRAW, PENDING, CANCELLED),
            new Rule(AUTO_CANCEL, PENDING, CANCELLED),
            new Rule(CANCEL, ACCEPTED, CANCELLED),
            new Rule(COMPLETE, ACCEPTED, COMPLETED),
            new Rule(AUTO_COMPLETE, ACCEPTED, COMPLETED),
            new Rule(EXPIRE, PENDING, EXPIRED),
            new Rule(INVALIDATE, PENDING, EXPIRED)
    );

    private OrderStatusMachine() {
    }

    public static List<Rule> rules() {
        return RULES;
    }

    /** 计算下一状态；非法流转抛 40901，文案带中文字段便于前端直接展示。 */
    public static String next(String current, Action action) {
        return RULES.stream()
                .filter(rule -> rule.action() == action && rule.from().equals(current))
                .map(Rule::to)
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.STATE_CONFLICT,
                        "当前状态「" + label(current) + "」不允许执行「" + action.getLabel() + "」"));
    }

    public static boolean canGo(String current, Action action) {
        return RULES.stream().anyMatch(rule -> rule.action() == action && rule.from().equals(current));
    }

    public static String label(String status) {
        return LABELS.getOrDefault(status, status);
    }
}
