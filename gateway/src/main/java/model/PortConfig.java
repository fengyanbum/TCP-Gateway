package model;

import Util.DefaultParam;

// model/PortConfig.java 配置模型
public class PortConfig {
    public long id;
    public int port;
    public String jarPath;
    public String className;

    public int status = DefaultParam.STATUS.ACTIVE;
    public long createTime;
    public long updateTime;
}
