package core;

import Util.JdbcUtil;
import plugin.ServerGroup;
import plugin.ServerNode;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * 服务器组仓储 JDBC 实现（SQLite / Oracle 通用）。
 * 读取侧用 JdbcUtil.ListQuery 返回 Map 后手动映射，避免依赖 Bean 的 setter。
 */
public class ServerGroupRepositoryImpl implements ServerGroupRepository {

    private final Connection conn;

    public ServerGroupRepositoryImpl(Connection conn) {
        this.conn = conn;
    }

    @Override
    public List<ServerGroup> findAll() throws Exception {
        List<HashMap<String, Object>> rows = JdbcUtil.ListQuery(conn, "SELECT * FROM server_group ORDER BY id");
        List<ServerGroup> list = new ArrayList<>();
        for (HashMap<String, Object> m : rows) {
            ServerGroup g = mapGroup(m);
            g.nodes = loadNodes(g.id);
            list.add(g);
        }
        return list;
    }

    @Override
    public ServerGroup findByName(String name) throws Exception {
        List<HashMap<String, Object>> rows = JdbcUtil.ListQuery(conn,
                "SELECT * FROM server_group WHERE name=?", new Object[]{name});
        if (rows.isEmpty()) return null;
        ServerGroup g = mapGroup(rows.get(0));
        g.nodes = loadNodes(g.id);
        return g;
    }

    @Override
    public void save(ServerGroup group) throws Exception {
        long now = System.currentTimeMillis();
        group.createTime = now;
        group.updateTime = now;
        String sql = "INSERT INTO server_group(name, description, default_timeout_ms, create_time, update_time) "
                + "VALUES(?,?,?,?,?)";
        long id = insertAndGetId(sql, new Object[]{
                group.name, group.description, group.defaultTimeoutMs, group.createTime, group.updateTime});
        group.id = id;
        saveNodes(group);
    }

    @Override
    public void update(ServerGroup group) throws Exception {
        group.updateTime = System.currentTimeMillis();
        JdbcUtil.executeUpdate(conn,
                "UPDATE server_group SET description=?, default_timeout_ms=?, update_time=? WHERE id=?",
                new Object[]{group.description, group.defaultTimeoutMs, group.updateTime, group.id});
        // 全量替换节点
        JdbcUtil.executeUpdate(conn, "DELETE FROM server_group_node WHERE group_id=?", new Object[]{group.id});
        saveNodes(group);
    }

    @Override
    public void delete(String name) throws Exception {
        if (isReferenced(name)) {
            throw new RuntimeException("服务器组[" + name + "]被端口引用，拒绝删除");
        }
        ServerGroup g = findByName(name);
        if (g == null) return;
        JdbcUtil.executeUpdate(conn, "DELETE FROM server_group_node WHERE group_id=?", new Object[]{g.id});
        JdbcUtil.executeUpdate(conn, "DELETE FROM server_group WHERE id=?", new Object[]{g.id});
    }

    @Override
    public boolean isReferenced(String name) throws Exception {
        int cnt = JdbcUtil.getIntResult(conn,
                "SELECT count(1) FROM port_config WHERE server_group_name=?", new Object[]{name});
        return cnt > 0;
    }

    // ================= 内部 =================

    private ServerGroup mapGroup(HashMap<String, Object> m) {
        ServerGroup g = new ServerGroup();
        g.id = longValue(m.get("id"));
        g.name = (String) m.get("name");
        g.description = (String) m.get("description");
        g.defaultTimeoutMs = longValue(m.get("default_timeout_ms"));
        g.createTime = longValue(m.get("create_time"));
        g.updateTime = longValue(m.get("update_time"));
        return g;
    }

    private List<ServerNode> loadNodes(long groupId) throws Exception {
        List<HashMap<String, Object>> rows = JdbcUtil.ListQuery(conn,
                "SELECT * FROM server_group_node WHERE group_id=? ORDER BY seq", new Object[]{groupId});
        List<ServerNode> nodes = new ArrayList<>();
        for (HashMap<String, Object> m : rows) {
            ServerNode n = new ServerNode();
            n.id = longValue(m.get("id"));
            n.groupId = longValue(m.get("group_id"));
            n.host = (String) m.get("host");
            n.port = (int) longValue(m.get("port"));
            n.timeoutMs = longValue(m.get("timeout_ms"));
            n.weight = (int) longValue(m.get("weight"));
            n.seq = (int) longValue(m.get("seq"));
            nodes.add(n);
        }
        return nodes;
    }

    private void saveNodes(ServerGroup group) throws Exception {
        if (group.nodes == null) return;
        int seq = 0;
        for (ServerNode n : group.nodes) {
            n.groupId = group.id;
            n.seq = seq++;
            JdbcUtil.executeUpdate(conn,
                    "INSERT INTO server_group_node(group_id, host, port, timeout_ms, weight, seq) "
                            + "VALUES(?,?,?,?,?,?)",
                    new Object[]{n.groupId, n.host, n.port, n.timeoutMs, n.weight, n.seq});
        }
    }

    private long insertAndGetId(String sql, Object[] params) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        }
        return 0;
    }

    private long longValue(Object o) {
        if (o == null) return 0;
        if (o instanceof Number) return ((Number) o).longValue();
        try {
            return Long.parseLong(o.toString());
        } catch (Exception e) {
            return 0;
        }
    }
}
