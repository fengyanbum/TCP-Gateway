package model;

// model/PortConfig.java 配置模型
public class PortConfig {
    public int port; //端口
    public String jarPath; //jar路径
    public String className; //类名

    // ==========================================
    // 协议配置：
    // lengthHeaderLength = 0 → 无长度头（纯数据）
    // lengthHeaderLength = 2 → 2字节长度头
    // lengthHeaderLength = 4 → 4字节长度头
    // ==========================================
    public int lengthHeaderLength = 0; //长度头


    public boolean needDecrypt = true;
    public boolean needEncrypt = true;
    public boolean needVerify = true;
    public boolean needSign = true;

    public String signServerURL;
    public String signServerUserName;
    public String signServerPassword;
    public String signCertDN;
    public String signCertSN;

    public String encryptServerURL;
    public String encryptServerUserName;
    public String encryptServerPassword;
    public String encryptCertDN;
    public String encryptCertSN;

}