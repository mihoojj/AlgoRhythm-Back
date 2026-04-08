package com.easymusic.llm;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.easymusic.entity.config.LLMConfig;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 通义千问 LLM 提供商实现
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "llm.qwen.enabled", havingValue = "true", matchIfMissing = true)
public class QwenProvider implements LLMProvider {

    private static final String API_URL = "https://dashscope.aliyuncs.com/api/v1/services/aigc/text-generation/generation";

    private final LLMConfig llmConfig;
    private final OkHttpClient httpClient;

    public QwenProvider(LLMConfig llmConfig) {
        this.llmConfig = llmConfig;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();

        log.info("QwenProvider initialized with model: {}", llmConfig.getQwen().getModel());
    }

    @Override
    public String getName() {
        return "qwen";
    }

    @Override
    public Flux<String> chatStream(String sessionId, List<ChatMessage> history, String userMessage, String systemPrompt) {
        return Flux.create(emitter -> {
            try {
                // 构建请求体
                JSONObject requestBody = buildRequestBody(history, userMessage, systemPrompt);
                log.info("Qwen API request body: {}", requestBody.toJSONString());

                Request request = new Request.Builder()
                        .url(API_URL)
                        .addHeader("Authorization", "Bearer " + llmConfig.getQwen().getApiKey())
                        .addHeader("Content-Type", "application/json")
                        .addHeader("X-DashScope-SSE", "enable")
                        .post(RequestBody.create(requestBody.toJSONString(), MediaType.parse("application/json")))
                        .build();

                Call call = httpClient.newCall(request);

                try (Response response = call.execute()) {
                    if (!response.isSuccessful()) {
                        String errorBody = response.body() != null ? response.body().string() : "Unknown error";
                        log.error("Qwen API error: {} - {}", response.code(), errorBody);
                        emitter.error(new RuntimeException("Qwen API error: " + response.code() + " - " + errorBody));
                        return;
                    }

                    if (response.body() == null) {
                        emitter.error(new RuntimeException("Empty response body"));
                        return;
                    }

                    // 解析 SSE 流
                    BufferedReader reader = new BufferedReader(
                            new InputStreamReader(response.body().byteStream(), StandardCharsets.UTF_8));
                    String line;
                    StringBuilder fullContent = new StringBuilder();
                    boolean hasContent = false;

                    while ((line = reader.readLine()) != null) {
                        // 跳过空行
                        if (line.trim().isEmpty()) {
                            continue;
                        }

                        log.info("SSE line: {}", line);

                        // 通义千问 SSE 格式: {JSON} 或直接 {JSON}
                        String jsonStr = null;
                        if (line.startsWith("data:")) {
                            jsonStr = line.substring(5).trim();
                        } else if (line.startsWith("{")) {
                            // 直接是 JSON 格式
                            jsonStr = line;
                        }

                        if (jsonStr != null && !jsonStr.isEmpty() && !jsonStr.equals("[DONE]")) {
                            try {
                                JSONObject json = JSON.parseObject(jsonStr);
                                JSONObject output = json.getJSONObject("output");

                                if (output != null) {
                                    String text = output.getString("text");
                                    if (text != null && !text.isEmpty()) {
                                        // incremental_output=true 时，text 就是增量内容
                                        fullContent.append(text);
                                        emitter.next(text);
                                        hasContent = true;
                                    }

                                    // 检查是否完成
                                    String finishReason = output.getString("finish_reason");
                                    if ("stop".equals(finishReason)) {
                                        log.info("Qwen API finished, full content length: {}", fullContent.length());
                                        // 发送完整响应用于解析结构化数据
                                        emitter.next("[META]" + fullContent.toString() + "[/META]");
                                    }
                                }

                                // 检查错误
                                String code = json.getString("code");
                                if (code != null && !"Success".equals(code) && !"null".equals(code)) {
                                    String message = json.getString("message");
                                    log.error("Qwen API returned error: {} - {}", code, message);
                                    emitter.error(new RuntimeException("Qwen API error: " + code + " - " + message));
                                    return;
                                }

                            } catch (Exception e) {
                                log.warn("Failed to parse SSE data: {}, error: {}", jsonStr, e.getMessage());
                            }
                        }
                    }

                    // 如果有内容但没有收到 finish_reason，也发送 META
                    if (hasContent && fullContent.length() > 0) {
                        emitter.next("[META]" + fullContent.toString() + "[/META]");
                    }

                    emitter.complete();
                }
            } catch (IOException e) {
                log.error("Qwen API call failed", e);
                emitter.error(e);
            }
        });
    }

    private JSONObject buildRequestBody(List<ChatMessage> history, String userMessage, String systemPrompt) {
        JSONObject body = new JSONObject();
        body.put("model", llmConfig.getQwen().getModel());

        JSONObject input = new JSONObject();
        JSONArray messages = new JSONArray();

        // 添加系统提示
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            JSONObject systemMsg = new JSONObject();
            systemMsg.put("role", "system");
            systemMsg.put("content", systemPrompt);
            messages.add(systemMsg);
        }

        // 添加历史消息
        if (history != null) {
            for (ChatMessage msg : history) {
                JSONObject historyMsg = new JSONObject();
                historyMsg.put("role", msg.role());
                historyMsg.put("content", msg.content());
                messages.add(historyMsg);
            }
        }

        // 添加用户消息
        JSONObject userMsg = new JSONObject();
        userMsg.put("role", "user");
        userMsg.put("content", userMessage);
        messages.add(userMsg);

        input.put("messages", messages);
        body.put("input", input);

        // 参数配置
        JSONObject parameters = new JSONObject();
        parameters.put("incremental_output", true);
        parameters.put("temperature", 0.7);
        parameters.put("max_tokens", 800);
        body.put("parameters", parameters);

        return body;
    }
}