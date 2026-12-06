package com.campusmarket.ai;

/**
 * 信息审核通过（变为公开）后发布的事件。
 *
 * <p>用事件而不是直接调用，是为了让撮合在事务提交后异步执行：
 * 审核接口不必等模型返回，撮合失败也不会回滚审核结果。</p>
 */
public record ItemPublishedEvent(Long itemId) {
}
