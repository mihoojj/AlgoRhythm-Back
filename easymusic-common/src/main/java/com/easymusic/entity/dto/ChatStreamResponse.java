package com.easymusic.entity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 聊天流式响应 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatStreamResponse {

    /**
     * 响应类型: text, params, phase, done, error
     */
    private String type;

    /**
     * 文本内容
     */
    private String content;

    /**
     * 识别到的参数
     */
    private Map<String, Object> params;

    /**
     * 当前阶段
     */
    private String phase;

    /**
     * 下一个要问的问题
     */
    private String askNext;

    // ============ 静态工厂方法 ============

    public static ChatStreamResponse text(String content) {
        return ChatStreamResponse.builder()
                .type("text")
                .content(content)
                .build();
    }

    public static ChatStreamResponse params(Map<String, Object> params) {
        return ChatStreamResponse.builder()
                .type("params")
                .params(params)
                .build();
    }

    public static ChatStreamResponse phase(String phase, String askNext) {
        return ChatStreamResponse.builder()
                .type("phase")
                .phase(phase)
                .askNext(askNext)
                .build();
    }

    public static ChatStreamResponse done() {
        return ChatStreamResponse.builder()
                .type("done")
                .build();
    }

    public static ChatStreamResponse error(String message) {
        return ChatStreamResponse.builder()
                .type("error")
                .content(message)
                .build();
    }
}