package com.easymusic.service.impl;

import com.easymusic.entity.enums.PageSize;
import com.easymusic.entity.po.UserBehavior;
import com.easymusic.entity.query.SimplePage;
import com.easymusic.entity.query.UserBehaviorQuery;
import com.easymusic.entity.vo.PaginationResultVO;
import com.easymusic.mappers.UserBehaviorMapper;
import com.easymusic.service.UserBehaviorService;
import com.easymusic.utils.StringTools;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 用户行为记录 业务接口实现
 */
@Service("userBehaviorService")
public class UserBehaviorServiceImpl implements UserBehaviorService {

    @Resource
    private UserBehaviorMapper<UserBehavior, UserBehaviorQuery> userBehaviorMapper;

    @Override
    public List<UserBehavior> findListByParam(UserBehaviorQuery param) {
        return this.userBehaviorMapper.selectList(param);
    }

    @Override
    public Integer findCountByParam(UserBehaviorQuery param) {
        return this.userBehaviorMapper.selectCount(param);
    }

    @Override
    public PaginationResultVO<UserBehavior> findListByPage(UserBehaviorQuery param) {
        int count = this.findCountByParam(param);
        int pageSize = param.getPageSize() == null ? PageSize.SIZE15.getSize() : param.getPageSize();

        SimplePage page = new SimplePage(param.getPageNo(), count, pageSize);
        param.setSimplePage(page);
        List<UserBehavior> list = this.findListByParam(param);
        PaginationResultVO<UserBehavior> result = new PaginationResultVO(count, page.getPageSize(), page.getPageNo(), page.getPageTotal(), list);
        return result;
    }

    @Override
    public Integer add(UserBehavior bean) {
        return this.userBehaviorMapper.insert(bean);
    }

    @Override
    public Integer addBatch(List<UserBehavior> listBean) {
        if (listBean == null || listBean.isEmpty()) {
            return 0;
        }
        return this.userBehaviorMapper.insertBatch(listBean);
    }

    @Override
    public Integer addOrUpdateBatch(List<UserBehavior> listBean) {
        if (listBean == null || listBean.isEmpty()) {
            return 0;
        }
        return this.userBehaviorMapper.insertOrUpdateBatch(listBean);
    }

    @Override
    public Integer updateByParam(UserBehavior bean, UserBehaviorQuery param) {
        StringTools.checkParam(param);
        return this.userBehaviorMapper.updateByParam(bean, param);
    }

    @Override
    public Integer deleteByParam(UserBehaviorQuery param) {
        StringTools.checkParam(param);
        return this.userBehaviorMapper.deleteByParam(param);
    }

    @Override
    public UserBehavior getUserBehaviorById(Integer id) {
        return this.userBehaviorMapper.selectById(id);
    }

    @Override
    public Integer updateUserBehaviorById(UserBehavior bean, Integer id) {
        return this.userBehaviorMapper.updateById(bean, id);
    }

    @Override
    public Integer deleteUserBehaviorById(Integer id) {
        return this.userBehaviorMapper.deleteById(id);
    }

    @Override
    public void recordBehavior(String userId, String musicId, Integer actionType) {
        UserBehavior behavior = new UserBehavior();
        behavior.setUserId(userId);
        behavior.setMusicId(musicId);
        behavior.setActionType(actionType);
        behavior.setCreateTime(new Date());
        this.userBehaviorMapper.insert(behavior);
    }

    @Override
    public List<Map<String, Object>> getAllBehaviors() {
        return this.userBehaviorMapper.selectAllBehaviors();
    }

    @Override
    public List<Map<String, Object>> getBehaviorsByUserId(String userId) {
        return this.userBehaviorMapper.selectBehaviorsByUserId(userId);
    }

    @Override
    public List<Map<String, Object>> getBehaviorStats() {
        return this.userBehaviorMapper.selectBehaviorStats();
    }
}
