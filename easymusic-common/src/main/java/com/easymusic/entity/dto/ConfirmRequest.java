package com.easymusic.entity.dto;

import lombok.Data;

import java.util.Map;

/**
 * 确认生成请求
 */
@Data
public class ConfirmRequest {

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 收集的参数
     */
    private Map<String, Object> params;

    /**
     * 是否纯音乐
     */
    private boolean isPureMusic;
}