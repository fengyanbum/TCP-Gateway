package Util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import java.util.Map.Entry;
import java.util.stream.Stream;

/**
 * 2024.12.12 添加{@link #executeInsert(Connection, String, Object)}入库方法
 */
public class JdbcUtil {

    private static final Logger log = LoggerFactory.getLogger(JdbcUtil.class);
    private static boolean connPoolClose = true;
    protected static String dbURL = "";
    String url;

    public static synchronized Connection getConnection(String driver, String url, String user, String password)
            throws SQLException, ClassNotFoundException {
        try {
            Class.forName(driver);
            Connection conn = DriverManager.getConnection(url, user, password);
            dbURL = conn.getMetaData().getURL();
            dbURL = dbURL.substring(dbURL.lastIndexOf("@") + 1);
            return conn;
        } catch (SQLException e) {
            log.error("数据库连接失败: " + e.getMessage());
            throw e; // 重新抛出 SQLException
        } catch (ClassNotFoundException e) {
            log.error("数据库驱动类未找到: " + e.getMessage());
            throw e; // 重新抛出 ClassNotFoundException
        } catch (Exception e) {
            log.error("未知错误: " + e.getMessage());
            throw new SQLException("数据库连接时发生未知错误", e); // 统一封装为 SQLException
        }
    }

    public static int getCountBySql(Connection conn, String sql) throws SQLException {
        Object[] args = {};
        return getCountBySql(conn, sql, args);
    }

    public static int getCountBySql(Connection conn, String sql, Object[] args) throws SQLException {
        PreparedStatement pstmt = null;
        ResultSet rs = null;
        try {
            pstmt = conn.prepareStatement(sql);
            for (int i = 0; i < args.length; i++) {
                pstmt.setObject(i + 1, args[i]);
            }
            rs = pstmt.executeQuery();
            rs.next();
            int i = rs.getBigDecimal(1).intValue();
            return i;
        } catch (SQLException e) {
            log.error(e.getMessage());
            throw e;
        } finally {
            close(pstmt, rs, conn);
        }
    }

    private static List<Object[]> getListFromResultSet(ResultSet rs) throws SQLException {
        ResultSetMetaData rsmd = rs.getMetaData();
        int columnCount = rsmd.getColumnCount();
        List<Object[]> list = new ArrayList<>();
        while (rs.next()) {
            Object[] result = new Object[columnCount];
            for (int i = 0; i < columnCount; i++) {
                result[i] = rs.getObject(i + 1);
            }
            list.add(result);
        }
        return list;
    }

    @SuppressWarnings("unused")
    private static List<Object[]> getListFromResultSet(ResultSet rs, int offset, int size) throws SQLException {
        ResultSetMetaData rsmd = rs.getMetaData();
        int columnCount = rsmd.getColumnCount();
        List<Object[]> list = new ArrayList<>();
        if (offset > 0) {
            rs.absolute(offset);
        }
        int r = 0;
        while ((rs.next()) && (r < size)) {
            Object[] result = new Object[columnCount];
            for (int i = 0; i < columnCount; i++) {
                result[i] = rs.getObject(i + 1);
            }
            list.add(result);
            r++;
        }
        return list;
    }

    public static int getIntResult(Connection conn, String sql) throws SQLException {
        Object[] args = {};
        return getIntResult(conn, sql, args);
    }

    public static int getIntResult(Connection conn, String sql, Object[] args) throws SQLException {
        int number = 0;
        long beginTime = 0L;
        beginTime = System.currentTimeMillis();
        PreparedStatement pstmt = null;
        ResultSet rs = null;
        try {
            pstmt = conn.prepareStatement(sql);
            for (int i = 0; i < args.length; i++) {
                pstmt.setObject(i + 1, args[i]);
            }
            rs = pstmt.executeQuery();
            if (rs.next())
                number = rs.getInt(1);
        } catch (SQLException e) {
            log.error(e.getMessage());
            log.error("查询出错: " + e.getMessage());
            log.error("出错语句：" + sql);
            throw e;
        } finally {
            // close(ps, rs, con);
            close(pstmt, rs, null);
        }
        long endTime = System.currentTimeMillis();
        log.debug("[DataSource]:" + dbURL + " [SQL]: " + sql + " [Cost]: " + StrTools.getPeriodOfTime(beginTime, endTime));
        return number;
    }

