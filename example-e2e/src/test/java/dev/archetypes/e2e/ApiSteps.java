package dev.archetypes.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;

/**
 * Requests to the running app and checks on its responses. Paths and bodies may name remembered values as
 * {@code <name>} (see {@link World}); JSON is addressed by JSON Pointer, e.g. {@code /0/name}.
 */
public class ApiSteps {

    private final World world;

    @LocalServerPort
    private int port;

    public ApiSteps(World world) {
        this.world = world;
    }

    private void send(HttpRequest.Builder request) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            world.respond(client.send(request.build(), HttpResponse.BodyHandlers.ofString()));
        }
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + world.expand(path).replace(" ", "%20"));
    }

    @When("I GET {string}")
    public void get(String path) throws Exception {
        send(HttpRequest.newBuilder(uri(path)).GET());
    }

    @When("I POST to {string} with:")
    public void post(String path, String body) throws Exception {
        send(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(world.expand(body))));
    }

    @When("I PUT to {string} with:")
    public void put(String path, String body) throws Exception {
        send(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(world.expand(body))));
    }

    @When("I DELETE {string}")
    public void delete(String path) throws Exception {
        send(HttpRequest.newBuilder(uri(path)).DELETE());
    }

    @Then("the response status is {int}")
    public void status(int status) {
        assertThat(world.response().statusCode()).as(world.response().body()).isEqualTo(status);
    }

    @Then("the response is a problem with status {int} saying {string}")
    public void problem(int status, String detail) {
        status(status);
        assertThat(world.response().headers().firstValue("Content-Type")).contains("application/problem+json");
        assertThat(world.json().path("detail").asString()).contains(world.expand(detail));
    }

    @Then("the response header {string} ends with {string}")
    public void header(String name, String suffix) {
        assertThat(world.response().headers().firstValue(name)).hasValueSatisfying(
                value -> assertThat(value).endsWith(world.expand(suffix)));
    }

    @Then("the response header {string} starts with {string}")
    public void headerStart(String name, String prefix) {
        assertThat(world.response().headers().firstValue(name)).hasValueSatisfying(
                value -> assertThat(value).startsWith(world.expand(prefix)));
    }

    @Then("the response JSON at {string} is {string}")
    public void jsonIs(String pointer, String expected) {
        assertThat(text(at(pointer))).as(pointer).isEqualTo(world.expand(expected));
    }

    @Then("the response JSON has:")
    public void jsonHas(DataTable expected) {
        for (List<String> row : expected.asLists()) {
            jsonIs(row.get(0), row.get(1));
        }
    }

    @Then("the response JSON at {string} has {int} item(s)")
    public void jsonSize(String pointer, int size) {
        JsonNode node = at(pointer);
        assertThat(node.isArray() || node.isObject()).as(pointer + " is a list or object").isTrue();
        assertThat(node.size()).as(pointer).isEqualTo(size);
    }

    @When("I remember the response JSON at {string} as {string}")
    public void remember(String pointer, String name) {
        world.remember(name, text(at(pointer)));
    }

    private JsonNode at(String pointer) {
        JsonNode node = world.json().at(pointer);
        assertThat(node.isMissingNode()).as("the response has nothing at " + pointer + ": " + world.response().body())
                .isFalse();
        return node;
    }

    /** A value node as its text ({@code null} as "null"); anything else as its JSON. */
    private static String text(JsonNode node) {
        if (node.isNull()) {
            return "null";
        }
        return node.isValueNode() ? node.asString() : node.toString();
    }
}
