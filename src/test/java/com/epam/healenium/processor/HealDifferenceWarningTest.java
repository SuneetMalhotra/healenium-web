package com.epam.healenium.processor;

import com.epam.healenium.SelfHealingEngine;
import com.epam.healenium.client.RestClient;
import com.epam.healenium.handlers.proxy.BaseHandler;
import com.epam.healenium.mapper.HealeniumMapper;
import com.epam.healenium.model.*;
import com.epam.healenium.service.HealingService;
import com.epam.healenium.treecomparing.JsoupHTMLParser;
import com.epam.healenium.treecomparing.Node;
import com.epam.healenium.utils.StackTraceReader;
import com.typesafe.config.ConfigFactory;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.*;
import org.openqa.selenium.remote.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Real healing chain, in-memory page. The recorded submit button is gone and 'cancel' is the only healed locator found. */
public class HealDifferenceWarningTest {

    private static final String RECORDED = "<button id='confirm' class='main' type='submit'>OK</button>";
    // 'order' scores best, but its locator finds nothing, so 'cancel' is used
    private static final String CURRENT = "<button id='order' class='main' type='submit'>OK</button>"
            + "<button id='cancel' type='button'>OK</button>";
    private final RemoteWebDriver driver = new InMemoryDriver();
    private final SelfHealingEngine engine = new SelfHealingEngine(driver, ConfigFactory.empty());

    @Test
    public void silentByDefaultAndWithoutTheSetting() {
        assertFalse(healAndGetLog().contains("[Heal Difference]"));
        engine.setConfig(engine.getConfig().withoutPath("heal-difference-warning"));
        assertFalse(healAndGetLog().contains("[Heal Difference]"));
    }

    @Test
    public void warnsAboutTheElementThatIsUsed() {
        set("heal-difference-warning = true");
        assertTrue(healAndGetLog().contains("Locator: By.id: confirm, differences: type 'submit' -> 'button'"));
    }

    @Test
    public void wrongSettingIsLoggedAndTheHealIsUsed() {
        set("heal-difference-warning = report");
        assertTrue(healAndGetLog().contains("[Heal Difference] Could not compare"));
    }

    private void set(String config) {
        engine.setConfig(ConfigFactory.parseString(config).withFallback(engine.getConfig()));
    }

    private String healAndGetLog() {
        RestClient client = new RestClient(engine.getConfig()) {
            @Override
            public Optional<ReferenceElementsDto> getReferenceElements(By by, String command, String url) {
                Node node = new JsoupHTMLParser().parse(new ByteArrayInputStream(page(RECORDED).getBytes(StandardCharsets.UTF_8)));
                List<Node> path = new ArrayList<>(Collections.singletonList(node));
                while (!node.getChildren().isEmpty()) {
                    node = node.getChildren().get(node.getChildren().size() - 1);
                    path.add(node);
                }
                return Optional.of(new ReferenceElementsDto().setPaths(Collections.singletonList(path)));
            }

            @Override
            public List<Locator> imitate(SelectorImitatorDto dto) {
                return Collections.emptyList();
            }

            @Override
            public void healRequest(Context context) {
            }
        };
        client.setMapper(new HealeniumMapper(new StackTraceReader()));
        engine.setClient(client);
        engine.setHealingService(new HealingService(engine.getConfig(), driver));
        engine.setSessionContext(new SessionContext().setFunctionUrl(engine.getUrlFunction(false))
                .setEnableHealingElements(new HashMap<>()).setDisableHealingElement(new HashMap<>()));
        PrintStream original = System.err;
        ByteArrayOutputStream log = new ByteArrayOutputStream();
        System.setErr(new PrintStream(log, true));
        try {
            WebElement element = new BaseHandler(engine).findElement(By.id("confirm"));
            assertEquals("cancel", ((RemoteWebElement) element).getId());
        } finally {
            System.setErr(original);
        }
        assertTrue(log.toString().contains("Using healed locator"));
        return log.toString();
    }

    private static String page(String html) {
        return "<body><form>" + html + "</form></body>";
    }

    private static class InMemoryDriver extends RemoteWebDriver {
        @Override
        public SessionId getSessionId() {
            return new SessionId("test-session");
        }

        @Override
        protected Response execute(CommandPayload command) {
            Response response = new Response();
            response.setValue("");
            if (command.getName().equals(DriverCommand.EXECUTE_SCRIPT)) {
                response.setValue(page(CURRENT));
            } else if (command.getName().equals(DriverCommand.FIND_ELEMENT)) {
                throw new org.openqa.selenium.NoSuchElementException("not on the page");
            } else if (command.getName().equals(DriverCommand.FIND_ELEMENTS)) {
                response.setValue(Jsoup.parse(page(CURRENT)).select((String) command.getParameters().get("value")).stream()
                        .filter(found -> !found.id().equals("order")).map(found -> {
                            RemoteWebElement element = new RemoteWebElement();
                            element.setParent(this);
                            element.setId(found.id());
                            return element;
                        }).collect(Collectors.toList()));
            }
            return response;
        }
    }
}
