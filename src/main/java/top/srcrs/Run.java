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
    // 用有效条目数做统计基数，避免 runSign 空跑 5 轮
    followNum = follow.size() + success.size();
    LOGGER.info("获取贴吧列表成功：接口返回 {}，有效 {}，待签到 {}{}",
            rawCount, followNum, follow.size(),
            skipped > 0 ? "，跳过无效 " + skipped + " 条" : "");
}
