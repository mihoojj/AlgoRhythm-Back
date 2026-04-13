package com.easymusic.service.impl;

import com.easymusic.entity.po.MusicKnowledge;
import com.easymusic.entity.query.MusicKnowledgeQuery;
import com.easymusic.service.EmbeddingService;
import com.easymusic.service.MusicKnowledgeService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 音乐知识库初始化服务
 * 在应用启动时检查并初始化种子数据
 */
@Slf4j
@Component
public class KnowledgeDataInitService implements CommandLineRunner {

    @Resource
    private MusicKnowledgeService musicKnowledgeService;

    @Resource
    private EmbeddingService embeddingService;

    @Override
    public void run(String... args) {
        // 检查知识库是否已有数据
        MusicKnowledgeQuery query = new MusicKnowledgeQuery();
        Integer count = musicKnowledgeService.findCountByParam(query);
        if (count > 0) {
            log.info("音乐知识库已有 {} 条数据，跳过初始化", count);
            return;
        }

        log.info("开始初始化音乐知识库...");
        List<MusicKnowledge> seedData = buildSeedData();
        int successCount = 0;

        for (MusicKnowledge knowledge : seedData) {
            try {
                // 生成 embedding 向量
                String text = knowledge.getTitle() + " " + knowledge.getContent();
                float[] embedding = embeddingService.getEmbedding(text);
                if (embedding.length > 0) {
                    knowledge.setEmbedding(embeddingService.embeddingToJson(embedding));
                }
                knowledge.setCreateTime(new Date());
                knowledge.setUpdateTime(new Date());
                musicKnowledgeService.add(knowledge);
                successCount++;
            } catch (Exception e) {
                log.warn("初始化知识 [{}] 失败: {}", knowledge.getTitle(), e.getMessage());
            }
        }

        log.info("音乐知识库初始化完成，成功插入 {}/{} 条", successCount, seedData.size());
    }

