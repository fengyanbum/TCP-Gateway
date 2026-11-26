package model;

// model/CertificateInfo.java 证书信息模型
public class CertificateInfo {
    public long id;
    public String certName;
    public String certType;
    /** 厂商名称（如 SANSEC/WESTONE/INFOSEC），运行时按此路由到对应厂商设备客户端实现 */
    public String vendor;

    public String serverURL;
    public String username;
    public String password;
    public String certDN;
    public String certSN;

    public String extData;
    public int status = 1;
    public long createTime;
    public long updateTime;
}
