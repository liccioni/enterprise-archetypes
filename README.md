# Enterprise Archetypes

A Java implementation of the archetype patterns from *Enterprise Patterns and MDA* by Jim Arlow and Ila Neustadt.
See `ROADMAP.md` for where the project stands.

## Running the back office

The back office is a React app in `example-web/`, served by the Spring example.

- `./gradlew :example-spring:bootRun`, then open http://localhost:8080
- For live reload while working on the UI: keep `bootRun` running, then `npm run dev` in `example-web/` and open
  the address it prints; it talks to the API on port 8080
- `./gradlew build` builds, lints and tests everything, front end included (Node is downloaded by Gradle)
