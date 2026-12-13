package com.pengcheng.mm.rule;

import com.pengcheng.mm.rule.model.MatchRule;

import java.util.List;
import java.util.Optional;

/**
 * 规则仓库 —— 存储并检索规则（支持版本）
 */
public interface RuleRepository {

    /**
     * 保存规则
     */
    void save(MatchRule rule);

    /**
     * 按游戏+玩法+版本检索规则
     */
    Optional<MatchRule> findByGameModeVersion(String game, String mode, String version);

    /**
     * 按游戏+玩法检索最新规则
     */
    Optional<MatchRule> findLatest(String game, String mode);

    /**
     * 返回所有规则
     */
    List<MatchRule> all();
}
