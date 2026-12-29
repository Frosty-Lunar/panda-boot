package com.panda.config.persistence;

import com.panda.framework.entity.BaseEntity;
import com.panda.common.listener.MybatisInsertListener;
import com.panda.common.listener.MybatisUpdateListener;
import com.mybatisflex.core.FlexGlobalConfig;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

@MapperScan(basePackages = "com.panda", annotationClass = Mapper.class)
@Configuration
public class MyBatisFlexConfiguration {
    public MyBatisFlexConfiguration() {
        MybatisInsertListener mybatisInsertListener = new MybatisInsertListener();
        MybatisUpdateListener mybatisUpdateListener = new MybatisUpdateListener();
        FlexGlobalConfig config = FlexGlobalConfig.getDefaultConfig();
        //设置BaseEntity类启用
        config.registerInsertListener(mybatisInsertListener, BaseEntity.class);
        config.registerUpdateListener(mybatisUpdateListener, BaseEntity.class);
    }
}
