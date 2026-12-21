package com.gradesystem.grade;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class GradeSystemApplication {
    public static void main(String[] args) { SpringApplication.run(GradeSystemApplication.class, args); }
}