package api;

import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;

/**
 * 管理 API 令牌鉴权（替代原 AdminHttpServer.checkAuth）。
 * token 可通过查询参数 token 或请求头 X-Admin-Token 传递；未配置令牌时放行。
 */
public class AdminAuthInterceptor implements HandlerInterceptor {

    private final String expected;

    public AdminAuthInterceptor(String expected) {
        this.expected = expected;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (expected == null || expected.isEmpty()) {
            return true;
        }
        String token = request.getParameter("token");
        if (token == null) {
            token = request.getHeader("X-Admin-Token");
        }
        if (token != null && token.equals(expected)) {
            return true;
        }
        byte[] body = "{\"code\":-1,\"msg\":\"forbidden\"}".getBytes(StandardCharsets.UTF_8);
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json;charset=UTF-8");
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
        return false;
    }
}
