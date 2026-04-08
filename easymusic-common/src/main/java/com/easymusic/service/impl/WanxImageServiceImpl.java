package com.easymusic.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.easymusic.entity.config.AppConfig;
import com.easymusic.service.WanxImageService;
import com.easymusic.utils.OKHttpUtils;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 通义万相图片生成服务实现
 */
@Service
@Slf4j
public class WanxImageServiceImpl implements WanxImageService {

    private static final String WANX_API_URL = "https://dashscope.aliyuncs.com/api/v1/services/aigc/text2image/image-synthesis";
    private static final String MODEL = "wanx-v1";

    @Resource
    private AppConfig appConfig;

    @Override
    public String generateImage(String prompt) {
        try {
            Map<String, String> header = new HashMap<>();
            header.put("Authorization", "Bearer " + appConfig.getQwenApiKey());
            header.put("Content-Type", "application/json");
            header.put("X-DashScope-Async", "enable");

            JSONObject requestBody = new JSONObject();
            requestBody.put("model", MODEL);

            JSONObject input = new JSONObject();
            input.put("prompt", prompt);
            requestBody.put("input", input);

            JSONObject parameters = new JSONObject();
            parameters.put("size", "1024*1024");
            parameters.put("n", 1);
            requestBody.put("parameters", parameters);

            String response = OKHttpUtils.postRequest4Json(WANX_API_URL, header, requestBody.toJSONString());
            JSONObject responseJson = JSON.parseObject(response);

            String taskId = responseJson.getString("request_id");
            if (taskId == null) {
                log.error("通义万相生成图片失败: {}", response);
                return null;
            }

            // 轮询获取结果
            return pollForResult(taskId, header);
        } catch (Exception e) {
            log.error("通义万相生成图片异常", e);
            return null;
        }
    }

    private String pollForResult(String taskId, Map<String, String> header) {
        String queryUrl = "https://dashscope.aliyuncs.com/api/v1/tasks/" + taskId;
        int maxRetries = 30;
        int retryCount = 0;

        while (retryCount < maxRetries) {
            try {
                Thread.sleep(2000);
                String response = OKHttpUtils.getRequest(queryUrl, header);
                JSONObject responseJson = JSON.parseObject(response);

                String status = responseJson.getString("status");
                if ("SUCCEEDED".equals(status)) {
                    JSONArray results = responseJson.getJSONObject("output").getJSONArray("results");
                    if (results != null && !results.isEmpty()) {
                        return results.getJSONObject(0).getString("url");
                    }
                } else if ("FAILED".equals(status)) {
                    log.error("通义万相生成图片失败: {}", response);
                    return null;
                }

                retryCount++;
            } catch (Exception e) {
                log.error("查询通义万相任务结果异常", e);
                retryCount++;
            }
        }

        log.error("通义万相生成图片超时");
        return null;
    }
}