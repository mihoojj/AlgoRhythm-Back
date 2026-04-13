package com.easymusic.service.impl;

import com.easymusic.entity.enums.PageSize;
import com.easymusic.entity.po.MusicKnowledge;
import com.easymusic.entity.query.MusicKnowledgeQuery;
import com.easymusic.entity.query.SimplePage;
import com.easymusic.entity.vo.PaginationResultVO;
import com.easymusic.mappers.MusicKnowledgeMapper;
import com.easymusic.service.EmbeddingService;
import com.easymusic.service.MusicKnowledgeService;
import com.easymusic.utils.StringTools;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

/**
 * 音乐知识库 业务接口实现
 */
@Slf4j
@Service("musicKnowledgeService")
public class MusicKnowledgeServiceImpl implements MusicKnowledgeService {

    @Resource
    private MusicKnowledgeMapper<MusicKnowledge, MusicKnowledgeQuery> musicKnowledgeMapper;

    @Resource
    private EmbeddingService embeddingService;

    @Override
    public List<MusicKnowledge> findListByParam(MusicKnowledgeQuery param) {
        return this.musicKnowledgeMapper.selectList(param);
    }

    @Override
    public Integer findCountByParam(MusicKnowledgeQuery param) {
        return this.musicKnowledgeMapper.selectCount(param);
    }

    @Override
    public PaginationResultVO<MusicKnowledge> findListByPage(MusicKnowledgeQuery param) {
        int count = this.findCountByParam(param);
        int pageSize = param.getPageSize() == null ? PageSize.SIZE15.getSize() : param.getPageSize();

        SimplePage page = new SimplePage(param.getPageNo(), count, pageSize);
        param.setSimplePage(page);
        List<MusicKnowledge> list = this.findListByParam(param);
        PaginationResultVO<MusicKnowledge> result = new PaginationResultVO(count, page.getPageSize(), page.getPageNo(), page.getPageTotal(), list);
        return result;
    }

    @Override
    public Integer add(MusicKnowledge bean) {
        return this.musicKnowledgeMapper.insert(bean);
    }

    @Override
    public Integer addBatch(List<MusicKnowledge> listBean) {
        if (listBean == null || listBean.isEmpty()) {
            return 0;
        }
        return this.musicKnowledgeMapper.insertBatch(listBean);
    }

    @Override
    public Integer addOrUpdateBatch(List<MusicKnowledge> listBean) {
        if (listBean == null || listBean.isEmpty()) {
            return 0;
        }
        return this.musicKnowledgeMapper.insertOrUpdateBatch(listBean);
    }

    @Override
    public Integer updateByParam(MusicKnowledge bean, MusicKnowledgeQuery param) {
        StringTools.checkParam(param);
        return this.musicKnowledgeMapper.updateByParam(bean, param);
    }

    @Override
    public Integer deleteByParam(MusicKnowledgeQuery param) {
        StringTools.checkParam(param);
        return this.musicKnowledgeMapper.deleteByParam(param);
    }

    @Override
    public MusicKnowledge getMusicKnowledgeById(Integer id) {
        return this.musicKnowledgeMapper.selectById(id);
    }

    @Override
    public Integer updateMusicKnowledgeById(MusicKnowledge bean, Integer id) {
        return this.musicKnowledgeMapper.updateById(bean, id);
    }

    @Override
    public Integer deleteMusicKnowledgeById(Integer id) {
        return this.musicKnowledgeMapper.deleteById(id);
    }

    @Override
    public void addWithEmbedding(MusicKnowledge bean) {
        // 生成embedding向量
        String text = bean.getTitle() + " " + bean.getContent();
        try {
            float[] embedding = embeddingService.getEmbedding(text);
            bean.setEmbedding(embeddingService.embeddingToJson(embedding));
        } catch (Exception e) {
            log.warn("生成embedding失败，将在后续重试: {}", e.getMessage());
        }
        bean.setCreateTime(new Date());
        bean.setUpdateTime(new Date());
        this.musicKnowledgeMapper.insert(bean);
    }

    @Override
    public void updateWithEmbedding(MusicKnowledge bean, Integer id) {
        // 重新生成embedding向量
        String text = bean.getTitle() + " " + bean.getContent();
        try {
            float[] embedding = embeddingService.getEmbedding(text);
            bean.setEmbedding(embeddingService.embeddingToJson(embedding));
        } catch (Exception e) {
            log.warn("更新embedding失败: {}", e.getMessage());
        }
        bean.setUpdateTime(new Date());
        this.musicKnowledgeMapper.updateById(bean, id);
    }

    @Override
    public List<MusicKnowledge> getAllWithEmbedding() {
        return this.musicKnowledgeMapper.selectAllWithEmbedding();
    }
}
