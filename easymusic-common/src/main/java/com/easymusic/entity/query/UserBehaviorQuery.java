package com.easymusic.entity.query;

/**
 * 用户行为记录参数
 */
public class UserBehaviorQuery extends BaseParam {

    private Integer id;

    private String userId;

    private String userIdFuzzy;

    private String musicId;

    private String musicIdFuzzy;

    private Integer actionType;

    private String createTimeStart;

    private String createTimeEnd;

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getId() {
        return this.id;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUserId() {
        return this.userId;
    }

    public void setUserIdFuzzy(String userIdFuzzy) {
        this.userIdFuzzy = userIdFuzzy;
    }

    public String getUserIdFuzzy() {
        return this.userIdFuzzy;
    }

    public void setMusicId(String musicId) {
        this.musicId = musicId;
    }

    public String getMusicId() {
        return this.musicId;
    }

    public void setMusicIdFuzzy(String musicIdFuzzy) {
        this.musicIdFuzzy = musicIdFuzzy;
    }

    public String getMusicIdFuzzy() {
        return this.musicIdFuzzy;
    }

    public void setActionType(Integer actionType) {
        this.actionType = actionType;
    }

    public Integer getActionType() {
        return this.actionType;
    }

    public void setCreateTimeStart(String createTimeStart) {
        this.createTimeStart = createTimeStart;
    }

    public String getCreateTimeStart() {
        return this.createTimeStart;
    }

    public void setCreateTimeEnd(String createTimeEnd) {
        this.createTimeEnd = createTimeEnd;
    }

    public String getCreateTimeEnd() {
        return this.createTimeEnd;
    }
}
