package dev.archetypes.example.persistence.web;

import dev.archetypes.example.persistence.support.Json;
import dev.archetypes.example.persistence.rule.RuleSetJson;
import dev.archetypes.example.persistence.rule.SavedRuleSets;
import dev.archetypes.example.persistence.rule.SavedRuleSets.Saved;
import dev.archetypes.rule.RuleSet;
import java.net.URI;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** Rule sets saved from the rule playground, each under a unique name; a taken name is a 409, an unknown id a 404. */
@RestController
@RequestMapping("/api/rule-sets")
class RuleSetController {

    private final SavedRuleSets saved;

    RuleSetController(SavedRuleSets saved) {
        this.saved = saved;
    }

    /** Every saved rule set's id, name and when it was saved, by name; open one to see its rules. */
    @GetMapping
    List<ObjectNode> list() {
        return saved.list().stream().map(RuleSetController::summary).toList();
    }

    @GetMapping("/{id}")
    ObjectNode find(@PathVariable String id) {
        return view(saved.find(id).orElseThrow(() -> new NoSuchElementException("no rule set " + id)));
    }

    @PostMapping
    ResponseEntity<ObjectNode> save(@RequestBody JsonNode request) {
        Saved stored = saved.save(ruleSet(request));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(stored.id())
                .toUri();
        return ResponseEntity.created(location).body(view(stored));
    }

    @PutMapping("/{id}")
    ObjectNode replace(@PathVariable String id, @RequestBody JsonNode request) {
        return view(saved.replace(id, ruleSet(request)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id) {
        saved.delete(id);
    }

    private static RuleSet ruleSet(JsonNode request) {
        return RuleSetJson.ruleSet(Objects.requireNonNull(request.get("ruleSet"), "ruleSet"));
    }

    private static ObjectNode summary(Saved stored) {
        ObjectNode node = Json.object();
        node.put("id", stored.id());
        node.put("name", stored.name());
        Json.putInstant(node, "savedAt", stored.savedAt());
        return node;
    }

    private static ObjectNode view(Saved stored) {
        ObjectNode node = summary(stored);
        node.set("ruleSet", RuleSetJson.node(stored.ruleSet()));
        return node;
    }
}
