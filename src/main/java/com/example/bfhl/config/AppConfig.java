package com.example.bfhl.config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
@Component
public class AppConfig {
    @Value("${app.name}")
    public String name;
    @Value("${app.regNo}")
    public String regNo;
    @Value("${app.email}")
    public String email;
    @Value("${app.outputFile:webhook-info.txt}")
    public String outputFile;
}

