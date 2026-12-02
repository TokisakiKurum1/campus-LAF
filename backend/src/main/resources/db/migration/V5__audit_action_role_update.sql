-- ---------------------------------------------------------------------
-- V5：扩展 audit_log 的 action 白名单，加入角色变更动作
-- 背景：V1 的 ck_audit_action 只列了审核/下架/登录类动作；
--       安全审查后「修改用户角色」也要留痕（ADMIN_ROLE_UPDATE）。
-- 做法：先删旧 CHECK 再按新清单重建，数据不做迁移。
-- ---------------------------------------------------------------------

ALTER TABLE audit_log
    DROP CHECK ck_audit_action;

ALTER TABLE audit_log
    ADD CONSTRAINT ck_audit_action CHECK (action IN ('ITEM_APPROVE', 'ITEM_REJECT', 'ITEM_TAKEDOWN',
                                                     'ITEM_BATCH_APPROVE', 'ITEM_BATCH_REJECT',
                                                     'ADMIN_CREATE', 'ADMIN_ROLE_UPDATE',
                                                     'LOGIN', 'LOGOUT'));
