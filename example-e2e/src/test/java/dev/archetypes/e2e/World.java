package dev.archetypes.e2e;

import io.cucumber.spring.ScenarioScope;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * What one scenario has seen: the last response, and values remembered by name. A step's text may name a remembered
 * value as {@code <name>}, which {@link #expand} replaces, so scenarios can follow server-chosen identifiers.
 */
@Component
@ScenarioScope
public class World {

    private static final Pattern REMEMBERED = Pattern.compile("<([A-Za-z][A-Za-z0-9 ]*)>");
    static final JsonMapper JSON = JsonMapper.shared();

    private final Map<String, String> remembered = new HashMap<>();
    private HttpResponse<String> response;

    void respond(HttpResponse<String> response) {
        this.response = response;
    }

    HttpResponse<String> response() {
        if (response == null) {
            throw new IllegalStateException("no request has been made in this scenario");
        }
        return response;
    }

    JsonNode json() {
        return JSON.readTree(response().body());
    }

    void remember(String name, String value) {
        remembered.put(name, value);
    }

    String expand(String text) {
        Matcher matcher = REMEMBERED.matcher(text);
        StringBuilder expanded = new StringBuilder();
        while (matcher.find()) {
            String value = remembered.get(matcher.group(1));
            if (value == null) {
                throw new IllegalStateException("nothing remembered as <" + matcher.group(1) + ">");
            }
            matcher.appendReplacement(expanded, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(expanded);
        return expanded.toString();
    }
}
