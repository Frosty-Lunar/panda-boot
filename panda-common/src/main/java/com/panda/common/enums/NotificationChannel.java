package com.panda.common.enums;

import cn.hutool.core.util.StrUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 通知展示渠道
 * <p>
 * 一条通知可同时占据多个投递面（如「公告栏 + 置顶」），故存储为逗号分隔的渠道码集合，
 * 与同表 remind_channels 的约定保持一致。
 *
 * @author panda
 */
@Getter
@AllArgsConstructor
public enum NotificationChannel {

    /** 公告栏：通知中心的默认列表面，恒应包含 */
    BOARD("BOARD", "公告栏"),
    /** 登录弹窗：登录后强制弹出，可要求回执 */
    POPUP("POPUP", "登录弹窗"),
    /** 顶部横幅：布局顶部的常驻提示条 */
    BANNER("BANNER", "顶部横幅"),
    /** 置顶：在公告栏顶部单独成区 */
    PINNED("PINNED", "置顶");

    private final String code;
    private final String name;

    public static NotificationChannel of(String code) {
        if (StrUtil.isBlank(code)) {
            return null;
        }
        return Arrays.stream(values())
                .filter(item -> item.code.equalsIgnoreCase(code.trim()))
                .findFirst()
                .orElse(null);
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /**
     * 将渠道码集合归一化为稳定顺序（按枚举声明顺序）的逗号分隔字符串。
     * <p>
     * 公告栏是通知中心的基础列表面，任何通知都应至少出现在公告栏，
     * 因此结果恒包含 BOARD（即使调用方传入空集合或只选了其它投递面）。
     */
    public static String join(Collection<String> codes) {
        Set<NotificationChannel> selected = EnumSet.of(BOARD);
        if (codes != null) {
            for (String code : codes) {
                NotificationChannel channel = of(code);
                if (channel != null) {
                    selected.add(channel);
                }
            }
        }
        return selected.stream().map(NotificationChannel::getCode).collect(Collectors.joining(","));
    }

    /**
     * 拆分存储字符串为渠道码集合；非法与空值被忽略，结果按枚举顺序稳定并恒包含 BOARD。
     */
    public static Set<NotificationChannel> split(String stored) {
        Set<NotificationChannel> channels = EnumSet.of(BOARD);
        if (StrUtil.isNotBlank(stored)) {
            for (String code : StrUtil.split(stored, ',')) {
                NotificationChannel channel = of(code);
                if (channel != null) {
                    channels.add(channel);
                }
            }
        }
        return channels;
    }
}
