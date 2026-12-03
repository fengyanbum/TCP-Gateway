package core;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import plugin.ForwardRule;
import plugin.ForwardStrategy;
import plugin.ForwardTarget;
import plugin.MatchType;
import repository.JdbcValues;

import java.sql.PreparedStatement;
import java.util.List;

/**
 * 转发规则仓储：JdbcTemplate + 显式 RowMapper，无反射映射。
 * 多语句写入由 TransactionTemplate 管理，规则与目标保证原子性。
 */
public class ForwardRuleRepositoryImpl implements ForwardRuleRepository {

    private static final RowMapper<ForwardRule> RULE_MAPPER = (rs, rowNum) -> {
        ForwardRule r = new ForwardRule();
        r.id = JdbcValues.readLong(rs, "id");
        r.port = JdbcValues.readInt(rs, "port");
        r.receiveUrl = rs.getString("receive_url");
        r.matchType = MatchType.fromCode(JdbcValues.readInt(rs, "match_type"));
        r.targetUrl = rs.getString("target_url");
        r.encryptMode = JdbcValues.readInt(rs, "encrypt_mode");
        r.encryptCertName = rs.getString("encrypt_cert_name");
        r.signMode = JdbcValues.readInt(rs, "sign_mode");
        r.signCertName = rs.getString("sign_cert_name");
        r.strategy = ForwardStrategy.fromCode(JdbcValues.readInt(rs, "forward_strategy"));
        r.timeoutMs = JdbcValues.readLong(rs, "timeout_ms");
        return r;
    };

    private static final RowMapper<ForwardTarget> TARGET_MAPPER = (rs, rowNum) -> {
        ForwardTarget t = new ForwardTarget();
        t.id = JdbcValues.readLong(rs, "id");
        t.host = rs.getString("host");
        t.port = JdbcValues.readInt(rs, "port");
        t.seq = JdbcValues.readInt(rs, "seq");
        t.weight = JdbcValues.readInt(rs, "weight");
        return t;
    };

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public ForwardRuleRepositoryImpl(JdbcTemplate jdbc, PlatformTransactionManager txManager) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(txManager);
    }

    @Override
    public ForwardRule match(int port, String url) {
        if (url == null) return null;
        List<ForwardRule> rows = jdbc.query("SELECT * FROM gw_forward_rule WHERE port=? AND status=1",
                RULE_MAPPER, port);

        ForwardRule best = null;
        int bestRank = -1; // 0=精确 1=前导(按前缀长度取最长)
        for (ForwardRule r : rows) {
            if (r.receiveUrl == null) continue;
            boolean hit = (r.matchType == MatchType.EXACT)
                    ? url.equals(r.receiveUrl)
                    : url.startsWith(r.receiveUrl);
            if (!hit) continue;

            // nginx 风格：精确(0) 优先于 前导(1)；同类前导取最长前缀
            int rank = (r.matchType == MatchType.EXACT) ? 0 : (1000 - Math.min(r.receiveUrl.length(), 999));
            if (best == null || rank < bestRank) {
                best = r;
                bestRank = rank;
            }
        }
        if (best != null) {
            best.targets = loadTargets(best.id);
        }
        return best;
    }

    @Override
    public List<ForwardRule> findAllByPort(int port) {
        List<ForwardRule> list = jdbc.query("SELECT * FROM gw_forward_rule WHERE port=? AND status=1 ORDER BY id",
                RULE_MAPPER, port);
        for (ForwardRule r : list) {
            r.targets = loadTargets(r.id);
        }
        return list;
    }

    @Override
    public ForwardRule findById(long id) {
        List<ForwardRule> list = jdbc.query("SELECT * FROM gw_forward_rule WHERE id=?", RULE_MAPPER, id);
        if (list.isEmpty()) return null;
        ForwardRule r = list.get(0);
        r.targets = loadTargets(r.id);
        return r;
    }

    @Override
    public long save(ForwardRule rule) {
        long now = System.currentTimeMillis();
        return tx.execute(status -> {
            if (rule.id > 0) {
                jdbc.update("UPDATE gw_forward_rule SET port=?, receive_url=?, match_type=?, target_url=?, "
                                + "encrypt_mode=?, encrypt_cert_name=?, sign_mode=?, sign_cert_name=?, "
                                + "forward_strategy=?, timeout_ms=?, status=?, update_time=? WHERE id=?",
                        rule.port, rule.receiveUrl, rule.matchType.code, rule.targetUrl,
                        rule.encryptMode, rule.encryptCertName, rule.signMode, rule.signCertName,
                        rule.strategy == null ? 1 : rule.strategy.ordinal() + 1, rule.timeoutMs, 1, now, rule.id);
                jdbc.update("DELETE FROM gw_forward_rule_target WHERE rule_id=?", rule.id);
            } else {
                String sql = "INSERT INTO gw_forward_rule(port, receive_url, match_type, target_url, "
                        + "encrypt_mode, encrypt_cert_name, sign_mode, sign_cert_name, "
                        + "forward_strategy, timeout_ms, status, create_time, update_time) "
                        + "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)";
                rule.id = insertAndGetId(sql, rule.port, rule.receiveUrl, rule.matchType.code,
                        rule.targetUrl, rule.encryptMode, rule.encryptCertName, rule.signMode, rule.signCertName,
                        rule.strategy == null ? 1 : rule.strategy.ordinal() + 1, rule.timeoutMs, 1, now, now);
            }
            saveTargets(rule);
            return rule.id;
        });
    }

    @Override
    public void delete(long id) {
        tx.executeWithoutResult(status -> {
            jdbc.update("DELETE FROM gw_forward_rule_target WHERE rule_id=?", id);
            jdbc.update("DELETE FROM gw_forward_rule WHERE id=?", id);
        });
    }

    private List<ForwardTarget> loadTargets(long ruleId) {
        return jdbc.query("SELECT * FROM gw_forward_rule_target WHERE rule_id=? ORDER BY seq",
                TARGET_MAPPER, ruleId);
    }

    private void saveTargets(ForwardRule rule) {
        if (rule.targets == null) return;
        int seq = 0;
        for (ForwardTarget t : rule.targets) {
            t.seq = seq++;
            jdbc.update("INSERT INTO gw_forward_rule_target(rule_id, host, port, seq, weight) VALUES(?,?,?,?,?)",
                    rule.id, t.host, t.port, t.seq, t.weight);
        }
    }

    private long insertAndGetId(String sql, Object... params) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"id"});
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            return ps;
        }, keyHolder);
        return keyHolder.getKey() == null ? 0 : keyHolder.getKey().longValue();
    }
}
