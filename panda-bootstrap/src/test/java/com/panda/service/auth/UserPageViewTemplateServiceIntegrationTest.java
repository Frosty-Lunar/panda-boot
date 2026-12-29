package com.panda.service.auth;

import com.panda.system.domain.vo.view.UserPageViewColumn;
import com.panda.system.domain.vo.view.UserPageViewTemplate;
import com.panda.system.application.service.auth.UserPageViewTemplateService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 列格式配置必须真的进出数据库：JSON 列写入后再读出来要完全一致，
 * 否则前端设置的前后缀、千分位在刷新后会悄悄回到默认值。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "db-scheduler.enabled=false"
})
class UserPageViewTemplateServiceIntegrationTest {

    /** 视图模板对 user_id 有外键，只能用真实账号；页面键用独立值避免覆盖真实视图。 */
    private static final long TEST_USER_ID = 318_459_782_457_774_080L;
    private static final String PAGE_KEY = "test-format-roundtrip";

    @Autowired
    private UserPageViewTemplateService service;

    @Test
    void keepsColumnFormatOptionsAcrossRoundTrip() {
        UserPageViewColumn column = new UserPageViewColumn(
                true, "金额", "number", null, 180, 2,
                null, "comma", 100.0, "right", "¥", "元");
        try {
            service.save(TEST_USER_ID, PAGE_KEY, new UserPageViewTemplate(
                    1, "basic", Map.of("username", true),
                    Map.of("amount", column), List.of("amount")));

            UserPageViewColumn stored = service.get(TEST_USER_ID, PAGE_KEY)
                    .columns().get("amount");

            assertEquals(2, stored.decimals());
            assertEquals("comma", stored.numberGrouping());
            assertEquals(100.0, stored.numberScale());
            assertEquals("right", stored.align());
            assertEquals("¥", stored.prefix());
            assertEquals("元", stored.suffix());
        } finally {
            service.reset(TEST_USER_ID, PAGE_KEY, "all");
        }
        assertNull(service.get(TEST_USER_ID, PAGE_KEY).columns().get("amount"));
    }
}
