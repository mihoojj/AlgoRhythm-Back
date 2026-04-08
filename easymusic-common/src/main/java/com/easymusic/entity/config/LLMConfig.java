package com.easymusic.entity.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * LLM 配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "llm")
public class LLMConfig {

    /**
     * 默认提供商
     */
    private String defaultProvider = "qwen";

    /**
     * 通义千问配置
     */
    private QwenConfig qwen = new QwenConfig();

    @Data
    public static class QwenConfig {
        /**
         * 是否启用
         */
        private boolean enabled = true;

        /**
         * API Key
         */
        private String apiKey;

        /**
         * 模型名称
         */
        private String model = "qwen-turbo";
    }
}