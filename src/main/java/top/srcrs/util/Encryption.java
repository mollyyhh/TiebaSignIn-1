package top.srcrs.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 字符串加密工具类
 *
 * @author srcrs
 * @since 2020-10-31
 */
public final class Encryption {

    private static final Logger LOGGER = LoggerFactory.getLogger(Encryption.class);

    private Encryption() {
        throw new AssertionError("工具类不允许实例化");
    }

    /**
     * 对字符串进行 MD5 加密，返回固定 32 位小写十六进制字符串
     *
     * @param str 原始字符串
     * @return 32 位 MD5 十六进制字符串；加密失败返回空串
     */
    public static String enCodeMd5(String str) {
        if (str == null) {
            return "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(str.getBytes(StandardCharsets.UTF_8));
            // JDK 17+ 推荐 HexFormat，可自动补全前导 0
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            LOGGER.error("MD5 算法不可用", e);
            return "";
        }
    }
}
