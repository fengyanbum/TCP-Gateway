package model;

// model/CertificateContext.java
// 瘦身为"证书引用 DTO"：只持编号，绝不含 password/serverURL 等敏感信息。
public class CertificateContext {
    /** 唯一引用，对应 gw_certificate_info.id（取代原 serverURL/password 等） */
    public long certId;
    /** SIGN / ENCRYPT（可选，便于调试） */
    public String certType;
    /** 证书名称（可选，便于调试） */
    public String certName;
}
