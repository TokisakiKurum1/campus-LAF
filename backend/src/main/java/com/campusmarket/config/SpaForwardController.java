package com.campusmarket.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 单页应用（SPA）路由回退：生产环境由后端托管 Vue 打包产物，
 * 直接访问或刷新 {@code /login}、{@code /my/items} 这类前端路由时，
 * 返回 {@code index.html} 交给 vue-router 接管，避免刷新出现 404。
 *
 * <p>为什么用显式路由清单而不是 {@code /**} 通配：</p>
 * <ol>
 *   <li>{@code /api/**}、{@code /uploads/**} 各自有处理器，通配会把未知 API 路径变成 200 的 HTML，
 *       破坏「接口不存在应返回 404」的语义；</li>
 *   <li>显式清单让「SPA 暴露了哪些入口」一目了然，新增前端路由时能立刻发现要同步。</li>
 * </ol>
 *
 * <p><b>维护约定</b>：{@code frontend/src/router/index.js} 每新增一条顶层路由，
 * 都要在下面的 {@code @GetMapping} 里补一条，否则刷新该地址会得到 404。</p>
 */
@Controller
public class SpaForwardController {

    /**
     * 前端路由清单，与 vue-router 的 path 一一对应：
     * /、/login、/register、/403、/help、/my/items、/my/claims、
     * /items/new、/items/{id}、/items/{id}/edit、
     * /admin/reviews、/admin/users、/admin/permissions、/admin/dashboard、/admin/audit-logs。
     *
     * <p>注解参数必须是编译期常量，因此这里直接内联数组，无法抽成静态常量复用。</p>
     */
    @GetMapping({
            "/",
            "/login",
            "/register",
            "/403",
            "/help",
            "/my/items",
            "/my/claims",
            "/items/new",
            "/items/{id}",
            "/items/{id}/edit",
            "/admin/reviews",
            "/admin/users",
            "/admin/permissions",
            "/admin/dashboard",
            "/admin/audit-logs"
    })
    public String forwardToIndex() {
        return "forward:/index.html";
    }
}
