package com.easymusic.service;

/**
 * 通义万相图片生成服务接口
 */
public interface WanxImageService {

    /**
     * 根据提示词生成图片
     * @param prompt 提示词
     * @return 生成的图片URL
     */
    String generateImage(String prompt);
}