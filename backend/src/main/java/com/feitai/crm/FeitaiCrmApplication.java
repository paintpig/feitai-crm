package com.feitai.crm;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@MapperScan("com.feitai.crm.mapper")
@SpringBootApplication
public class FeitaiCrmApplication {

    public static void main(String[] args) {
        SpringApplication.run(FeitaiCrmApplication.class, args);
    }
}

