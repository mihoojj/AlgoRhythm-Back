package com.easymusic.service;

import com.easymusic.entity.dto.ConfirmRequest;
import com.easymusic.entity.dto.ConversationSession;
import com.easymusic.entity.dto.MusicSettingDTO;
import com.easymusic.entity.po.MusicCreation;
import com.easymusic.llm.LLMProvider;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 聊天服务
 */
@Slf4j
@Service
public class ChatService {

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private LLMProvider llmProvider;

    @Resource
    private MusicCreationService musicCreationService;

    @Resource
    private RagService ragService;

    @Value("${chat.session-timeout:2h}")
    private Duration sessionTimeout;

    @Value("${chat.completeness-threshold:60}")
    private int completenessThreshold;

    private static final String SESSION_KEY_PREFIX = "chat:session:";
    private static final String SYSTEM_PROMPT = """
        你是一位专业的音乐创作助手，负责引导用户完成音乐创作需求的收集。

        ## 你的任务
        通过自然对话收集以下信息（按重要性排序）：
        1. 音乐风格/曲风 (如: 流行、摇滚、电子、民谣、R&B、爵士、说唱等)
        2. 情绪氛围 (如: 忧郁、欢快、浪漫、激昂、治愈、伤感、温暖等)
        3. 歌词主题 (用户想表达的主题，如: 青春回忆、校园时光、爱情故事等)
        4. 节奏快慢 (慢板/中速/快板)
        5. 人声要求 (男声/女声/纯音乐)

        ## 对话规则
        - 每次回复不超过 2-3 句话，保持对话流畅
        - 根据用户的回答自然过渡到下一个问题，不要像问卷调查
        - 如果用户一次回答包含了多个信息，智能识别并记住
        - 当收集到足够信息后（至少有风格和情绪），自然地总结并询问是否确认
        - 【重要】当用户说"直接生成"、"开始创作"、"可以了"、"就这样"、"生成吧"、"开始吧"、"确认"等表示想要开始生成的关键词时，立即进入确认阶段，不要再问问题！
        - 【重要】当用户说"修改"、"改一下"、"不对"、"换个"等表示想要修改需求时，应该回到收集阶段(phase: collecting)，继续询问用户想修改什么，不要重复之前的确认消息！

        ## 输出格式【必须遵守】
        【非常重要】每次回复都必须在最后包含 JSON 参数块，格式如下：
        ```json
        {"params":{"style":"流行","mood":"怀旧","topic":"青春回忆"},"phase":"collecting","askNext":"tempo"}
        ```

        参数说明：
        - style: 音乐风格
        - mood: 情绪氛围
        - topic: 歌词主题（用户最初表达的核心主题，一旦设置就不要修改，除非用户明确说要换主题）
        - tempo: 节奏快慢
        - voiceType: 人声类型 (male/female/instrumental)

        phase 取值：
        - collecting: 继续收集（用户要修改需求时也使用这个值）
        - confirming: 收集完成，等待用户确认（当用户说开始生成或信息足够时使用）

        askNext 取值：style, mood, topic, tempo, voiceType, confirm, null

        ## 示例对话
        用户: 我想写一首关于青春回忆的歌
        助手: 青春回忆是个很棒的主题！你希望这首歌是怀旧感伤的，还是充满活力的呢？
        ```json
        {"params":{"topic":"青春回忆"},"phase":"collecting","askNext":"mood"}
        ```

        用户: 怀旧感伤的风格
        助手: 好的，我记下了怀旧感伤的风格。这首歌的节奏会是慢板、中速还是快板呢？
        ```json
        {"params":{"topic":"青春回忆","style":"怀旧感伤","mood":"怀旧感伤"},"phase":"collecting","askNext":"tempo"}
        ```

        用户: 慢板，男声，直接帮我生成
        助手: 好的！我来为你创作一首怀旧感伤风格的关于青春回忆的歌曲。
        ```json
        {"params":{"topic":"青春回忆","style":"怀旧感伤","mood":"怀旧感伤","tempo":"慢板","voiceType":"male"},"phase":"confirming","askNext":"confirm"}
        ```

        用户: 我想改成欢快的风格
        助手: 没问题！我来帮你改成欢快的风格。你希望节奏是怎样的呢？
        ```json
        {"params":{"topic":"青春回忆","style":"欢快","mood":"欢快","tempo":"慢板","voiceType":"male"},"phase":"collecting","askNext":"tempo"}
        ```
        """;

