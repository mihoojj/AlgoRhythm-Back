package com.easymusic.llm;

import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

/**
 * LLM 提供商接口
 * 支持流式输出的 LLM 调用
 */
public interface LLMProvider {

    /**
     * 获取提供商名称
     */
    String getName();

    /**
     * 流式对话
     * @param sessionId 会话ID
     * @param history 对话历史
     * @param userMessage 用户消息
     * @param systemPrompt 系统提示词
     * @return 流式响应
     */
    Flux<String> chatStream(String sessionId, List<ChatMessage> history, String userMessage, String systemPrompt);

    /**
     * 是否支持流式输出
     */
    default boolean supportsStreaming() {
        return true;
    }

    /**
     * 聊天消息
     */
    record ChatMessage(String role, String content) {}
}