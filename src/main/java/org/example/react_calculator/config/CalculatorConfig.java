package org.example.react_calculator.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.react_calculator.entity.Config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

import java.io.IOException;

@Configuration
public class CalculatorConfig {

    @Value("classpath:config_func.json")
    private Resource configResource;

    @Bean
    public Config config() throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        return mapper.readValue(configResource.getInputStream(), Config.class);
    }
}
