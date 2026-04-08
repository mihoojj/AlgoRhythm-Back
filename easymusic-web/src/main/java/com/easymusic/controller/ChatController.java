package com.easymusic.controller;

import com.easymusic.annotation.GlobalInterceptor;
import com.easymusic.entity.dto.ConfirmRequest;
import com.easymusic.entity.dto.TokenUserInfoDTO;
import com.easymusic.entity.vo.ResponseVO;
import com.easymusic.service.ChatService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 聊天控制器
 */
@RestController
@RequestMapping("/chat")
@Slf4j
public class ChatController extends ABaseController {

    @Resource
    private ChatService chatService;

    private final ExecutorService executor = Executors.newCachedThreadPool();

    /**
     * SSE 流式对话接口
     */
    @GetMapping(value = "/stream", produces = "text/event-stream;charset=UTF-8")
    @GlobalInterceptor
    public SseEmitter chatStream(
            @RequestParam(required = false) String sessionId,
            @RequestParam String message,
            @RequestParam(required = false) String currentParams) {

        TokenUserInfoDTO userInfo = getTokenUserInfo(null);
        String userId = userInfo != null ? userInfo.getUserId() : null;

        Map<String, Object> params = parseParams(currentParams);

        // 创建 SseEmitter，超时 5 分钟
        SseEmitter emitter = new SseEmitter(5 * 60 * 1000L);

        executor.execute(() -> {
            try {
                chatService.processConversation(sessionId, userId, message, params)
                        .doOnNext(chunk -> {
                            try {
                                // 发送 SSE 事件
                                emitter.send(SseEmitter.event()
                                        .data(chunk, MediaType.TEXT_PLAIN));
                            } catch (IOException e) {
                                log.error("SSE send error", e);
                                emitter.completeWithError(e);
                            }
                        })
                        .doOnComplete(() -> {
                            try {
                                emitter.send(SseEmitter.event().name("done").data(""));
                                emitter.complete();
                            } catch (IOException e) {
                                log.error("SSE complete error", e);
                            }
                        })
                        .doOnError(emitter::completeWithError)
                        .subscribe();
            } catch (Exception e) {
                log.error("SSE stream error", e);
                emitter.completeWithError(e);
            }
        });

        emitter.onCompletion(() -> log.debug("SSE completed for session: {}", sessionId));
        emitter.onTimeout(() -> log.warn("SSE timeout for session: {}", sessionId));
        emitter.onError(e -> log.error("SSE error for session: {}", sessionId, e));

        return emitter;
    }

    /**
     * 确认参数并生成音乐
     */
    @PostMapping("/confirm")
    @GlobalInterceptor(checkLogin = true)
    public ResponseVO confirmAndGenerate(@RequestBody ConfirmRequest request) {
        Map<String, Object> result = chatService.confirmAndGenerate(request);
        return getSuccessResponseVO(result);
    }

    /**
     * 解析参数字符串
     */
    private Map<String, Object> parseParams(String paramsStr) {
        Map<String, Object> params = new HashMap<>();
        if (paramsStr == null || paramsStr.isEmpty()) {
            return params;
        }

        try {
            // 简单解析 key=value,key=value 格式
            String[] pairs = paramsStr.split(",");
            for (String pair : pairs) {
                String[] kv = pair.split("=", 2);
                if (kv.length == 2) {
                    params.put(kv[0].trim(), kv[1].trim());
                }
            }
        } catch (Exception e) {
            log.debug("Failed to parse params: {}", paramsStr);
        }

        return params;
    }
}