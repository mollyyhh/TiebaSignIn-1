package top.srcrs.domain;

/**
 * 用户 BDUSS 单例容器。
 *
 * @author srcrs
 * @since 2020-10-31
 */
public final class Cookie {

    private static final Cookie INSTANCE = new Cookie();

    private String bduss = "";

    private Cookie() {}

    public static Cookie getInstance() {
        return INSTANCE;
    }

    public String getBDUSS() {
        return bduss;
    }

    public void setBDUSS(String bduss) {
        this.bduss = bduss == null ? "" : bduss.trim();
    }

    public String getCookie() {
        return "BDUSS=" + bduss;
    }
}