    public static String getStringResult(Connection conn, String sql) throws SQLException {
        Object[] args = {};
        return getStringResult(conn, sql, args);
    }


    public static String getStringResult(Connection conn, String sql, Object[] args) throws SQLException {
        String str = null;
        long beginTime = 0L;
        beginTime = System.currentTimeMillis();
        PreparedStatement pstmt = null;
        ResultSet rs = null;
        try {
            pstmt = conn.prepareStatement(sql);
            for (int i = 0; i < args.length; i++) {
                pstmt.setObject(i + 1, args[i]);
            }
            rs = pstmt.executeQuery();
            if (rs.next())
                str = rs.getString(1);
        } catch (SQLException e) {
            log.error(e.getMessage());
            log.error("查询出错: " + e.getMessage());
            log.error("出错语句：" + sql);
            throw e;
        } finally {
            // close(ps, rs, con);
            close(pstmt, rs, null);
        }
        long endTime = System.currentTimeMillis();
        log.debug("[DataSource]:" + dbURL + " [SQL]: " + sql + " [Cost]: " + StrTools.getPeriodOfTime(beginTime, endTime));
        return str;
    }

    public static HashMap<String, Object> getSingleRowResult(Connection conn, String sql) throws SQLException {
        Object[] args = {};
        return getSingleRowResult(conn, sql, args);
    }

    public static HashMap<String, Object> getSingleRowResult(Connection conn, String sql, Object[] args) throws SQLException {
        long beginTime = System.currentTimeMillis();
        PreparedStatement pstmt = null;
        ResultSet rs = null;
        HashMap<String, Object> singleRow = null;
        try {
            pstmt = conn.prepareStatement(sql);
            for (int i = 0; i < args.length; i++) {
                pstmt.setObject(i + 1, args[i]);
            }
            rs = pstmt.executeQuery();
            singleRow = rsToMap(rs);
        } catch (SQLException sqle) {
            log.error("查询出错: " + sqle.getMessage());
            log.error("出错语句：" + sql);
            throw sqle;
        } finally {
            close(pstmt, rs, null);
        }
        long endTime = System.currentTimeMillis();
        log.debug("[DataSource]:" + dbURL + " [SQL]: " + sql + " [Cost]: " + StrTools.getPeriodOfTime(beginTime, endTime));
        return singleRow;
    }

    @Deprecated
    public static List<Object[]> getListOraclePageBySql(Connection conn, String sql, int offset, int size) throws SQLException {
        StringBuilder sqlBufferPage = new StringBuilder();
        sqlBufferPage.append("select /*+ FIRST_ROWS */ * from (select row_.*, rownum rownum_ from ( ");
        sqlBufferPage.append(sql);
        sqlBufferPage.append(" ) row_ where rownum <=").append(offset + size).append(") where rownum_ >").append(offset);
        PreparedStatement ps = null;
        ResultSet rs = null;
        List<Object[]> list = null;
        try {
            ps = conn.prepareStatement(sqlBufferPage.toString());
            rs = ps.executeQuery();
            list = getListFromResultSet(rs);
        } catch (SQLException e) {
            log.error(e.getMessage());
            throw e;
        } finally {
            close(ps, rs, null);
        }
        return list;
    }

    public static String[] getColumnName(Connection conn, String sql) throws SQLException {
        Object[] args = {};
        return getColumnName(conn, sql, args);
    }

    /**
     * oracle适配，不再适用
     *
     * @param conn
     * @param sql
     * @param args
     * @return
     * @throws SQLException
     */
    @Deprecated
    public static String[] getColumnName(Connection conn, String sql, Object[] args) throws SQLException {
        StringBuilder sqlBufferPage = new StringBuilder();
        sqlBufferPage.append("select /*+ FIRST_ROWS */ * from (select row_.*, rownum rownum_ from ( ");
        sqlBufferPage.append(sql);
        sqlBufferPage.append(" ) row_ where rownum <=1" + ") where rownum_ >" + 0);
        PreparedStatement pstmt = null;
        ResultSet rs = null;
        String[] columns = null;
        try {
            pstmt = conn.prepareStatement(sqlBufferPage.toString());
            for (int i = 0; i < args.length; i++) {
                pstmt.setObject(i + 1, args[i]);
            }
            rs = pstmt.executeQuery();
            ResultSetMetaData rsmd = rs.getMetaData();
            int columnCount = rsmd.getColumnCount();
            columns = new String[columnCount];
            for (int i = 1; i <= columnCount; i++) {
                columns[i - 1] = rsmd.getColumnLabel(i);
            }
        } catch (SQLException e) {
            log.error(e.getMessage());
            throw e;
        } finally {
            close(pstmt, rs, null);
        }
        return columns;
    }

