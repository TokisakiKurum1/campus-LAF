package com.campusmarket.service;

import com.campusmarket.common.BizException;
import com.campusmarket.common.ErrorCode;

import java.util.List;
import java.util.Map;

import static com.campusmarket.service.ItemStatusMachine.Action.APPROVE;
import static com.campusmarket.service.ItemStatusMachine.Action.CLOSE;
import static com.campusmarket.service.ItemStatusMachine.Action.EXPIRE;
import static com.campusmarket.service.ItemStatusMachine.Action.OFFLINE;
import static com.campusmarket.service.ItemStatusMachine.Action.REJECT;
import static com.campusmarket.service.ItemStatusMachine.Action.RELEASE;
import static com.campusmarket.service.ItemStatusMachine.Action.RELIST;
import static com.campusmarket.service.ItemStatusMachine.Action.RESERVE;
import static com.campusmarket.service.ItemStatusMachine.Action.REVERT_TO_REVIEW;
import static com.campusmarket.service.ItemStatusMachine.Action.SOLD;
import static com.campusmarket.service.ItemStatusMachine.Action.SUBMIT;

/**
 * 失物信息状态机（对应需求文档里的"商品状态流转表"）。
 *
 * <p>这是状态流转的唯一事实来源：所有改 {@code item.status} 的地方都必须调用
 * {@link #next(String, Action)}，不允许在 Service 里直接 set。新增一条流转 =
 * 在 {@link #RULES} 里加一行，不改任何业务代码。</p>
 *
 * <p>配置来自 {@code docs/01-需求.md} §4.1 与 {@code docs/03-状态机.md}；
 * 电商模板里的"上架/下架/售出"在本域对应"公开/下架/已归还"。</p>
 */
public final class ItemStatusMachine {

    /** 草稿：只存在于创建请求的内存态，从不落库（本系统是先审后发，没有可保存的草稿箱）。 */
    public static final String DRAFT = "DRAFT";
    public static final String PENDING_REVIEW = "PENDING_REVIEW";
    public static final String PUBLISHED = "PUBLISHED";
    public static final String CLAIMING = "CLAIMING";
    public static final String RETURNED = "RETURNED";
    public static final String REJECTED = "REJECTED";
    public static final String CLOSED = "CLOSED";
    public static final String TAKEN_DOWN = "TAKEN_DOWN";
    public static final String EXPIRED = "EXPIRED";

    /** 可被公开检索的状态：已公开 + 认领中。 */
    public static final List<String> PUBLIC_STATUSES = List.of(PUBLISHED, CLAIMING);

    private static final Map<String, String> LABELS = Map.of(
            DRAFT, "草稿",
            PENDING_REVIEW, "待审核",
            PUBLISHED, "已公开",
            CLAIMING, "认领中",
            RETURNED, "已归还",
            REJECTED, "已驳回",
            CLOSED, "已关闭",
            TAKEN_DOWN, "已下架",
            EXPIRED, "已过期"
    );

    /**
     * 动作枚举：前九个对应需求单里的 submit / approve / reject / offline / relist
     * 与系统联动的 reserve / release / sold；后三个来自需求文档 §4.1 的补充流转。
     */
    public enum Action {
        /** 提交发布：草稿或已驳回 → 待审核 */
        SUBMIT("提交审核"),
        /** 审核通过：待审核 → 已公开 */
        APPROVE("审核通过"),
        /** 驳回：待审核 → 已驳回（原因必填） */
        REJECT("审核驳回"),
        /** 下架：已公开/认领中 → 已下架（管理员，原因必填） */
        OFFLINE("违规下架"),
        /** 重新上架：已下架 → 待审核（需重新审核，不能直接回到已公开） */
        RELIST("重新上架"),
        /** 发布者主动关闭：已公开/已驳回 → 已关闭 */
        CLOSE("主动关闭"),
        /** 系统联动：收到首条有效认领 → 认领中 */
        RESERVE("锁定认领"),
        /** 系统联动：认领全部失效 → 回到已公开 */
        RELEASE("释放认领"),
        /** 系统联动：交接完成 → 已归还 */
        SOLD("归还完成"),
        /** 系统联动：超过 30 天 → 已过期 */
        EXPIRE("过期"),
        /** 修改对外可见字段：回到待审核重审 */
        REVERT_TO_REVIEW("修改重审");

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
            // 发布与审核
            new Rule(SUBMIT, DRAFT, PENDING_REVIEW),
            new Rule(SUBMIT, REJECTED, PENDING_REVIEW),
            new Rule(APPROVE, PENDING_REVIEW, PUBLISHED),
            new Rule(REJECT, PENDING_REVIEW, REJECTED),
            // 上架 / 下架
            new Rule(OFFLINE, PUBLISHED, TAKEN_DOWN),
            new Rule(OFFLINE, CLAIMING, TAKEN_DOWN),
            new Rule(RELIST, TAKEN_DOWN, PENDING_REVIEW),
            new Rule(CLOSE, PUBLISHED, CLOSED),
            new Rule(CLOSE, REJECTED, CLOSED),
            // 系统联动：认领流程
            new Rule(RESERVE, PUBLISHED, CLAIMING),
            new Rule(RELEASE, CLAIMING, PUBLISHED),
            new Rule(SOLD, CLAIMING, RETURNED),
            new Rule(EXPIRE, PUBLISHED, EXPIRED),
            new Rule(EXPIRE, CLAIMING, EXPIRED),
            // 内容修改触发重审
            new Rule(REVERT_TO_REVIEW, PENDING_REVIEW, PENDING_REVIEW),
            new Rule(REVERT_TO_REVIEW, REJECTED, PENDING_REVIEW),
            new Rule(REVERT_TO_REVIEW, PUBLISHED, PENDING_REVIEW),
            new Rule(REVERT_TO_REVIEW, CLAIMING, PENDING_REVIEW)
    );

    private ItemStatusMachine() {
    }

    /** 所有流转规则，供测试或文档生成使用。 */
    public static List<Rule> rules() {
        return RULES;
    }

    /**
     * 计算下一状态；非法流转抛 {@link ErrorCode#STATE_CONFLICT}。
     * 需求里的 code 2001（非法状态流转）在本项目映射为 40901，仍是同一套五位编号。
     */
    public static String next(String current, Action action) {
        return RULES.stream()
                .filter(rule -> rule.action() == action && rule.from().equals(current))
                .map(Rule::to)
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.STATE_CONFLICT,
                        "当前状态「" + label(current) + "」不允许执行「" + action.getLabel() + "」"));
    }

    /** 是否允许该流转（只读判断，不抛异常）。 */
    public static boolean canGo(String current, Action action) {
        return RULES.stream().anyMatch(rule -> rule.action() == action && rule.from().equals(current));
    }

    public static String label(String status) {
        return LABELS.getOrDefault(status, status);
    }
}
