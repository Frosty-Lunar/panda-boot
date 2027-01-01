package com.panda.log.store.mysql;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;

/** Scans only the log-store Mapper packages outside the application-wide com.panda.mapper scan. */
@MapperScan(basePackages = "com.panda.log.store.mysql", annotationClass = Mapper.class)
public class MysqlLogMapperConfiguration {
}
