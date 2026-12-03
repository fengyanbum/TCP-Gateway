package core;

import app.GatewayApplication;
import org.springframework.boot.SpringApplication;

/**
 * 兼容入口：保留原有 java -cp ... core.Bootstrap [dbPath] 启动方式。
 * <p>
 * 实际启动委托给 {@link GatewayApplication}（Spring Boot）。第一个命令行参数若不以 -- 开头，
 * 视为 dbPath 并转换为 --gateway.db-path，保持与原版一致。
 */
public class Bootstrap {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, normalize(args));
    }

    private static String[] normalize(String[] args) {
        if (args.length == 0 || args[0].startsWith("--")) {
            return args;
        }
        String[] out = new String[args.length];
        out[0] = "--gateway.db-path=" + args[0];
        System.arraycopy(args, 1, out, 1, args.length - 1);
        return out;
    }
}
