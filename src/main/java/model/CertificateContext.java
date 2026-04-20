package model;

// model/Context.java 上下文证书类

import java.util.HashMap;
import java.util.Map;

public class CertificateContext {
    public String serverURL;
    public String userName;
    public String password;
    public String certDN;
    public String certSN;

    public Map<String, Object> ext = new HashMap<>();
}