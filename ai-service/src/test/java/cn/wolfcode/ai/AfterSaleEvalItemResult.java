package cn.wolfcode.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AfterSaleEvalItemResult {
    private String question;
    private String goldRuleId;
    private List<String> retrievedRuleIds;
    private List<String> rerankedRuleIds;
    private boolean recallAt3Hit;
    private boolean recallAt8Hit;

    private boolean top1BeforeRerankCorrect;
    private boolean hitAt3;
    private boolean top1Correct;
}
