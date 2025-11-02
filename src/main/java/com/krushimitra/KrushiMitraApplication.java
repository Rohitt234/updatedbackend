package com.krushimitra;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync; // <-- Import karein

@SpringBootApplication
@EnableAsync // <--- Zaroori: New thread use karne ke liye
public class KrushiMitraApplication {
    public static void main(String[] args) {
        SpringApplication.run(KrushiMitraApplication.class, args);
    }
}