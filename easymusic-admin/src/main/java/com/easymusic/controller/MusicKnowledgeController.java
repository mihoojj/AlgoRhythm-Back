package com.easymusic.controller;

import com.easymusic.entity.po.MusicKnowledge;
import com.easymusic.entity.query.MusicKnowledgeQuery;
import com.easymusic.entity.vo.ResponseVO;
import com.easymusic.service.MusicKnowledgeService;
import com.easymusic.service.RagService;
import jakarta.annotation.Resource;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 音乐知识库管理 Controller
 */
@RestController
@RequestMapping("/knowledge")
public class MusicKnowledgeController extends ABaseController {

    @Resource
    private MusicKnowledgeService musicKnowledgeService;

    @Resource
    private RagService ragService;

    /**
     * 分页查询知识列表
     */
    @RequestMapping("/loadKnowledgeList")
    public ResponseVO loadKnowledgeList(MusicKnowledgeQuery query) {
        query.setOrderBy("m.create_time desc");
        return getSuccessResponseVO(musicKnowledgeService.findListByPage(query));
    }

    /**
     * 获取知识详情
     */
    @RequestMapping("/getKnowledge")
    public ResponseVO getKnowledge(@NotNull Integer id) {
        return getSuccessResponseVO(musicKnowledgeService.getMusicKnowledgeById(id));
    }

    /**
     * 新增知识（自动生成embedding向量）
     */
    @RequestMapping("/addKnowledge")
    public ResponseVO addKnowledge(MusicKnowledge knowledge) {
        musicKnowledgeService.addWithEmbedding(knowledge);
        ragService.refreshCache();
        return getSuccessResponseVO(null);
    }

    /**
     * 更新知识（自动重新生成embedding向量）
     */
    @RequestMapping("/updateKnowledge")
    public ResponseVO updateKnowledge(MusicKnowledge knowledge) {
        musicKnowledgeService.updateWithEmbedding(knowledge, knowledge.getId());
        ragService.refreshCache();
        return getSuccessResponseVO(null);
    }

    /**
     * 删除知识
     */
    @RequestMapping("/delKnowledge")
    public ResponseVO delKnowledge(@NotNull Integer id) {
        musicKnowledgeService.deleteMusicKnowledgeById(id);
        ragService.refreshCache();
        return getSuccessResponseVO(null);
    }

    /**
     * 刷新知识库缓存
     */
    @RequestMapping("/refreshCache")
    public ResponseVO refreshCache() {
        ragService.refreshCache();
        return getSuccessResponseVO(null);
    }
}
