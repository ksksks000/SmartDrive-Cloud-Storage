package com.wangpan;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan("com.wangpan.mapper")
public class WangpanApplication {

    public static void main(String[] args) {
        SpringApplication.run(WangpanApplication.class, args);
    }
}

