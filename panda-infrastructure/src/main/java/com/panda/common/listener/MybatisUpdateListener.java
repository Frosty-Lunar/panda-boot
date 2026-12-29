package com.panda.common.listener;

import com.panda.framework.entity.BaseEntity;
import com.panda.common.holder.GlobalUserHolder;
import com.mybatisflex.annotation.UpdateListener;

import java.time.LocalDateTime;

public class MybatisUpdateListener implements UpdateListener {
    @Override
    public void onUpdate(Object o) {
        if (o instanceof BaseEntity entity) {
            entity.setUpdateTime(LocalDateTime.now());
            Long userId = GlobalUserHolder.getLoginIdOrDefault(-1L);
            entity.setUpdater(userId);
        }
    }
}