    /**
     * 构建种子数据
     */
    private List<MusicKnowledge> buildSeedData() {
        List<MusicKnowledge> list = new ArrayList<>();

        // ===== 乐理知识 =====
        list.add(create("music_theory", "大调与小调的区别",
                "大调音阶（如C大调）给人明亮、欢快、积极的感觉，常用于表达喜悦、希望等正面情绪。小调音阶（如A小调）则给人忧郁、深沉、内省的感觉，适合表达悲伤、怀旧等情感。大调的三度音程为大三度，小调为小三度，这个细微差别决定了整体情感色彩。",
                "大调,小调,音阶,情绪,乐理基础"));

        list.add(create("music_theory", "常用和弦进行",
                "流行音乐中最常用的和弦进行包括：I-V-vi-IV（如C-G-Am-F），适合抒情歌曲；vi-IV-I-V（如Am-F-C-G），带有忧郁感；I-vi-IV-V（如C-Am-F-G），经典的50年代进行；I-IV-V-I是最基础的和声框架。不同的和弦进行会带来截然不同的情感体验。",
                "和弦进行,流行音乐,和声,编曲基础"));

        list.add(create("music_theory", "节拍与节奏型",
                "4/4拍是流行音乐最常用的节拍，给人稳定、自然的感觉。3/4拍（华尔兹）有旋转、优雅的感觉。6/8拍常用于抒情慢歌和民谣。BPM（每分钟节拍数）影响歌曲的情感节奏：60-80BPM适合抒情慢歌，100-120BPM适合中速流行，120-140BPM适合舞曲和快歌。",
                "节拍,节奏,BPM,速度,拍号"));

        list.add(create("music_theory", "转调技巧",
                "转调是指在一首歌中从一个调转到另一个调，常用于副歌或高潮部分提升情感。常见技巧包括：上行半音转调（升高半音增加紧张感）、平行大小调转换（如C大调转A小调）、属调转调（转到五度关系调）。在歌曲的最后一个副歌前转调是流行音乐的经典手法。",
                "转调,调式,副歌,情感提升,编曲技巧"));

        // ===== 风格特征 =====
        list.add(create("style", "流行音乐风格特征",
                "流行音乐（Pop）特点：旋律朗朗上口、结构清晰（主歌-预副歌-副歌）、节奏稳定（4/4拍为主）。常用乐器包括钢琴、吉他、合成器、鼓组。典型BPM范围100-130。制作上注重人声突出、混音干净。适合表达日常情感如爱情、友情、生活感悟。",
                "流行,Pop,旋律,结构,编曲"));

        list.add(create("style", "摇滚音乐风格特征",
                "摇滚音乐（Rock）特点：强烈的节奏感、失真电吉他音色、有力的鼓点。常用乐器包括电吉他、贝斯、架子鼓。BPM通常在120-160。子风格包括朋克摇滚（简单粗暴）、另类摇滚（实验性）、硬摇滚（重型riff）。适合表达叛逆、激情、力量等情感。",
                "摇滚,Rock,电吉他,鼓点,力量"));

        list.add(create("style", "电子音乐风格特征",
                "电子音乐（Electronic）特点：大量使用合成器和电子音色、程序化节奏、重视音色设计和空间感。子风格丰富：House（四拍踩镲，BPM 120-130）、Techno（机械感节奏）、Trance（层层递进的旋律）、EDM（Drop结构）、Lo-fi（复古低保真）。适合营造氛围、律动感。",
                "电子,Electronic,合成器,音色,律动"));

        list.add(create("style", "民谣音乐风格特征",
                "民谣音乐（Folk）特点：以原声乐器为主（木吉他、口琴、手风琴）、旋律质朴自然、歌词叙事性强。编曲通常简洁，突出人声和歌词的情感传达。BPM较慢（80-110）。适合表达乡愁、旅途、自然、人生思考等主题。中国民谣还会融入笛子、二胡等民族乐器。",
                "民谣,Folk,木吉他,叙事,质朴"));

        list.add(create("style", "R&B音乐风格特征",
                "R&B（节奏布鲁斯）特点：融合了布鲁斯、灵魂乐和流行元素，注重律动和人声技巧。常用元素包括切分节奏、丰富的和声、假声和转音。现代R&B常融合电子和嘻哈元素。BPM通常在70-100。适合表达浪漫、性感、都市情感等主题。",
                "R&B,节奏布鲁斯,律动,人声,浪漫"));

        list.add(create("style", "说唱音乐风格特征",
                "说唱/嘻哈（Rap/Hip-Hop）特点：以有节奏的说唱为核心，强调歌词内容和flow（韵律节奏）。Beat通常由采样、808鼓机、合成器Bass组成。子风格包括Trap（重低音808）、Old School（复古采样）、Boom Bap（粗犷鼓点）。BPM范围80-150。适合表达态度、故事叙述、社会议题。",
                "说唱,嘻哈,Rap,Hip-Hop,Beat,Flow"));

        list.add(create("style", "爵士音乐风格特征",
                "爵士音乐（Jazz）特点：丰富的和声进行（七和弦、九和弦）、即兴演奏、Swing节奏感。常用乐器包括钢琴、萨克斯、小号、贝斯、鼓组。爵士和弦进行比流行音乐更复杂，常用ii-V-I进行。BPM范围很广（60-200）。适合营造优雅、都市、夜晚的氛围。",
                "爵士,Jazz,即兴,和声,萨克斯"));

        list.add(create("style", "古典音乐风格特征",
                "古典音乐特点：严格的曲式结构、丰富的配器法、动态对比强烈。常用结构包括奏鸣曲式、回旋曲式、变奏曲式。配器从独奏到管弦乐队。在现代音乐制作中，古典元素常用于增添史诗感和电影感，如弦乐四重奏、管弦乐编配等。",
                "古典,管弦乐,弦乐,配器,史诗"));

        // ===== 编曲技法 =====
        list.add(create("arrangement", "歌曲结构设计",
                "常见的歌曲结构：Intro（前奏4-8小节）→ Verse1（主歌A段）→ Pre-Chorus（预副歌）→ Chorus（副歌）→ Verse2（主歌B段）→ Chorus → Bridge（桥段，提供变化）→ Final Chorus（可升调）→ Outro（尾奏）。好的结构设计让歌曲有起伏和层次感，避免单调。",
                "结构,编曲,主歌,副歌,桥段"));

        list.add(create("arrangement", "配器选择指南",
                "配器选择应服务于歌曲情感。钢琴：万能乐器，适合抒情和伴奏；吉他：温暖亲切，适合民谣和流行；弦乐：增添情感深度和电影感；合成器Pad：营造空间感和氛围；鼓组/打击乐：提供节奏骨架；贝斯：提供低频支撑和律动。编曲时避免乐器过多导致混乱，通常3-5种核心乐器即可。",
                "配器,乐器选择,编曲,音色搭配"));

        list.add(create("arrangement", "编曲层次与动态",
                "好的编曲应有清晰的层次感：主歌通常编曲较薄（人声+一两件伴奏乐器），逐步在预副歌加入更多元素（鼓点、贝斯），副歌达到饱满状态（全编曲）。桥段可以做减法，制造对比。整首歌的动态曲线应该是波浪形的，有起有伏，让听众保持兴趣。",
                "层次,动态,编曲技巧,音乐制作"));

        list.add(create("arrangement", "人声编排技巧",
                "人声是歌曲的灵魂。常用人声编排包括：主旋律（Lead Vocal）、和声（Harmony，通常在三度或五度）、背景声（Background Vocal，如oohs和aahs）、对唱（Duet）。副歌中叠加和声可以增强饱满感。男声适合低沉深情或有力量的表达，女声适合细腻柔美或高亢的表达。",
                "人声,和声,编排,男声,女声"));

        // ===== 情绪表达 =====
        list.add(create("emotion", "悲伤情绪的音乐表达",
                "表达悲伤常用：小调（Am、Dm、Em等）、慢速节奏（60-80BPM）、下行旋律线、柔和音色（钢琴、弦乐）。和弦进行推荐 vi-IV-I-V 或 i-VI-III-VII。配器可以用钢琴独奏开始，逐步加入弦乐营造情感层次。人声处理可以加适量混响增加空间感和孤独感。",
                "悲伤,忧郁,小调,抒情,慢歌"));

        list.add(create("emotion", "欢快情绪的音乐表达",
                "表达欢快常用：大调（C、G、D等）、中快速节奏（110-130BPM）、上行旋律线和跳跃音程、明亮音色。和弦进行推荐 I-V-vi-IV 或 I-IV-V-IV。可以使用切分节奏增加律动感，加入手拍、铃鼓等打击乐元素。编曲明快清爽，避免过重的低频。",
                "欢快,快乐,大调,活力,明亮"));

        list.add(create("emotion", "浪漫情绪的音乐表达",
                "表达浪漫常用：温暖的大调和弦、中慢速（80-100BPM）、柔和旋律线。和弦进行推荐加入七和弦和九和弦增加色彩（如Cmaj7-Fmaj7-Dm7-G7）。配器可以用原声吉他+钢琴+轻柔弦乐。人声处理注重亲密感，可以适度压缩让声音更贴近。",
                "浪漫,爱情,温暖,柔和,甜蜜"));

        list.add(create("emotion", "激昂情绪的音乐表达",
                "表达激昂常用：大调或利底亚调式、快速节奏（130-160BPM）、大跨度旋律跳跃、有力量的音色。常用四分音符踩镲推动节奏，加入失真吉他或强力合成器。副歌部分可以提高音域并叠加多层和声。鼓组使用密集的填充（Fill）和强有力的军鼓。适合励志、战斗、胜利等主题。",
                "激昂,热血,力量,励志,快节奏"));

        list.add(create("emotion", "治愈情绪的音乐表达",
                "表达治愈感常用：简单温暖的和弦进行、中慢速（85-100BPM）、平缓旋律线。和弦推荐使用挂留和弦（sus2/sus4）增加空灵感。配器可以用原声吉他拨弦、钢琴、轻柔的Pad。Lo-fi元素（如黑胶噪音、磁带质感）也能营造治愈氛围。整体编曲留白，给听众呼吸空间。",
                "治愈,温暖,放松,舒缓,氛围"));

        list.add(create("emotion", "怀旧情绪的音乐表达",
                "表达怀旧常用：小调或混合调式、中慢速（75-95BPM）、使用经典的和弦进行。配器可以加入复古元素如Rhodes电钢琴、模拟合成器、磁带效果。旋律线适度使用下行，模拟叹息般的感觉。歌词可以配合时间意象（如夕阳、老照片、校园）。适当使用延迟效果增加空间感和回忆感。",
                "怀旧,回忆,复古,青春,时光"));

        return list;
    }

    private MusicKnowledge create(String category, String title, String content, String tags) {
        MusicKnowledge knowledge = new MusicKnowledge();
        knowledge.setCategory(category);
        knowledge.setTitle(title);
        knowledge.setContent(content);
        knowledge.setTags(tags);
        return knowledge;
    }
}
