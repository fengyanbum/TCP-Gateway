package core;

import plugin.ForwardRule;

import java.util.List;

/**
 * 转发规则仓储（对应 gw_forward_rule / gw_forward_rule_target）。
 */
public interface ForwardRuleRepository {

    /** 按端口与 url 匹配一条规则：精确优先，前导匹配取最长前缀；无匹配返回 null */
    ForwardRule match(int port, String url) throws Exception;

    /** 列出某端口全部启用规则（含 targets） */
    List<ForwardRule> findAllByPort(int port) throws Exception;

    /** 按 id 查询规则（含 targets） */
    ForwardRule findById(long id) throws Exception;

    /** 新增/更新规则（含 targets 全量替换）；返回规则 id */
    long save(ForwardRule rule) throws Exception;

    /** 删除规则及其 targets */
    void delete(long id) throws Exception;
}
