package core;

import plugin.ServerGroup;

import java.util.List;

/**
 * 服务器组仓储（全局定义，按名称引用）。
 * 对应表 server_group / server_group_node。
 */
public interface ServerGroupRepository {

    /** 列出所有服务器组及其节点 */
    List<ServerGroup> findAll() throws Exception;

    /** 按名称查询组（含节点）；不存在返回 null */
    ServerGroup findByName(String name) throws Exception;

    /** 新增组 + 节点 */
    void save(ServerGroup group) throws Exception;

    /** 更新组信息 + 全量替换节点 */
    void update(ServerGroup group) throws Exception;

    /** 删除组（被端口引用时抛异常拒绝） */
    void delete(String name) throws Exception;

    /** 是否被某端口配置引用（server_group_name 非空） */
    boolean isReferenced(String name) throws Exception;
}
