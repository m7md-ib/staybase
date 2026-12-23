# 0001: Single Spring Boot application with Thymeleaf
**Status:** accepted, 2026-12-22

**Context:** The SRS fixes Java and MySQL and requires mobile browsers, two languages and roles.
**Decision:** One Spring Boot application rendering pages with Thymeleaf.
**Alternatives:** React client with a Java API (two codebases); JavaFX (no mobile browsers).
**Consequences:** Simple to run and explain. A future mobile app would need an API added. Must be
revisited if the instructor requires another Java technology.
