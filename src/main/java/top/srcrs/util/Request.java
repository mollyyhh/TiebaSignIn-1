package top.srcrs.util;

import com.alibaba.fastjson.JSONObject;
import org.apache.http.HttpEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpRequestBase;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import top.srcrs.domain.Cookie;

import java.nio.charset.StandardCharsets;

/**
 * HTTP 请求工具类。
 * <p>
 * 统一的 {@code HttpClient} 封装：自动注入 Cookie 与 User-Agent，返回解析后的 JSON。
 * 请求失败（网络异常 / HTTP 4xx-5xx / 响应非 JSON）时返回 {@code null}，
 * 调用方必须判空。
 *
 * @author srcrs
 * @since 2020-10-31
 */
public final class Request {

    private static final Logger LOGGER = LoggerFactory.getLogger(Request.class);

    /** 模拟手机端 UA，避免被百度识别为爬虫 */
    private static final String USER_AGENT =
            "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";

    /** 单次请求超时（毫秒） */
    private static final int TIMEOUT_MS = 15_000;

    private Request() {
        throw new AssertionError("工具类不允许实例化");
    }

    /**
     * 发送 GET 请求并解析为 JSONObject。
     *
     * @param url 目标地址
     * @return 解析后的 JSON；请求失败返回 {@code null}
     */
    public static JSONObject get(String url) {
        return execute(new HttpGet(url));
    }

    /**
     * 发送 POST 请求（{@code application/x-www-form-urlencoded}）并解析为 JSONObject。
     *
     * @param url  目标地址
     * @param body 已编码好的请求体（形如 {@code a=1&b=2}）
     * @return 解析后的 JSON；请求失败返回 {@code null}
     */
    public static JSONObject post(String url, String body) {
        HttpPost post = new HttpPost(url);
        post.setHeader("Content-Type", "application/x-www-form-urlencoded");
        post.setEntity(new StringEntity(body, StandardCharsets.UTF_8));
        return execute(post);
    }

    /**
     * 统一执行入口：注入 Cookie / UA / 超时，读取响应，解析 JSON。
     */
    private static JSONObject execute(HttpRequestBase request) {
        // 注入 BDUSS Cookie
        String bduss = Cookie.getInstance().getBDUSS();
        if (bduss == null || bduss.isEmpty()) {
            LOGGER.error("BDUSS 未设置，无法发起请求: {}", request.getURI());
            return null;
        }
        request.setHeader("Cookie", "BDUSS=" + bduss);
        request.setHeader("User-Agent", USER_AGENT);
        request.setHeader("Referer", "https://tieba.baidu.com/");
        request.setHeader("Accept", "application/json, text/plain, */*");

        try (CloseableHttpClient client = HttpClients.custom()
                .setDefaultRequestConfig(buildRequestConfig())
                .build();
             CloseableHttpResponse resp = client.execute(request)) {

            int status = resp.getStatusLine().getStatusCode();
            HttpEntity entity = resp.getEntity();
            String content = entity == null
                    ? ""
                    : EntityUtils.toString(entity, StandardCharsets.UTF_8);

            if (status >= 400) {
                LOGGER.warn("HTTP 请求失败: {} status={} body={}",
                        request.getURI(), status, abbreviate(content));
                return null;
            }
            if (content.isEmpty()) {
                LOGGER.warn("HTTP 响应为空: {}", request.getURI());
                return null;
            }
            return JSONObject.parseObject(content);

        } catch (Exception e) {
            LOGGER.error("HTTP 请求异常: {}", request.getURI(), e);
            return null;
        }
    }

    private static org.apache.http.client.config.RequestConfig buildRequestConfig() {
        return org.apache.http.client.config.RequestConfig.custom()
                .setConnectTimeout(TIMEOUT_MS)
                .setConnectionRequestTimeout(TIMEOUT_MS)
                .setSocketTimeout(TIMEOUT_MS)
                .build();
    }

    /** 日志里截断超长响应，避免日志被冲爆 */
    private static String abbreviate(String s) {
        return s.length() <= 500 ? s : s.substring(0, 500) + "...(truncated)";
    }
}
