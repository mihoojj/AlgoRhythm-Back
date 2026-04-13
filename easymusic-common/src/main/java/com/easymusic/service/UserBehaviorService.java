package com.easymusic.service;

import com.easymusic.entity.po.UserBehavior;
import com.easymusic.entity.query.UserBehaviorQuery;
import com.easymusic.entity.vo.PaginationResultVO;

import java.util.List;
import java.util.Map;

/**
 * 用户行为记录 业务接口
 */
public interface UserBehaviorService {

    /**
     * 根据条件查询列表
     */
    List<UserBehavior> findListByParam(UserBehaviorQuery param);

    /**
     * 根据条件查询列表
     */
    Integer findCountByParam(UserBehaviorQuery param);

    /**
     * 分页查询
     */
    PaginationResultVO<UserBehavior> findListByPage(UserBehaviorQuery param);

    /**
     * 新增
     */
    Integer add(UserBehavior bean);

    /**
     * 批量新增
     */
    Integer addBatch(List<UserBehavior> listBean);

    /**
     * 批量新增或更新
     */
    Integer addOrUpdateBatch(List<UserBehavior> listBean);

    /**
     * 多条件更新
     */
    Integer updateByParam(UserBehavior bean, UserBehaviorQuery param);

    /**
     * 多条件删除
     */
    Integer deleteByParam(UserBehaviorQuery param);

    /**
     * 根据Id获取对象
     */
    UserBehavior getUserBehaviorById(Integer id);

    /**
     * 根据Id更新
     */
    Integer updateUserBehaviorById(UserBehavior bean, Integer id);

    /**
     * 根据Id删除
     */
    Integer deleteUserBehaviorById(Integer id);

    /**
     * 记录用户行为
     */
    void recordBehavior(String userId, String musicId, Integer actionType);

    /**
     * 查询所有行为数据（协同过滤使用）
     */
    List<Map<String, Object>> getAllBehaviors();

    /**
     * 查询指定用户的行为记录
     */
    List<Map<String, Object>> getBehaviorsByUserId(String userId);

    /**
     * 查询行为统计
     */
    List<Map<String, Object>> getBehaviorStats();
}