    /**
     * 处理对话流
     */
    public Flux<String> processConversation(String sessionId, String userId, String userMessage, Map<String, Object> currentParams) {
        // 获取或创建会话
        ConversationSession session = getOrCreateSession(sessionId, userId, currentParams);

        // 添加用户消息
        session.addMessage("user", userMessage);
        session.incrementTurnCount();

        // 构建历史 (从简单字符串列表转换)
        List<LLMProvider.ChatMessage> history = new ArrayList<>();
        for (String msg : session.getMessageHistory()) {
            int idx = msg.indexOf(':');
            if (idx > 0) {
                String role = msg.substring(0, idx);
                String content = msg.substring(idx + 1);
                history.add(new LLMProvider.ChatMessage(role, content));
            }
        }

        // RAG 检索增强：根据用户输入检索相关音乐知识
        String enhancedSystemPrompt = SYSTEM_PROMPT;
        try {
            String ragContext = ragService.retrieveContext(userMessage);
            if (ragContext != null && !ragContext.isEmpty()) {
                enhancedSystemPrompt = SYSTEM_PROMPT + "\n\n## 参考音乐知识\n以下是与用户需求相关的专业音乐知识，请在回答中适当参考：\n" + ragContext;
                log.info("RAG 检索增强已注入，上下文长度: {}", ragContext.length());
            }
        } catch (Exception e) {
            log.warn("RAG 检索失败，使用原始 Prompt", e);
        }

        // 调用 LLM
        AtomicReference<StringBuilder> fullResponse = new AtomicReference<>(new StringBuilder());
        AtomicReference<StringBuilder> jsonBuffer = new AtomicReference<>(new StringBuilder());
        AtomicBoolean inJsonBlock = new AtomicBoolean(false);
        AtomicBoolean jsonComplete = new AtomicBoolean(false);

        final String finalSystemPrompt = enhancedSystemPrompt;
        return llmProvider.chatStream(sessionId, history, userMessage, finalSystemPrompt)
                .map(chunk -> {
                    // 检查是否是元数据
                    if (chunk.startsWith("[META]") && chunk.endsWith("[/META]")) {
                        // 解析元数据
                        String meta = chunk.substring(6, chunk.length() - 7);
                        fullResponse.set(new StringBuilder(meta));
                        return ""; // 不输出元数据
                    }
                    fullResponse.get().append(chunk);

                    // 检测 JSON 块开始
                    if (chunk.contains("```json")) {
                        inJsonBlock.set(true);
                        jsonBuffer.set(new StringBuilder());
                    }

                    // 如果在 JSON 块中，累积但不输出
                    if (inJsonBlock.get()) {
                        jsonBuffer.get().append(chunk);
                        // 检测 JSON 块结束
                        if (chunk.contains("```") && jsonBuffer.get().toString().indexOf("```json") < jsonBuffer.get().toString().lastIndexOf("```")) {
                            jsonComplete.set(true);
                        }
                        return ""; // 不输出 JSON 块内容
                    }

                    return chunk;
                })
                .concatWith(Flux.defer(() -> {
                    // 解析完整响应，提取参数
                    String response = fullResponse.get().toString();
                    Map<String, Object> parsedParams = parseParams(response);
                    String phase = parsePhase(response);
                    String askNext = parseAskNext(response);

                    // 更新会话
                    String replyContent = extractReply(response);
                    session.addMessage("assistant", replyContent);
                    session.updateParams(parsedParams);
                    session.setPhase(phase);
                    saveSession(session);

                    // 返回参数信息（用特殊格式，前端可以识别）
                    Map<String, Object> metaInfo = new HashMap<>();
                    metaInfo.put("sessionId", session.getSessionId());  // 返回 sessionId，前端需要保存并在后续请求中传递
                    metaInfo.put("params", parsedParams);
                    metaInfo.put("phase", phase);
                    metaInfo.put("askNext", askNext);
                    // 返回 JSON 格式的元信息，前端可以解析
                    return Flux.just("\n__META__:" + toJsonString(metaInfo) + ":__END_META__");
                }));
    }

