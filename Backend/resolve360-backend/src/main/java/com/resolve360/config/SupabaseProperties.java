package com.resolve360.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.security.supabase")
@Data
public class SupabaseProperties {

    private String url = "";
    private String anonKey = "";
    private String serviceRoleKey = "";
    private String jwksUri = "";
    private String issuer = "";
    private String audience = "authenticated";
    private String jwtSecret = "";
}
