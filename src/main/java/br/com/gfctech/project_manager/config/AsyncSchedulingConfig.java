package br.com.gfctech.project_manager.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.scheduling.annotation.EnableAsync;

@Configuration
@EnableAsync
@EnableResilientMethods
@EnableConfigurationProperties(WorktrackProperties.class)
public class AsyncSchedulingConfig {
    // @Async roda em virtual threads (spring.threads.virtual.enabled=true)
}