    /**
     * 确认并生成音乐
     */
    public Map<String, Object> confirmAndGenerate(ConfirmRequest request) {
        ConversationSession session = getSession(request.getSessionId());
        if (session == null) {
            throw new RuntimeException("会话不存在或已过期");
        }

        // 合并参数
        if (request.getParams() != null) {
            session.updateParams(request.getParams());
        }

        Map<String, Object> collectedParams = session.getParams();

        // 构建 prompt
        StringBuilder prompt = new StringBuilder();
        // 优先使用 topic，兼容旧的 lyrics
        if (collectedParams.containsKey("topic")) {
            prompt.append(collectedParams.get("topic"));
        } else if (collectedParams.containsKey("lyrics")) {
            prompt.append(collectedParams.get("lyrics"));
        }
        if (collectedParams.containsKey("style")) {
            prompt.append("，").append(collectedParams.get("style")).append("风格");
        }
        if (collectedParams.containsKey("mood")) {
            prompt.append("，").append(collectedParams.get("mood")).append("氛围");
        }
        if (prompt.length() == 0) {
            prompt.append("一首好听的音乐");
        }

        // RAG 增强：检索相关编曲知识注入 prompt
        try {
            String ragContext = ragService.retrieveContext(prompt.toString(), 2);
            if (ragContext != null && !ragContext.isEmpty()) {
                prompt.append("。参考编曲建议：").append(ragContext);
                log.info("创作 Prompt 已通过 RAG 增强");
            }
        } catch (Exception e) {
            log.warn("创作 RAG 增强失败，使用原始 prompt", e);
        }

        // 构建 MusicCreation 对象
        MusicCreation musicCreation = new MusicCreation();
        musicCreation.setUserId(session.getUserId());
        musicCreation.setPrompt(prompt.toString());
        musicCreation.setLyrics("");
        musicCreation.setMusicType(request.isPureMusic() ? 1 : 0);
        musicCreation.setModel("default");
        musicCreation.setModeType(0); // 简单模式

        // 构建 MusicSettingDTO
        MusicSettingDTO settingDTO = new MusicSettingDTO();
        if (collectedParams.containsKey("style")) {
            settingDTO.setMusicGener((String) collectedParams.get("style"));
        }
        if (collectedParams.containsKey("mood")) {
            settingDTO.setMusicEmotion((String) collectedParams.get("mood"));
        }
        if (collectedParams.containsKey("voiceType")) {
            String voiceType = (String) collectedParams.get("voiceType");
            if ("male".equals(voiceType)) {
                settingDTO.setMusicSex("男声");
            } else if ("female".equals(voiceType)) {
                settingDTO.setMusicSex("女声");
            } else {
                settingDTO.setMusicSex("unknown");
            }
        } else {
            settingDTO.setMusicSex("unknown");
        }

        // 调用天谱乐 API 生成音乐
        List<String> musicIds;
        try {
            musicIds = musicCreationService.createMusic(musicCreation, settingDTO);
        } catch (Exception e) {
            log.error("音乐生成失败", e);
            Map<String, Object> errorResult = new HashMap<>();
            errorResult.put("message", "音乐生成失败：" + e.getMessage());
            return errorResult;
        }

        // 返回结果
        Map<String, Object> result = new HashMap<>();
        if (musicIds != null && !musicIds.isEmpty()) {
            result.put("musicId", musicIds.get(0));
            result.put("status", "creating");
        } else {
            result.put("message", "音乐生成失败，请重试");
        }

        return result;
    }

    // ============ 私有方法 ============

    private ConversationSession getOrCreateSession(String sessionId, String userId, Map<String, Object> currentParams) {
        if (sessionId == null || sessionId.isEmpty()) {
            sessionId = UUID.randomUUID().toString().replace("-", "");
        }

        String key = SESSION_KEY_PREFIX + sessionId;
        ConversationSession session = (ConversationSession) redisTemplate.opsForValue().get(key);

        if (session == null) {
            session = new ConversationSession();
            session.setSessionId(sessionId);
            session.setUserId(userId);
            session.setPhase("collecting");
            String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            session.setCreatedAt(now);
            session.setUpdatedAt(now);
            if (currentParams != null) {
                session.setParams(new HashMap<>(currentParams));
            }
        }

        return session;
    }

    private ConversationSession getSession(String sessionId) {
        if (sessionId == null) return null;
        String key = SESSION_KEY_PREFIX + sessionId;
        return (ConversationSession) redisTemplate.opsForValue().get(key);
    }

    private void saveSession(ConversationSession session) {
        String key = SESSION_KEY_PREFIX + session.getSessionId();
        redisTemplate.opsForValue().set(key, session, sessionTimeout);
    }

    private Map<String, Object> parseParams(String response) {
        Map<String, Object> params = new HashMap<>();
        try {
            // 直接在整个响应中提取参数（支持嵌套 JSON）
            extractParam(response, "style", params);
            extractParam(response, "mood", params);
            extractParam(response, "topic", params);
            extractParam(response, "lyrics", params);
            extractParam(response, "tempo", params);
            extractParam(response, "voiceType", params);
        } catch (Exception e) {
            log.debug("Failed to parse params from response", e);
        }
        return params;
    }

    private void extractParam(String json, String key, Map<String, Object> params) {
        Pattern pattern = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(json);
        if (matcher.find()) {
            params.put(key, matcher.group(1));
        }
    }

    private String parsePhase(String response) {
        Pattern pattern = Pattern.compile("\"phase\"\\s*:\\s*\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(response);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return "collecting";
    }

    private String parseAskNext(String response) {
        Pattern pattern = Pattern.compile("\"askNext\"\\s*:\\s*\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(response);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    private String extractReply(String response) {
        // 移除 JSON 块，只保留对话内容
        // 使用更健壮的正则，匹配 ```json ... ``` 整个块
        return response.replaceAll("```json\\s*[\\s\\S]*?```", "").trim();
    }

    private String toJsonString(Map<String, Object> map) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (!first) sb.append(",");
            if (entry.getValue() instanceof Map) {
                sb.append("\"").append(entry.getKey()).append("\":").append(toJsonString((Map<String, Object>) entry.getValue()));
            } else if (entry.getValue() instanceof String) {
                sb.append("\"").append(entry.getKey()).append("\":\"").append(entry.getValue()).append("\"");
            } else {
                sb.append("\"").append(entry.getKey()).append("\":\"").append(entry.getValue()).append("\"");
            }
            first = false;
        }
        sb.append("}");
        return sb.toString();
    }
}