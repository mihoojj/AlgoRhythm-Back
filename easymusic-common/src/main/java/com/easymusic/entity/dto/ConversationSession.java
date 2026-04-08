package com.easymusic.entity.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 对话会话状态
 */
@Data
public class ConversationSession implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 当前阶段: greeting, collecting, confirming, generating, completed
     */
    private String phase = "greeting";

    /**
     * 收集的参数
     */
    private Map<String, Object> params = new HashMap<>();

    /**
     * 对话历史 (简单字符串列表，避免序列化问题)
     */
    private List<String> messageHistory = new ArrayList<>();

    /**
     * 对话轮次
     */
    private int turnCount = 0;

    /**
     * 创建时间
     */
    private String createdAt;

    /**
     * 更新时间
     */
    private String updatedAt;

    // ============ 便捷方法 ============

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public void addMessage(String role, String content) {
        messageHistory.add(role + ":" + content);
        this.updatedAt = LocalDateTime.now().format(TIME_FORMATTER);
    }

    public void incrementTurnCount() {
        this.turnCount++;
    }

    public void updateParams(Map<String, Object> newParams) {
        if (newParams != null) {
            this.params.putAll(newParams);
        }
        this.updatedAt = LocalDateTime.now().format(TIME_FORMATTER);
    }

    /**
     * 计算参数完整性 (0-100)
     */
    public int calculateCompleteness() {
        int score = 0;
        if (params.containsKey("style")) score += 25;
        if (params.containsKey("mood")) score += 25;
        if (params.containsKey("lyrics")) score += 20;
        if (params.containsKey("tempo")) score += 15;
        if (params.containsKey("voiceType")) score += 10;
        if (params.containsKey("instruments")) score += 5;
        return score;
    }

    /**
     * 是否可以生成音乐
     */
    public boolean canGenerate() {
        return calculateCompleteness() >= 50 || (params.containsKey("style") && params.containsKey("mood"));
    }
}