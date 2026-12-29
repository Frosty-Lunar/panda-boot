package com.panda.common.listener;

import com.panda.framework.entity.BaseEntity;
import com.panda.common.holder.GlobalUserHolder;
import com.mybatisflex.annotation.InsertListener;

import java.time.LocalDateTime;

public class MybatisInsertListener implements InsertListener {
    @Override
    public void onInsert(Object o) {
        if (o instanceof BaseEntity entity) {
            LocalDateTime now = LocalDateTime.now();
            if (entity.getCreateTime() == null) {
                entity.setCreateTime(now);
            }
            if (entity.getUpdateTime() == null) {
                entity.setUpdateTime(now);
            }

            Long userId = GlobalUserHolder.getLoginIdOrDefault(-1L);
            if (entity.getCreator() == null) {
                entity.setCreator(userId);
            }
            if (entity.getUpdater() == null) {
                entity.setUpdater(userId);
            }
        }
    }
}
