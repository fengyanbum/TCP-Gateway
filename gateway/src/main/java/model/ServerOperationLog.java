package model;

// model/ServerOperationLog.java Server操作日志模型
public class ServerOperationLog {
    public long id;
    public int port;

    public String operationType;
    public String operationDesc;
    public String operator;
    public String ipAddress;

    public String requestData;
    public String responseData;
    public String resultStatus;
    public String errorMessage;
    public Long durationMs;

    public long createTime;
}
