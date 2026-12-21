package com.gradesystem.grade.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@MapperScan("com.gradesystem.grade.mapper")
public class MybatisConfig { }