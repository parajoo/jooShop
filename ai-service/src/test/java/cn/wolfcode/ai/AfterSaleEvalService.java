package cn.wolfcode.ai;

import cn.wolfcode.ai.service.AfterSaleRagService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AfterSaleEvalService {

    private final AfterSaleRagService afterSaleRagService;

    public AfterSaleEvalSummary evaluate(List<AfterSaleEvalSample> samples) {
        List<AfterSaleEvalItemResult> details = new ArrayList<>();

        int recallAt3Hits = 0;
        int recallAt8Hits = 0;
        int hit3Hits = 0;
        int top1BeforeRerankHits = 0;
        int top1Hits = 0;

        int idx = 0;
        for (AfterSaleEvalSample sample : samples) {
            String conversationId = "eval-" + (++idx);

            AfterSaleRagService.RetrievalEvalResult result =
                    afterSaleRagService.retrieveAndRerank(sample.getQuestion(), conversationId);

            List<String> retrieved = Optional.ofNullable(result.getRetrievedRuleIds())
                    .orElse(Collections.emptyList());
            List<String> reranked = Optional.ofNullable(result.getRerankedRuleIds())
                    .orElse(Collections.emptyList());

            List<String> retrievedTop3 = retrieved.stream().limit(3).toList();

            boolean recallAt3Hit = retrievedTop3.contains(sample.getGoldRuleId());
            boolean recallAt8Hit = retrieved.contains(sample.getGoldRuleId());
            boolean top1BeforeRerankCorrect =
                    !retrieved.isEmpty() && sample.getGoldRuleId().equals(retrieved.get(0));
            boolean hitAt3 = reranked.contains(sample.getGoldRuleId());
            boolean top1Correct =
                    !reranked.isEmpty() && sample.getGoldRuleId().equals(reranked.get(0));

            if (recallAt3Hit) recallAt3Hits++;
            if (recallAt8Hit) recallAt8Hits++;
            if (top1BeforeRerankCorrect) top1BeforeRerankHits++;
            if (hitAt3) hit3Hits++;
            if (top1Correct) top1Hits++;

            details.add(AfterSaleEvalItemResult.builder()
                    .question(sample.getQuestion())
                    .goldRuleId(sample.getGoldRuleId())
                    .retrievedRuleIds(retrieved)
                    .rerankedRuleIds(reranked)
                    .recallAt3Hit(recallAt3Hit)
                    .recallAt8Hit(recallAt8Hit)
                    .top1BeforeRerankCorrect(top1BeforeRerankCorrect)
                    .hitAt3(hitAt3)
                    .top1Correct(top1Correct)
                    .build());
        }

        int total = samples.size();

        return AfterSaleEvalSummary.builder()
                .total(total)
                .recallAt3Hits(recallAt3Hits)
                .recallAt8Hits(recallAt8Hits)
                .hitAt3Hits(hit3Hits)
                .top1BeforeRerankHits(top1BeforeRerankHits)
                .top1Hits(top1Hits)
                .recallAt3(total == 0 ? 0 : recallAt3Hits * 1.0 / total)
                .recallAt8(total == 0 ? 0 : recallAt8Hits * 1.0 / total)
                .hitAt3(total == 0 ? 0 : hit3Hits * 1.0 / total)
                .top1BeforeRerankAccuracy(total == 0 ? 0 : top1BeforeRerankHits * 1.0 / total)
                .top1Accuracy(total == 0 ? 0 : top1Hits * 1.0 / total)
                .details(details)
                .build();
    }
}