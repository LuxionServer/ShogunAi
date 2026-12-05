## ADDED Requirements

### Requirement: The build-turn hook reads the command as a shell does
`taxilane hook build-turn` SHALL split the command into simple commands the way a shell does: `;`, `&`, `&&`, `|`, `||`, newlines, parentheses, backticks and `$(` separate commands only outside single and double quotes, and the body of a heredoc is text. A tool name inside quoted text, a heredoc body or an argument SHALL NOT count as a build.

#### Scenario: Tool names inside a quoted pattern
- **WHEN** the agent runs `grep -nE "mvnw|gradle" README.md`
- **THEN** the command runs and the hook prints nothing

#### Scenario: Build mentioned in a pull request body
- **WHEN** the agent runs `gh pr create --title Fix --body "Run ./mvnw test to check."` with the build inside backticks in the body
- **THEN** the command runs and the hook prints nothing

#### Scenario: Build mentioned in a heredoc
- **WHEN** the agent runs `git commit -F - <<'EOF'` with a line `./gradlew test passes` in the heredoc body
- **THEN** the command runs and the hook prints nothing

#### Scenario: Build after a quoted argument
- **WHEN** the agent runs `echo "a;b" && ./mvnw verify`
- **THEN** the command doesn't run and the agent is told to prefix `./mvnw verify` with `taxilane build run --`