    public static int executeLockTable(Connection conn, String tableName) throws SQLException {
        String sql = "LOCK TABLE " + tableName + " IN EXCLUSIVE MODE";
        return executeUpdate(conn, sql);
    }

    public static int executeUpdate(Connection conn, String sql) throws SQLException {
        Object[] args = {};
        return executeUpdate(conn, sql, args);
    }

    public static int executeUpdate(Connection conn, String sql, Object[] args) throws SQLException {
        long beginTime = System.currentTimeMillis();
        PreparedStatement pstmt = null;
        try {
            pstmt = conn.prepareStatement(sql);
            for (int i = 0; i < args.length; i++) {
                pstmt.setObject(i + 1, args[i]);
            }
            int i = pstmt.executeUpdate();
            long endTime = System.currentTimeMillis();
            log.debug("[DataSource]:" + dbURL + " [SQL]: " + sql + " [RowNUM]: " + i + " [Cost]: " + StrTools.getPeriodOfTime(beginTime, endTime));
            return i;
        } catch (SQLException e) {
            log.error("执行出错: " + e.getMessage());
            log.error("出错语句：" + sql);
            throw e;
        } finally {
            close(pstmt, null, null);
        }
    }

    public static int executeUpdate(Connection conn, String tab, HashMap<String, Object> colmap, String wherename) throws SQLException {
        return executeUpdate(conn, tab, colmap, wherename, new Object[0]);
    }


    public static int executeUpdate(Connection conn, String table, Map<String, Object> columnMap, String whereException, Object[] whereParams) throws SQLException {
        StringBuilder cols = new StringBuilder();
        List<Object> params = new ArrayList<>();
        for (Entry<String, Object> entry : columnMap.entrySet()) {
//            if (entry.getValue() instanceof String) {
//                cols.append(" ,").append(entry.getKey()).append("='").append(entry.getValue().toString().replaceAll("'", "''")).append("'");
//            } else {
//                cols.append(" ,").append(entry.getKey()).append("=").append(entry.getValue());
//            }
            cols.append(" ,").append(entry.getKey()).append("=?");
            params.add(entry.getValue());
        }
        cols = new StringBuilder(cols.substring(2));
        // colmap.clear();
        String sql = "update " + table + " set " + cols + " " + whereException;
        params.addAll(Arrays.asList(whereParams));
        return executeUpdate(conn, sql, params.toArray());
    }


    public static <T> int executeUpdate(Connection conn, String tab, T tableBean, Set<String> keys, boolean nullSkip) throws SQLException {
        Set<String> ks = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        ks.addAll(keys);
        String sql = "";
        StringBuilder cols = new StringBuilder();
        StringBuilder whereString = new StringBuilder();
        List<Object> valueParams = new ArrayList<>();
        List<Object> whereParams = new ArrayList<>();
        Class<?> clazz = tableBean.getClass();
        try {
            Field[] columns = clazz.getDeclaredFields();
            for (Field column : columns) {
                String colName = column.getName();
                String colvalue = "";
                String getterName = "get" + Character.toUpperCase(colName.charAt(0)) + colName.substring(1);
                Method getter = clazz.getMethod(getterName);
                Object colValue = getter.invoke(tableBean);

                if (colValue == null) {
                    if (!ks.contains(colName) && !nullSkip) {
                        cols.append(", ").append(colName).append(" = null");
                    }
                    continue;
                }
//                switch (colValue.getClass().getSimpleName()) {
//                    case "Integer":
//                    case "int":
//                        break;
//                    case "Double":
//                    case "double":
//                        break;
//                    default:
//                        colvalue = "'" + String.valueOf(colValue).replaceAll("'", "''") + "'";
//                }

                if (ks.contains(colName)) {
//                    whereString.append(" AND ").append(colName).append(" = ").append(colvalue);
                    whereString.append(" AND ").append(colName).append(" = ?");
                    whereParams.add(colvalue);
                } else {
//                    cols.append(", ").append(colName).append(" = ").append(colvalue);
                    cols.append(", ").append(colName).append(" = ?");
                    valueParams.add(colvalue);
                }
            }

            if (cols.length() > 0) {
                sql = "update " + tab + " set " + cols.substring(2);
                if (whereString.length() > 0) {
                    sql = " where " + whereString.substring(5);
                }
            }
        } catch (NoSuchMethodException e) {
            throw new SQLException("字段方法不存在。\n" + e);
        } catch (InvocationTargetException | IllegalAccessException e) {
            throw new SQLException("字段类型与设置不一致。\n" + e);
        }

        Stream<?> valueStream = valueParams.stream();
        Stream<?> whereStream = whereParams.stream();
        Object[] params = Stream.concat(valueStream, whereStream).toArray();
        return executeUpdate(conn, sql, params);
    }

