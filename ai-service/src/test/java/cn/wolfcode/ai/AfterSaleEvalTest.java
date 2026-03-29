package cn.wolfcode.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.File;
import java.io.InputStream;
import java.util.List;

@SpringBootTest
@Slf4j
public class AfterSaleEvalTest {

    @Autowired
    private AfterSaleEvalService afterSaleEvalService;

    @Autowired
    private ObjectMapper objectMapper;
    /*
    @Test
    void evaluateAfterSaleRag() throws Exception {
        InputStream is = getClass().getClassLoader()
                .getResourceAsStream("after_sale_eval.json");

        List<AfterSaleEvalSample> samples = objectMapper.readValue(
                is,
                new TypeReference<List<AfterSaleEvalSample>>() {}
        );

        AfterSaleEvalSummary summary = afterSaleEvalService.evaluate(samples);

        log.info("总样本数: {}", summary.getTotal());
        log.info("Recall@8: {}", summary.getRecallAt8());
        log.info("Hit@3: {}", summary.getHitAt3());
        log.info("Top1 Accuracy: {}", summary.getTop1Accuracy());

        for (AfterSaleEvalItemResult item : summary.getDetails()) {
            if (!item.isTop1Correct()) {
                log.info("问题: {}", item.getQuestion());
                log.info("goldRuleId: {}", item.getGoldRuleId());
                log.info("retrieved: {}", item.getRetrievedRuleIds());
                log.info("reranked: {}", item.getRerankedRuleIds());
            }
        }
    }
     */
    @Test
    void evaluateAfterSaleRag() throws Exception {
        File file = new File("src/test/resources/after_sale_eval.json");

        List<AfterSaleEvalSample> samples = objectMapper.readValue(
                file,
                new TypeReference<List<AfterSaleEvalSample>>() {}
        );

        AfterSaleEvalSummary summary = afterSaleEvalService.evaluate(samples);

        log.info("总样本数: {}", summary.getTotal());
        log.info("Recall@3: {}", summary.getRecallAt3());
        log.info("Recall@8: {}", summary.getRecallAt8());
        log.info("Top1 before rerank: {}", summary.getTop1BeforeRerankAccuracy());
        log.info("Hit@3: {}", summary.getHitAt3());
        log.info("Top1 after rerank: {}", summary.getTop1Accuracy());
    }
}
