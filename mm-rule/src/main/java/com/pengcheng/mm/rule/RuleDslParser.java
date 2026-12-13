package com.pengcheng.mm.rule;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pengcheng.mm.rule.model.MatchRule;

/**
 * 规则 DSL 解析器 —— 从 JSON 文本解析为 MatchRule
 * <p>DSL 示例见 resources/rules/default.json</p>
 */
public class RuleDslParser {

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 解析规则 DSL 文本
     */
    public MatchRule parse(String dsl) {
        try {
            return objectMapper.readValue(dsl, MatchRule.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("规则 DSL 解析失败: " + e.getMessage(), e);
        }
    }
}
