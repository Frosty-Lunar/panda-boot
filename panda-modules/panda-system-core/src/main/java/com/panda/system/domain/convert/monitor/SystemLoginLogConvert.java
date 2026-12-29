package com.panda.system.domain.convert.monitor;

import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.panda.common.constant.DictTypeConstants;
import com.panda.system.application.service.DictLookupService;

/**
 * 系统登录日志转换工具类
 * 包含登录日志相关的业务转换方法
 *
 * @author panda
 */
public final class SystemLoginLogConvert {

    private SystemLoginLogConvert() {
    }

    /**
     * 格式化时长（秒转为可读格式）
     *
     * @param duration 时长（秒）
     * @return 格式化后的时长字符串
     */
    public static String formatDuration(Long duration) {
        if (duration == null || duration == 0) {
            return "0秒";
        }

        long hours = duration / 3600;
        long minutes = (duration % 3600) / 60;
        long seconds = duration % 60;

        StringBuilder sb = new StringBuilder();
        if (hours > 0) {
            sb.append(hours).append("小时");
        }
        if (minutes > 0) {
            sb.append(minutes).append("分钟");
        }
        if (seconds > 0 || sb.isEmpty()) {
            sb.append(seconds).append("秒");
        }

        return sb.toString();
    }


    /**
     * 转换登录类型
     *
     * @param loginType 登录类型代码
     * @return 登录类型文本
     */
    public static String convertLoginType(Integer loginType) {
        return lookupLabel(DictTypeConstants.LOGIN_TYPE, loginType);
    }

    /**
     * 转换登录状态
     *
     * @param loginStatus 登录状态代码
     * @return 登录状态文本
     */
    public static String convertLoginStatus(Integer loginStatus) {
        return lookupLabel(DictTypeConstants.LOGIN_STATUS, loginStatus);
    }

    private static String lookupLabel(String typeCode, Object value) {
        if (value == null) {
            return "未知";
        }
        String label = SpringUtil.getBean(DictLookupService.class).labelOf(typeCode, value);
        return StrUtil.blankToDefault(label, "未知");
    }
}
