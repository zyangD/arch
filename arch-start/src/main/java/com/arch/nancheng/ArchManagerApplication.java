package com.arch.nancheng;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.arch.nancheng.dao")
@EnableScheduling
public class ArchManagerApplication {

	public static void main(String[] args) {
		SpringApplication.run(ArchManagerApplication.class, args);
	}

}
