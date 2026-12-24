package top.srcrs.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 字符串摘要（哈希）工具类。
 * <p>
 * 提供 MD5 / SHA-256 摘要计算，统一返回<strong>固定长度小写十六进制字符串</strong>。
 * <p>
 * 注意：MD5 已不再安全，密码存储、数字签名等安全敏感场景请使用
 * {@link #sha256Hex(String)} 或更强的算法（SHA-512 / BLAKE2 等）。
 *
 * @author srcrs
 * @since 2020-10-31
 */
public final class Encryption {

    /** 十六进制格式化器（无状态，线程安全，静态复用即可） */
    private static final HexFormat HEX = HexFormat.of();

    /**
     * 每个线程缓存一个 MessageDigest 实例，避免每次 getInstance 查表与反射开销。
     * MessageDigest 非线程安全，故用 ThreadLocal 隔离。
     */
    private static final ThreadLocal<MessageDigest> MD5_DIGEST =
            ThreadLocal.withInitial(() -> createDigest("MD5"));

    private static final ThreadLocal<MessageDigest> SHA256_DIGEST =
            ThreadLocal.withInitial(() -> createDigest("SHA-256"));

    /** 工具类禁止实例化 */
    private Encryption() {
        throw new AssertionError("工具类不允许实例化");
    }

    /**
     * 对字符串进行 MD5 加密（兼容旧接口）。
     *
     * @param str 原始字符串；为 {@code null} 返回空串
     * @return 固定 32 位小写十六进制字符串；入参为 {@code null} 时返回空串
     * @deprecated 命名不符合 Java 规范；MD5 已不安全。
     *             请使用 {@link #md5Hex(String)} 或 {@link #sha256Hex(String)}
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
        return digestHex(MD5_DIGEST, str);
    }

    /**
     * 对字符串计算 SHA-256 摘要。
     *
     * @param str 原始字符串；为 {@code null} 返回空串
     * @return 固定 64 位小写十六进制字符串
     */
    public static String sha256Hex(String str) {
        return digestHex(SHA256_DIGEST, str);
    }

    /* ==================== 内部实现 ==================== */

    /**
     * 通用摘要计算。
     *
     * @param holder 线程私有的 MessageDigest 持有者
     * @param str    原始字符串
     * @return 小写十六进制字符串
     */
    private static String digestHex(ThreadLocal<MessageDigest> holder, String str) {
        if (str == null) {
            return "";
        }
        MessageDigest md = holder.get();
        md.reset(); // 防御性 reset：若上次调用在 update 后抛异常，可避免状态残留
        byte[] digest = md.digest(str.getBytes(StandardCharsets.UTF_8));
        return HEX.formatHex(digest);
    }

    /**
     * 创建 MessageDigest 实例。
     *
     * @param algorithm JCA 标准算法名
     * @return MessageDigest 实例
     * @throws ExceptionInInitializerError 当 JVM 不支持该算法时抛出
     */
    private static MessageDigest createDigest(String algorithm) {
        try {
            return MessageDigest.getInstance(algorithm);
        } catch (NoSuchAlgorithmException e) {
            // MD5 / SHA-256 是 JDK 强制支持算法，正常不会触发
            throw new ExceptionInInitializerError("JVM 不支持算法: " + algorithm);
        }
    }
}