    public static <T> int executeInsert(Connection conn, String tab, T tableBean) throws SQLException {
        StringBuilder colnames = new StringBuilder();
        StringBuilder colvals = new StringBuilder();
        List<Object> valueParams = new ArrayList<>();
        Class<?> clazz = tableBean.getClass();
        try {
            Field[] columns = clazz.getDeclaredFields();
            for (Field column : columns) {
                String colName = column.getName();
                String getterName = "get" + Character.toUpperCase(colName.charAt(0)) + colName.substring(1);
                Method getter = clazz.getMethod(getterName);
                Object colValue = getter.invoke(tableBean);
                if (colValue == null) {
                    continue;
                }
                colnames.append(" ,").append(colName);
                colvals.append(" ,?");
                valueParams.add(colValue);
//                switch (colValue.getClass().getSimpleName()) {
//                    case "Integer":
//                    case "int":
//                        colvals.append(" ,").append(colValue);
//                        break;
//                    case "Double":
//                    case "double":
//                        colvals.append(" ,").append(colValue);
//                        break;
//                    default:
//                        colvals.append(" ,'").append(String.valueOf(colValue).replaceAll("'", "''")).append("'");
//                }
            }
        } catch (NoSuchMethodException e) {
            throw new SQLException("字段方法不存在。\n" + e);
        } catch (InvocationTargetException | IllegalAccessException e) {
            throw new SQLException("字段类型与设置不一致。\n" + e);
        }
        colnames = new StringBuilder(colnames.substring(2));
        colvals = new StringBuilder(colvals.substring(2));
        String sql = "insert into " + tab + "(" + colnames + ") values (" + colvals + ")";
        return executeUpdate(conn, sql, valueParams.toArray());
    }

    public static int executeInsert(Connection conn, String tab, Map<String, Object> columnMap) throws SQLException {
        StringBuilder colnames = new StringBuilder();
        StringBuilder colvals = new StringBuilder();
        List<Object> valueParams = new ArrayList<>();
        for (Entry<String, Object> entry : columnMap.entrySet()) {
            colnames.append(" ,").append(entry.getKey());
            colvals.append(" ,?");
            valueParams.add(entry.getValue());
//            if (entry.getValue() instanceof String) {
//                colvals.append(" ,'").append(entry.getValue().toString().replaceAll("'", "''")).append("'");
//            } else {
//                colvals.append(" ,").append(entry.getValue());
//            }
        }
        columnMap.clear();
        colnames = new StringBuilder(colnames.substring(2));
        colvals = new StringBuilder(colvals.substring(2));
        String sql = "insert into " + tab + "(" + colnames + ") values (" + colvals + ")";
        return executeUpdate(conn, sql, valueParams.toArray());
    }

    public static List<HashMap<String, Object>> ListQuery(Connection conn, String sql) throws SQLException {
        return ListQuery(conn, sql, new Object[0]);
    }

    public static List<HashMap<String, Object>> ListQuery(Connection conn, String sql, Object[] args) throws SQLException {
        long beginTime = 0L;
        beginTime = System.currentTimeMillis();
        PreparedStatement pstmt = null;
        ResultSet rs = null;
        List<HashMap<String, Object>> rsData = null;
        try {
            pstmt = conn.prepareStatement(sql);
            for (int i = 0; i < args.length; i++) {
                pstmt.setObject(i + 1, args[i]);
            }
            rs = pstmt.executeQuery();
            rsData = rsToList(rs);
        } catch (SQLException sqle) {
            log.error("查询出错: " + sqle.getMessage());
            log.error("出错语句：" + sql);
            throw sqle;
        } finally {
            if (rs != null)
                rs.close();
            if (pstmt != null)
                pstmt.close();
            rs = null;
            pstmt = null;
        }
        long endTime = System.currentTimeMillis();
        log.debug("[DataSource]:" + dbURL + " [SQL]: " + sql + "[RecordNum]:" + rsData.size() + " [Cost]: " + StrTools.getPeriodOfTime(beginTime, endTime));
        return rsData;
    }


