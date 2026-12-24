package top.srcrs.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 字符串摘要（哈希）工具类。
 * <p>
 * JDK 8 兼容版：不使用 {@code HexFormat}（JDK 17+），改用
 * {@code String.format("%032x", ...)} 保证前导零。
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
     * 对字符串进行 MD5 加密（兼容旧接口，命名不符合 Java 规范）。
     *
     * @param str 原始字符串；为 {@code null} 返回空串
     * @return 固定 32 位小写十六进制字符串
     * @deprecated 请使用 {@link #md5Hex(String)} 或 {@link #sha256Hex(String)}
     */
    @Deprecated
    public static String enCodeMd5(String str) {
        return md5Hex(str);
    }

    /**
     * 对字符串计算 MD5 摘要。
     *
     * @param str 原始字符串；为 {@code null} 返回空串
     * @return 固定 32 位小写十六进制字符串
     */
    public static String md5Hex(String str) {
        return digestHex("MD5", str, 32);
    }

    /**
     * 对字符串计算 SHA-256 摘要。
     *
     * @param str 原始字符串；为 {@code null} 返回空串
     * @return 固定 64 位小写十六进制字符串
     */
    public static String sha256Hex(String str) {
        return digestHex("SHA-256", str, 64);
    }

    /* ==================== 内部实现 ==================== */

    /**
     * 通用摘要计算。
     *
     * @param algorithm JCA 标准算法名
     * @param str       原始字符串
     * @param hexLen    十六进制输出长度（32 或 64）
     */
    private static String digestHex(String algorithm, String str, int hexLen) {
        if (str == null) {
            return "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance(algorithm);
            byte[] digest = md.digest(str.getBytes(StandardCharsets.UTF_8));
            // 关键：必须 format 补足前导 0，否则长度会 <32/64
            // 等价于 JDK 17+ 的 HexFormat.of().formatHex(digest)
            return String.format("%0" + hexLen + "x", new BigInteger(1, digest));
        } catch (NoSuchAlgorithmException e) {
            // MD5 / SHA-256 是 JCA 强制支持的算法，正常不会触发
            LOGGER.error("{} 算法不可用", algorithm, e);
            return "";
        }
    }
}
