package com.pengcheng.mm.rule;

import com.pengcheng.mm.rule.model.MatchRule;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存版规则仓库
 */
public class InMemoryRuleRepository implements RuleRepository {

    private final Map<String, MatchRule> store = new ConcurrentHashMap<>();

    @Override
    public void save(MatchRule rule) {
        store.put(key(rule.getGame(), rule.getMode(), rule.getVersion()), rule);
    }

    @Override
    public Optional<MatchRule> findByGameModeVersion(String game, String mode, String version) {
        return Optional.ofNullable(store.get(key(game, mode, version)));
    }

    @Override
    public Optional<MatchRule> findLatest(String game, String mode) {
        return store.values().stream()
                .filter(r -> r.getGame().equals(game) && r.getMode().equals(mode))
                .max((a, b) -> a.getVersion().compareTo(b.getVersion()));
    }

    @Override
    public List<MatchRule> all() {
        return new ArrayList<>(store.values());
    }

    private String key(String game, String mode, String version) {
        return game + ":" + mode + ":" + version;
    }
}
