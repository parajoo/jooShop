package cn.wolfcode.ai;

import cn.wolfcode.ai.domain.IntentType;
import cn.wolfcode.ai.service.llm.LlmIntentClassifier;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.test.context.SpringBootTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@SpringBootTest
public class IntentEvalTest {
    @Autowired
    private LlmIntentClassifier llmIntentClassifier;

    private static final String CSV_PATH = "/intent_eval.csv";

    @Test
    public void evalIntent() throws Exception {
        List<Sample> samples = loadSamples(CSV_PATH);

        if (samples.isEmpty()) {
            throw new IllegalStateException("intent_eval.csv 为空，无法评测");
        }

        List<ResultRow> results = new ArrayList<>();

        int correct = 0;

        for (Sample sample : samples) {
            IntentType pred = llmIntentClassifier.classify(sample.question);
            boolean hit = pred == sample.goldIntent;
            if (hit) {
                correct++;
            }

            results.add(new ResultRow(
                    sample.id,
                    sample.question,
                    sample.goldIntent,
                    pred,
                    hit
            ));
        }

        double accuracy = correct * 1.0 / samples.size();
        System.out.println("======================================");
        System.out.println("总样本数: " + samples.size());
        System.out.println("预测正确: " + correct);
        System.out.printf("总体准确率 Accuracy: %.4f%n", accuracy);
        System.out.println("======================================");

        printPerClassMetrics(results);
        printConfusionMatrix(results);
        printWrongCases(results);
    }

    private List<Sample> loadSamples(String path) throws Exception {
        InputStream is = this.getClass().getResourceAsStream(path);
        if (is == null) {
            throw new IllegalArgumentException("找不到文件: " + path);
        }

        List<Sample> samples = new ArrayList<>();

        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            boolean firstLine = true;

            while ((line = br.readLine()) != null) {
                if (firstLine) {
                    firstLine = false;
                    continue;
                }

                if (line.isBlank()) {
                    continue;
                }

                List<String> fields = parseCsvLine(line);
                if (fields.size() < 3) {
                    System.out.println("跳过非法行: " + line);
                    continue;
                }

                String id = fields.get(0).trim();
                String question = fields.get(1).trim();
                String goldIntentStr = fields.get(2).trim();

                IntentType goldIntent;
                try {
                    goldIntent = IntentType.valueOf(goldIntentStr);
                } catch (Exception e) {
                    System.out.println("跳过非法意图行: " + line);
                    continue;
                }

                samples.add(new Sample(id, question, goldIntent));
            }
        }

        return samples;
    }

    /**
     * 简单 CSV 解析：
     * 支持逗号
     * 支持双引号包裹字段
     * 支持字段内部出现逗号
     */
    private List<String> parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    sb.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                result.add(sb.toString());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }

        result.add(sb.toString());
        return result;
    }

    private void printPerClassMetrics(List<ResultRow> results) {
        System.out.println("\n========== 每类 Precision / Recall / F1 ==========");

        IntentType[] labels = IntentType.values();

        for (IntentType label : labels) {
            int tp = 0;
            int fp = 0;
            int fn = 0;
            int support = 0;

            for (ResultRow row : results) {
                if (row.goldIntent == label) {
                    support++;
                }
                if (row.goldIntent == label && row.predIntent == label) {
                    tp++;
                }
                if (row.goldIntent != label && row.predIntent == label) {
                    fp++;
                }
                if (row.goldIntent == label && row.predIntent != label) {
                    fn++;
                }
            }

            double precision = (tp + fp == 0) ? 0.0 : tp * 1.0 / (tp + fp);
            double recall = (tp + fn == 0) ? 0.0 : tp * 1.0 / (tp + fn);
            double f1 = (precision + recall == 0) ? 0.0 : 2 * precision * recall / (precision + recall);

            System.out.printf(
                    "%-18s support=%3d, precision=%.4f, recall=%.4f, f1=%.4f%n",
                    label.name(), support, precision, recall, f1
            );
        }
    }

    private void printConfusionMatrix(List<ResultRow> results) {
        System.out.println("\n========== 混淆矩阵 Confusion Matrix ==========");

        IntentType[] labels = IntentType.values();
        int n = labels.length;
        int[][] matrix = new int[n][n];

        Map<IntentType, Integer> idxMap = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            idxMap.put(labels[i], i);
        }

        for (ResultRow row : results) {
            int goldIdx = idxMap.get(row.goldIntent);
            int predIdx = idxMap.get(row.predIntent);
            matrix[goldIdx][predIdx]++;
        }

        System.out.printf("%-18s", "gold\\pred");
        for (IntentType label : labels) {
            System.out.printf("%-18s", label.name());
        }
        System.out.println();

        for (int i = 0; i < n; i++) {
            System.out.printf("%-18s", labels[i].name());
            for (int j = 0; j < n; j++) {
                System.out.printf("%-18d", matrix[i][j]);
            }
            System.out.println();
        }
    }

    private void printWrongCases(List<ResultRow> results) {
        System.out.println("\n========== 错分样本 ==========");

        int wrongCount = 0;
        for (ResultRow row : results) {
            if (!row.correct) {
                wrongCount++;
                System.out.println("--------------------------------------");
                System.out.println("id        : " + row.id);
                System.out.println("question  : " + row.question);
                System.out.println("gold      : " + row.goldIntent);
                System.out.println("pred      : " + row.predIntent);
            }
        }

        System.out.println("--------------------------------------");
        System.out.println("错分总数: " + wrongCount);
    }

    private static class Sample {
        private final String id;
        private final String question;
        private final IntentType goldIntent;

        public Sample(String id, String question, IntentType goldIntent) {
            this.id = id;
            this.question = question;
            this.goldIntent = goldIntent;
        }
    }

    private static class ResultRow {
        private final String id;
        private final String question;
        private final IntentType goldIntent;
        private final IntentType predIntent;
        private final boolean correct;

        public ResultRow(String id, String question, IntentType goldIntent, IntentType predIntent, boolean correct) {
            this.id = id;
            this.question = question;
            this.goldIntent = goldIntent;
            this.predIntent = predIntent;
            this.correct = correct;
        }
    }
}
