package top.srcrs;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import org.apache.http.HttpEntity;
import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import top.srcrs.domain.Cookie;
import top.srcrs.util.Encryption;
import top.srcrs.util.Request;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 程序运行入口：登录 → 拉取关注列表 → 签到 → 推送结果
 *
 * @author srcrs
 * @since 2020-10-31
 */
public class Run {

    private static final Logger LOGGER = LoggerFactory.getLogger(Run.class);

    /** 获取用户所有关注贴吧 */
    private static final String LIKE_URL = "https://tieba.baidu.com/mo/q/newmoindex";
    /** 获取用户的 tbs */
    private static final String TBS_URL = "http://tieba.baidu.com/dc/common/tbs";
    /** 贴吧签到接口 */
    private static final String SIGN_URL = "http://c.tieba.baidu.com/c/c/forum/sign";

    /** 最大签到轮数 */
    private static final int MAX_ROUNDS = 5;
    /** 两轮之间等待分钟数（防止风控） */
    private static final int ROUND_INTERVAL_MINUTES = 5;

    /** 用户关注的贴吧总数 */
    private int followNum;
    /** 待签到的贴吧（forum_name 已做 + -> %2B 转义） */
    private final List<String> follow = new ArrayList<>();
    /** 已签到的贴吧 */
    private final List<String> success = new ArrayList<>();
    /** 用户的 tbs */
    private String tbs = "";

    public static void main(String[] args) {
        if (args.length == 0 || args[0].trim().isEmpty()) {
            LOGGER.error("请在 Secrets 中填写 BDUSS");
            return;
        }
        Cookie.getInstance().setBDUSS(args[0]);

        Run run = new Run();
        run.getTbs();
        if (run.tbs.isEmpty()) {
            LOGGER.error("tbs 获取失败，终止签到");
            return;
        }
        run.getFollow();
        run.runSign();
        LOGGER.info("共 {} 个贴吧 - 成功: {} - 失败: {}",
                run.followNum, run.success.size(), run.followNum - run.success.size());

        if (args.length >= 2 && !args[1].trim().isEmpty()) {
            run.send(args[1]);
        }
    }

    /** 登录获取 tbs */
    public void getTbs() {
        JSONObject jsonObject = Request.get(TBS_URL);
        if (jsonObject == null) {
            LOGGER.warn("获取 tbs 失败：接口返回空");
            return;
        }
        if (!"1".equals(jsonObject.getString("is_login"))) {
            LOGGER.warn("获取 tbs 失败 -- {}", jsonObject);
            return;
        }
        String newTbs = jsonObject.getString("tbs");
        if (newTbs == null || newTbs.isEmpty()) {
            LOGGER.warn("获取 tbs 失败：tbs 字段为空 -- {}", jsonObject);
            return;
        }
        tbs = newTbs;
        LOGGER.info("获取 tbs 成功");
    }

    /** 获取用户所关注的贴吧列表 */
    public void getFollow() {
        JSONObject jsonObject = Request.get(LIKE_URL);
        if (jsonObject == null) {
            LOGGER.warn("获取贴吧列表失败：接口返回空");
            return;
        }
        JSONObject data = jsonObject.getJSONObject("data");
        if (data == null) {
            LOGGER.warn("获取贴吧列表失败：data 字段缺失 -- {}", jsonObject);
            return;
        }
        JSONArray jsonArray = data.getJSONArray("like_forum");
        if (jsonArray == null) {
            LOGGER.warn("获取贴吧列表失败：like_forum 字段缺失 -- {}", jsonObject);
            return;
        }

        int rawCount = jsonArray.size();
        int skipped = 0;
        for (int i = 0; i < rawCount; i++) {
            JSONObject item = jsonArray.getJSONObject(i);
            if (item == null) { skipped++; continue; }
            String forumName = item.getString("forum_name");
            if (forumName == null || forumName.isEmpty()) { skipped++; continue; }
            if ("0".equals(item.getString("is_sign"))) {
                follow.add(forumName.replace("+", "%2B"));
            } else {
                success.add(forumName);
            }
        }
        followNum = follow.size() + success.size();
        LOGGER.info("获取贴吧列表成功：接口返回 {}，有效 {}，待签到 {}{}",
                rawCount, followNum, follow.size(),
                skipped > 0 ? "，跳过无效 " + skipped + " 条" : "");
    }

    /** 开始签到。最多重试 {@value #MAX_ROUNDS} 轮，每轮之间等待 {@value #ROUND_INTERVAL_MINUTES} 分钟。 */
    public void runSign() {
        int round = 0;
        while (success.size() < followNum && round < MAX_ROUNDS) {
            round++;
            LOGGER.info("-----第 {} 轮签到开始-----", round);
            LOGGER.info("还剩 {} 贴吧需要签到", followNum - success.size());

            Iterator<String> iterator = follow.iterator();
            while (iterator.hasNext()) {
                String s = iterator.next();
                String rotation = s.replace("%2B", "+");
                String sign = Encryption.md5Hex(
                        "kw=" + rotation + "tbs=" + tbs + "tiebaclient!!!");
                String body = "kw=" + s + "&tbs=" + tbs + "&sign=" + sign;
                try {
                    JSONObject post = Request.post(SIGN_URL, body);
                    if (post != null && "0".equals(post.getString("error_code"))) {
                        iterator.remove();
                        success.add(rotation);
                        LOGGER.info("{}: 签到成功", rotation);
                    } else {
                        LOGGER.warn("{}: 签到失败", rotation);
                    }
                } catch (Exception e) {
                    LOGGER.warn("{}: 签到异常", rotation, e);
                }
            }

            if (success.size() >= followNum) {
                break;
            }
            try {
                TimeUnit.MINUTES.sleep(ROUND_INTERVAL_MINUTES);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                LOGGER.warn("签到被中断，提前结束");
                return;
            }
            getTbs();
        }
    }

    /**
     * 通过 Server 酱推送运行结果。
     *
     * @param sckey Server 酱的 SCKEY
     */
    public void send(String sckey) {
        String text = "总: " + followNum + " - 成功: " + success.size()
                + " 失败: " + (followNum - success.size());
        String desp = "共 " + followNum + " 贴吧\n\n"
                + "成功: " + success.size() + " 失败: " + (followNum - success.size());

        String body = "text=" + urlEncode(text)
                + "&desp=" + urlEncode("TiebaSignIn运行结果\n\n" + desp);

        String url = "https://sc.ftqq.com/" + sckey + ".send";
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpPost httpPost = new HttpPost(url);
            httpPost.addHeader("Content-Type", "application/x-www-form-urlencoded");
            httpPost.setEntity(new StringEntity(body, StandardCharsets.UTF_8));

            HttpResponse resp = client.execute(httpPost);
            int status = resp.getStatusLine().getStatusCode();
            HttpEntity entity = resp.getEntity();
            String respContent = entity == null ? ""
                    : EntityUtils.toString(entity, StandardCharsets.UTF_8);

            if (status < 400) {
                LOGGER.info("Server 酱推送正常: {}", respContent);
            } else {
                LOGGER.warn("Server 酱推送失败: status={}, body={}", status, respContent);
            }
        } catch (Exception e) {
            LOGGER.error("Server 酱发送失败", e);
        }
    }

    private static String urlEncode(String s) {
        try {
            return URLEncoder.encode(s, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return s;
        }
    }
}