    public static <T> List<T> ListQueryByDataBean(Connection conn, Class<T> clazz, String sql) throws SQLException {
        return ListQueryByDataBean(conn, clazz, sql, new Object[0]);
    }

    @SuppressWarnings("hiding")
    public static <T> List<T> ListQueryByDataBean(Connection conn, Class<T> clazz, String sql, Object[] args)
            throws SQLException {
        long beginTime = 0L;
        beginTime = System.currentTimeMillis();
        List<T> rsData = new ArrayList<>();
        ResultSet rs = null;
        PreparedStatement pstmt = null;
        try {
            pstmt = conn.prepareStatement(sql);
            for (int i = 0; i < args.length; i++) {
                pstmt.setObject(i + 1, args[i]);
            }
            rs = pstmt.executeQuery();
            while (rs.next()) {
                T obj = clazz.getDeclaredConstructor().newInstance();
                for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
                    String colName = rs.getMetaData().getColumnName(i);
                    Object value = rs.getObject(i);
                    // ⭐ snake_case 列名（jar_path）转 camelCase（jarPath）后再拼 setter，
                    // 否则 setJar_path 匹配不到 PortConfig.setJarPath
                    String fieldName = snakeToCamel(colName);
                    String setterName = "set" + fieldName.substring(0, 1).toUpperCase() + fieldName.substring(1);
                    // System.out.println(setterName);
                    if (value != null) {
                        Class<?> paramType = value.getClass();
                        // 针对特殊类型进行处理（例如，将 Integer 转换为 int）
                        if (value instanceof Integer) {
                            // 尝试匹配 int 或 boolean setter
                            try {
                                paramType = int.class;
                                clazz.getMethod(setterName, paramType);
                            } catch (NoSuchMethodException e1) {
                                paramType = boolean.class;
                            }
                        }
                        // 优先使用 setter；若 Bean 无对应 setter（如 PortConfig 这类 public 字段 Bean），
                        // 则回退到 Field 直接设值，避免 NoSuchMethodException 导致整个查询崩溃
                        boolean setBySetter = false;
                        try {
                            Method setter = clazz.getMethod(setterName, paramType);
                            setter.invoke(obj, value);
                            setBySetter = true;
                        } catch (NoSuchMethodException nsme) {
                            setBySetter = false;
                        }
                        if (!setBySetter) {
                            setFieldValue(clazz, obj, fieldName, value, colName);
                        }
                    }
                }
                rsData.add(obj);
            }
        } catch (SQLException sqle) {
            log.error("查询出错: " + sqle.getMessage());
            log.error("出错语句：" + sql);
            throw sqle;
        } catch (InvocationTargetException | InstantiationException | IllegalAccessException |
                 NoSuchMethodException e) {
            log.error("查询出错: " + e.getMessage());
            log.error("出错语句：" + sql);
            throw new SQLException(e);
        } finally {
            if (rs != null)
                rs.close();
            if (pstmt != null)
                pstmt.close();
            rs = null;
            pstmt = null;
        }
        long endTime = System.currentTimeMillis();
        log.debug("[DataSource]:" + dbURL + " [SQL]: " + sql + "[RecordNum]:" + rsData.size() + " [Cost]: " + StrTools.getPeriodOfTime(beginTime, endTime));
        return rsData;
    }

    public static HashMap<String, Object> rsToMap(ResultSet rs) throws SQLException {
        ResultSetMetaData rsmd = rs.getMetaData();
        int columnCount = rsmd.getColumnCount();
        HashMap<String, Object> row = null;
        if (rs.next()) {
            row = new HashMap<>(columnCount, 1.0F);
            for (int i = 1; i <= columnCount; i++) {
                if ((rsmd.getColumnType(i) == Types.CHAR) || (rsmd.getColumnType(i) == Types.VARCHAR) || (rsmd.getColumnType(i) == Types.LONGVARCHAR)) {
                    String temp = rs.getString(i);
                    row.put(rsmd.getColumnName(i).toLowerCase(), StrTools.formatNull(temp));
                } else if (rsmd.getColumnType(i) == Types.INTEGER || rsmd.getColumnType(i) == Types.SMALLINT || rsmd.getColumnType(i) == Types.TINYINT || rsmd.getColumnType(i) == Types.BIGINT) {
                    int temp;
                    if (rs.getObject(i) == null)
                        temp = 0;
                    else {
                        temp = rs.getInt(i);
                    }
                    row.put(rsmd.getColumnName(i).toLowerCase(), temp);
                } else if (rsmd.getColumnType(i) == Types.DECIMAL || rsmd.getColumnType(i) == Types.NUMERIC || rsmd.getColumnType(i) == Types.FLOAT || rsmd.getColumnType(i) == Types.DOUBLE) {
                    BigDecimal temp;
                    if (rs.getObject(i) == null)
                        temp = BigDecimal.valueOf(0);
                    else {
                        temp = rs.getBigDecimal(i);
                    }
                    row.put(rsmd.getColumnName(i).toLowerCase(), temp);
                } else {
                    row.put(rsmd.getColumnName(i).toLowerCase(), StrTools.formatNull(rs.getObject(i)));
                }
            }
        }
        return row;
    }

    public static List<HashMap<String, Object>> rsToList(ResultSet rs) throws SQLException {
        ResultSetMetaData rsmd = rs.getMetaData();
        int columnCount = rsmd.getColumnCount();
        List<HashMap<String, Object>> rs_data = new ArrayList<>();
        HashMap<String, Object> row;
        while (rs.next()) {
            row = new HashMap<>(columnCount, 1.0F);
            for (int i = 1; i <= columnCount; i++) {
                if ((rsmd.getColumnType(i) == Types.CHAR) || (rsmd.getColumnType(i) == Types.VARCHAR) || (rsmd.getColumnType(i) == Types.LONGVARCHAR)) {
                    String temp = rs.getString(i);
                    row.put(rsmd.getColumnName(i).toLowerCase(), StrTools.formatNull(temp));
                } else if (rsmd.getColumnType(i) == Types.INTEGER || rsmd.getColumnType(i) == Types.SMALLINT || rsmd.getColumnType(i) == Types.TINYINT || rsmd.getColumnType(i) == Types.BIGINT) {
                    int temp;
                    if (rs.getObject(i) == null)
                        temp = 0;
                    else {
                        temp = rs.getInt(i);
                    }
                    row.put(rsmd.getColumnName(i).toLowerCase(), temp);
                } else if (rsmd.getColumnType(i) == Types.DECIMAL || rsmd.getColumnType(i) == Types.NUMERIC || rsmd.getColumnType(i) == Types.FLOAT || rsmd.getColumnType(i) == Types.DOUBLE) {
                    BigDecimal temp;
                    if (rs.getObject(i) == null)
                        temp = BigDecimal.valueOf(0);
                    else {
                        temp = rs.getBigDecimal(i);
                    }
                    row.put(rsmd.getColumnName(i).toLowerCase(), temp);
                } else {
                    row.put(rsmd.getColumnName(i).toLowerCase(), StrTools.formatNull(rs.getObject(i)));
                }
            }
            rs_data.add(row);
        }
        row = null;
        return rs_data;
    }

    public static synchronized void close(Connection conn) {
        if (conn != null && connPoolClose) {
            try {
                conn.close();
            } catch (SQLException e) {
                log.error(e.getMessage());
            }
            conn = null;
        }
    }

    public static synchronized void closePool(Connection conn) {
        JdbcUtil.connPoolClose = false;
        JdbcUtil.close(conn);
    }

    public static void close(PreparedStatement ps, ResultSet rs, Connection conn) {
        if (rs != null) {
            try {
                rs.close();
            } catch (SQLException localSQLException1) {
            }
            rs = null;
        }
        if (ps != null) {
            try {
                ps.close();
            } catch (SQLException localSQLException2) {
            }
            ps = null;
        }
        if (conn != null) {
            try {
                conn.close();
            } catch (SQLException e) {
                log.error(e.getMessage());
            }
            conn = null;
        }
    }

    public static void close(Statement sta, ResultSet rs, Connection conn) {
        if (rs != null) {
            try {
                rs.close();
            } catch (SQLException localSQLException1) {
            }
            rs = null;
        }
        if (sta != null) {
            try {
                sta.close();
            } catch (SQLException localSQLException2) {
            }
            sta = null;
        }
        if (conn != null) {
            try {
                conn.close();
            } catch (SQLException e) {
                log.error(e.getMessage());
            }
            conn = null;
        }
    }

    public static void close(PreparedStatement ps) {
        if (ps != null) {
            try {
                ps.close();
            } catch (SQLException localSQLException) {
            }
            ps = null;
        }
    }

    public static void close(ResultSet rs) {
        if (rs != null) {
            try {
                rs.close();
            } catch (SQLException localSQLException) {
            }
            rs = null;
        }
    }

    /**
     * 将下划线命名（snake_case，如 jar_path）转换为驼峰命名（jarPath）。
     * 用于 ORM 映射时把数据库列名对齐到 Java Bean 字段名。
     */
    private static String snakeToCamel(String name) {
        StringBuilder sb = new StringBuilder();
        boolean upperNext = false;
        for (char c : name.toCharArray()) {
            if (c == '_') {
                upperNext = true;
                continue;
            }
            sb.append(upperNext ? Character.toUpperCase(c) : c);
            upperNext = false;
        }
        return sb.toString();
    }

    /**
     * setter 缺失时的回退方案：按字段名直接设值，并对 Number/String 做类型强转。
     * 找不到匹配字段时跳过并告警，不影响其它列的解析。
     */
    private static void setFieldValue(Class<?> clazz, Object obj, String fieldName, Object value, String colName) {
        try {
            Field field = clazz.getDeclaredField(fieldName);
            Object coerced = coerceValue(field.getType(), value);
            if (coerced == null) {
                log.warn("列 {} 无法转换为字段 {} (类型 {}), 已跳过", colName, fieldName, field.getType().getSimpleName());
                return;
            }
            field.setAccessible(true);
            field.set(obj, coerced);
        } catch (NoSuchFieldException e) {
            log.warn("列 {} 在类 {} 中无匹配字段 {}, 已跳过", colName, clazz.getSimpleName(), fieldName);
        } catch (IllegalAccessException e) {
            log.warn("列 {} 写入字段 {} 失败: {}", colName, fieldName, e.getMessage());
        }
    }

    /**
     * 将 DB 读出的原始值强转为目标字段类型。无法转换时返回 null（由调用方跳过并告警）。
     */
    private static Object coerceValue(Class<?> ft, Object value) {
        if (ft == String.class) {
            return value.toString();
        }
        if (ft == long.class || ft == Long.class) {
            if (value instanceof Number) return ((Number) value).longValue();
            if (value instanceof String) {
                try {
                    return Long.parseLong(((String) value).trim());
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            return null;
        }
        if (ft == int.class || ft == Integer.class) {
            if (value instanceof Number) return ((Number) value).intValue();
            if (value instanceof String) {
                try {
                    return Integer.parseInt(((String) value).trim());
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            return null;
        }
        if (ft == boolean.class || ft == Boolean.class) {
            if (value instanceof Boolean) return value;
            if (value instanceof Number) return ((Number) value).intValue() != 0;
            if (value instanceof String) {
                String s = ((String) value).trim().toLowerCase();
                return "1".equals(s) || "true".equals(s) || "y".equals(s) || "yes".equals(s);
            }
            return null;
        }
        if (ft == double.class || ft == Double.class) {
            if (value instanceof Number) return ((Number) value).doubleValue();
            if (value instanceof String) {
                try {
                    return Double.parseDouble(((String) value).trim());
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            return null;
        }
        if (ft == float.class || ft == Float.class) {
            if (value instanceof Number) return ((Number) value).floatValue();
            if (value instanceof String) {
                try {
                    return Float.parseFloat(((String) value).trim());
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            return null;
        }
        if (ft == short.class || ft == Short.class) {
            if (value instanceof Number) return ((Number) value).shortValue();
            if (value instanceof String) {
                try {
                    return Short.parseShort(((String) value).trim());
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            return null;
        }
        // 其它类型（如 BigDecimal 等）尝试直接赋值
        if (ft.isAssignableFrom(value.getClass())) {
            return value;
        }
        return null;
    }

    public static boolean isConnPoolClose() {
        return connPoolClose;
    }

    public static void setConnPoolClose(boolean connPoolClose) {
        JdbcUtil.connPoolClose = connPoolClose;
    }
}
