package com.easymusic.entity.query;

/**
 * 音乐知识库参数
 */
public class MusicKnowledgeQuery extends BaseParam {

    private Integer id;

    private String title;

    private String titleFuzzy;

    private String content;

    private String contentFuzzy;

    private String category;

    private String tags;

    private String tagsFuzzy;

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getId() {
        return this.id;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getTitle() {
        return this.title;
    }

    public void setTitleFuzzy(String titleFuzzy) {
        this.titleFuzzy = titleFuzzy;
    }

    public String getTitleFuzzy() {
        return this.titleFuzzy;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getContent() {
        return this.content;
    }

    public void setContentFuzzy(String contentFuzzy) {
        this.contentFuzzy = contentFuzzy;
    }

    public String getContentFuzzy() {
        return this.contentFuzzy;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getCategory() {
        return this.category;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public String getTags() {
        return this.tags;
    }

    public void setTagsFuzzy(String tagsFuzzy) {
        this.tagsFuzzy = tagsFuzzy;
    }

    public String getTagsFuzzy() {
        return this.tagsFuzzy;
    }
}
