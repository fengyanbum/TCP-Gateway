package app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot 启动入口：内嵌 Tomcat 承载管理 API，Netty TCP 网关随容器生命周期启停。
 */
@SpringBootApplication(scanBasePackages = {"app", "api", "core", "repository"})
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
