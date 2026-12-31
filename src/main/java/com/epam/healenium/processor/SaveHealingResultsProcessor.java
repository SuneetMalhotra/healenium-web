package com.epam.healenium.processor;

import com.epam.healenium.model.HealedElement;
import com.epam.healenium.model.HealingResult;
import com.epam.healenium.service.HealedElementComparator;
import com.epam.healenium.treecomparing.Node;
import com.typesafe.config.Config;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.WebElement;

import java.util.List;

/**
 * Save Healing Results Processor
 */
@Slf4j(topic = "healenium")
public class SaveHealingResultsProcessor extends BaseProcessor {

    public SaveHealingResultsProcessor(BaseProcessor nextProcessor) {
        super(nextProcessor);
    }

    @Override
    public void execute() {
        context.getHealingResults()
                .forEach(this::enrichHealingResult);
        if (!context.getHealingResults().isEmpty()) {
            restClient.healRequest(context);
        }
    }

    public void enrichHealingResult(HealingResult healingResult) {
        HealedElement mainCandidate = healingResult.getHealedElements().get(0);
        WebElement mainHealedElement = mainCandidate.getElement();
        log.warn("Using healed locator: {}", mainCandidate.getScored());
        warnAboutDifferences(healingResult.getPaths(), mainCandidate.getNode());
        byte[] screenshot = engine.captureScreen(mainHealedElement);
        healingResult.setScreenshot(screenshot);
        context.getElements().add(mainHealedElement);
    }

    // only logs: the healed element is used whatever the outcome is
    private void warnAboutDifferences(List<Node> storedPath, Node healed) {
        try {
            // the key is missing when a project replaces application.conf with its own older copy
            Config config = engine.getConfig();
            if (!config.hasPath("heal-difference-warning") || !config.getBoolean("heal-difference-warning")) {
                return;
            }
            List<String> differences = HealedElementComparator.findDifferences(storedPath.get(storedPath.size() - 1), healed);
            if (!differences.isEmpty()) {
                log.warn("[Heal Difference] Healed element differs from the recorded one. Locator: {}, differences: {}",
                        context.getBy(), String.join("; ", differences));
            }
        } catch (RuntimeException e) {
            log.warn("[Heal Difference] Could not compare the healed element: {}", e.toString());
        }
    }

}
