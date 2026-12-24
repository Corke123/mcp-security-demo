# MCP Security Demo

Live demo for the talk **Securing the Model Context Protocol with OAuth 2.1**.

An AI agent connects to a conference schedule over MCP. It can read the talks with a basic token. When it tries to rate
a talk or post a comment, the server asks for more permission, and the user approves it in the browser. This is called
step-up authorization.

The repository has two Spring Boot applications:

| Application      | OAuth 2.1 role       | URL                                                   | Database                  |
|------------------|----------------------|-------------------------------------------------------|---------------------------|
| `auth-server`    | Authorization server | http://localhost:9000                                 | `authdb`, port 5433       |
| `conference-app` | Resource server      | http://localhost:8080/mcp (MCP server, needs a token) | `conferencedb`, port 5432 |
|                  |                      | http://localhost:8080/talks (web page, public)        |                           |

The MCP client, such as Claude Code or MCP Inspector, is the OAuth client.

## 1. Run the demo

You need:

- Java 25
- Docker
- `curl` and `jq`, for the command line walkthrough
- Node.js, only if you want to use MCP Inspector

Ports 5432, 5433, 8080 and 9000 must be free. Maven is not needed, because the repository includes the Maven wrapper.

Run all commands from the root of the repository.

**1. Get the code**

```bash
git clone https://github.com/Corke123/mcp-security-demo.git
cd mcp-security-demo
```

**2. Start the databases**

```bash
docker compose up -d
```

**3. Start the authorization server**

```bash
./mvnw -pl auth-server spring-boot:run
```

Wait for `Started AuthServerApplication`.

**4. Start the conference app, in a second terminal**

```bash
./mvnw -pl conference-app spring-boot:run
```

Wait for `Started ConferenceAppApplication`.

> The order does not matter. `conference-app` reads the authorization server metadata when it receives the first token,
> not when it starts. If `auth-server` is not running at that moment, the call fails with `500`. Start `auth-server` and
> try again.

## 2. Users, scopes and tools

The authorization server has three demo users. The password is the same as the username.

| User    | Password | Roles               | Scopes the user may approve                         |
|---------|----------|---------------------|-----------------------------------------------------|
| `marko` | `marko`  | Attendee            | `schedule:read`, `feedback:write`                   |
| `ana`   | `ana`    | Attendee            | `schedule:read`, `feedback:write`                   |
| `admin` | `admin`  | Attendee, Organizer | `schedule:read`, `feedback:write`, `admin:moderate` |

Each MCP tool needs one scope:

| Scope            | Tools                                                              |
|------------------|--------------------------------------------------------------------|
| `schedule:read`  | `list_talks`, `get_talk_details`                                   |
| `feedback:write` | `post_comment`, `rate_talk`, `get_my_ratings`, `delete_my_comment` |
| `admin:moderate` | `delete_any_comment`                                               |

Two different checks use these tables:

- **The authorization server checks the user.** If the client asks for a scope that the user's role does not allow, the
  server answers `invalid_scope` and does not show the consent screen. A client that asks for no scope also gets
  `invalid_scope`, so no client can get a token that the user did not approve.
- **The MCP server checks the token.** If the token does not have the scope that the tool needs, the server answers
  `403`
  with `insufficient_scope` and lists the scopes that a new token must have. The client can then ask the user to approve
  them.

## 3. Connect an MCP client

The two clients below identify themselves to the authorization server in different ways:

| Client        | Client ID                                             | How the server knows the client                                                                                   |
|---------------|-------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------|
| Claude Code   | `https://claude.ai/oauth/claude-code-client-metadata` | Client ID Metadata Document (CIMD): the client ID is a URL, and the server downloads the client's details from it |
| MCP Inspector | `mcp-inspector`                                       | Registered in advance, when `auth-server` starts                                                                  |

### Claude Code

Add the MCP server, then log in:

```bash
claude mcp add --transport http conference-app http://localhost:8080/mcp
claude mcp login conference-app
```

The login opens a browser. Sign in as one of the demo users and approve `schedule:read`. There is no client ID to
configure. Claude Code finds the scope in the metadata of the MCP server (section 4, step 2). The token gets
`schedule:read` only.

The authorization server remembers what each user approved. The consent screen appears again only when the client asks
for a new scope.

Check the connection:

```bash
claude mcp list
```

```text
conference-app: http://localhost:8080/mcp (HTTP) - ✔ Connected
```

> Claude Code's token is valid for 5 minutes, and it gets no refresh token. After that, the status changes to
> `Needs authentication`. Run `claude mcp login conference-app` again, and do it just before the demo starts.

This is the document that `auth-server` downloads, so it needs internet access during the login:

```bash
curl -s https://claude.ai/oauth/claude-code-client-metadata | jq
```

```json
{
  "client_id": "https://claude.ai/oauth/claude-code-client-metadata",
  "client_name": "Claude Code",
  "client_uri": "https://claude.ai",
  "redirect_uris": [
    "http://localhost/callback",
    "http://127.0.0.1/callback"
  ],
  "grant_types": [
    "authorization_code",
    "refresh_token"
  ],
  "response_types": [
    "code"
  ],
  "application_type": "native",
  "token_endpoint_auth_method": "none"
}
```

### MCP Inspector

Add the server to the Inspector, then start it:

```bash
npx @modelcontextprotocol/inspector --cli --method servers/add --server conference-app --transport http --server-url http://localhost:8080/mcp --protocol-era modern
npx @modelcontextprotocol/inspector
```

`--protocol-era modern` is required. The Inspector uses the older `initialize` handshake by default, and this server
accepts only the stateless `2026-07-28` protocol.

In the web page that opens:

1. On the `conference-app` card, open **Settings**, then **OAuth Settings**.
2. Set **Client ID** to `mcp-inspector`. Leave the other fields empty.
3. Close the settings and turn on the switch on the card.
4. Sign in as one of the demo users and approve `schedule:read`.

The card shows **Connected** and **MCP 2026-07-28**.

Use the address `http://127.0.0.1:6274`, not `http://localhost:6274`. The redirect URI is registered with `127.0.0.1`,
and it must match exactly.

## 4. The same flow with curl

This section does by hand what an MCP client does for you. Use one terminal for all steps, because later steps use
variables from earlier ones.

**1. Call the MCP server without a token**

```bash
curl -si -X POST http://localhost:8080/mcp | grep -iE '^(HTTP|WWW-Authenticate)'
```

```text
HTTP/1.1 401
WWW-Authenticate: Bearer resource_metadata=http://localhost:8080/.well-known/oauth-protected-resource/mcp
```

The `401` tells the client where to find the Protected Resource Metadata.

**2. Read the Protected Resource Metadata**

```bash
curl -s http://localhost:8080/.well-known/oauth-protected-resource/mcp | jq '{resource, authorization_servers, scopes_supported}'
```

```json
{
  "resource": "http://localhost:8080/mcp",
  "authorization_servers": [
    "http://localhost:9000"
  ],
  "scopes_supported": [
    "schedule:read"
  ]
}
```

Now the client knows which authorization server to use and which scope to ask for at the first login. The other scopes
are not listed here. The client learns about them from the `403` answer, when a tool needs one.

**3. Read the authorization server metadata**

```bash
curl -s http://localhost:9000/.well-known/oauth-authorization-server | jq '{issuer, authorization_endpoint, token_endpoint, code_challenge_methods_supported, client_id_metadata_document_supported}'
```

```json
{
  "issuer": "http://localhost:9000",
  "authorization_endpoint": "http://localhost:9000/oauth2/authorize",
  "token_endpoint": "http://localhost:9000/oauth2/token",
  "code_challenge_methods_supported": [
    "S256"
  ],
  "client_id_metadata_document_supported": true
}
```

**4. Create the PKCE values and the login URL**

```bash
SCOPE="schedule:read"
RESOURCE="http://localhost:8080/mcp"
REDIRECT_URI="http://127.0.0.1:6274/oauth/callback"
```

```bash
VERIFIER=$(openssl rand -base64 32 | tr '+/' '-_' | tr -d '=')
CHALLENGE=$(printf '%s' "$VERIFIER" | openssl dgst -sha256 -binary | openssl base64 | tr '+/' '-_' | tr -d '=')
echo "http://localhost:9000/oauth2/authorize?response_type=code&client_id=mcp-inspector&redirect_uri=$REDIRECT_URI&scope=$SCOPE&resource=$RESOURCE&code_challenge=$CHALLENGE&code_challenge_method=S256"
```

Stop MCP Inspector if it is running, because it listens on the redirect address and would use the code itself. Then open
the URL in a browser, sign in as `marko` and approve the scope.

The browser then shows a connection error. This is expected, because nothing listens on that address. Copy the whole
link from the address bar, run this command and paste the link when it asks:

```bash
printf 'Paste the link: ' && read -r LINK && CODE=$(printf '%s' "$LINK" | sed -nE 's/.*[?&]code=([^&]+).*/\1/p') && echo "CODE=$CODE"
```

**5. Exchange the code for a token**

```bash
TOKEN=$(curl -s http://localhost:9000/oauth2/token \
  -d grant_type=authorization_code \
  -d client_id=mcp-inspector \
  -d redirect_uri="$REDIRECT_URI" \
  -d resource="$RESOURCE" \
  -d code_verifier="$VERIFIER" \
  -d code="$CODE" | jq -r .access_token)
```

There is no client secret. The `code_verifier` proves that this is the client that started the login. The code works
once and expires after 5 minutes.

**6. Look inside the token**

```bash
echo "$TOKEN" | jq -R 'split(".")[:2][] | gsub("-"; "+") | gsub("_"; "/") | @base64d | fromjson'
```

```json
{
  "kid": "309e6702-0658-4cdc-9c74-62010ac3b637",
  "alg": "RS256"
}
{
  "sub": "marko",
  "aud": "http://localhost:8080/mcp",
  "nbf": 1798038587,
  "scope": [
    "schedule:read"
  ],
  "iss": "http://localhost:9000",
  "exp": 1798042187,
  "iat": 1798038587,
  "jti": "a5c4b823-4c9e-4b73-9ab1-09e34ae954fa"
}
```

The first part is the header and the second part is the claims. `aud` is the MCP server from the `resource` parameter.
`scope` is what the user approved.

**7. Call a tool**

```bash
curl -s http://localhost:8080/mcp \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -H "MCP-Protocol-Version: 2026-07-28" \
  -H "Mcp-Method: tools/call" \
  -H "Mcp-Name: list_talks" \
  -d '{
    "jsonrpc": "2.0",
    "id": 1,
    "method": "tools/call",
    "params": {
      "name": "list_talks",
      "arguments": {},
      "_meta": {
        "io.modelcontextprotocol/protocolVersion": "2026-07-28",
        "io.modelcontextprotocol/clientCapabilities": {}
      }
    }
  }' | jq
```

```json
{
  "jsonrpc": "2.0",
  "id": 1,
  "result": {
    "content": [
      {
        "type": "text",
        "text": "[{\"id\":\"11111111-1111-4111-8111-111111111111\",\"title\":\"Dockyard Fail Compilation\",\"speaker\":\"Lazarela Antonijevic\",\"timeSlot\":\"09:40 - 10:10\",\"description\":\"Ko radi taj i grijesi, pa tako i mi. U posljednje vrijeme kako se dosta radilo na Dockyard-u (refaktorisanje, spajanje aplikacija, novi feature-i, itd.) desavalo se nekoliko puta da release na produkciju ne prodje onako kako je zamisljeno odnosno da aplikacija prestane da radi. Ova prezentacija je bas o tim greskama, sta je poslo po zlu, kako smo reagovali i sta smo iz toga naucili.\"},{\"id\":\"22222222-2222-4222-8222-222222222222\",\"title\":\"Securing the Model Context Protocol with OAuth 2.1\",\"speaker\":\"Bojan Coric\",\"timeSlot\":\"10:10 - 10:40\",\"description\":\"The Model Context Protocol (MCP) has rapidly become the standard interface for connecting AI agents to external tools and enterprise data. But as teams move from local prototypes to remote, multi-user MCP servers, traditional authentication assumptions break down. In this 30-minute technical talk, we will unpack how MCP works under the hood, trace how its security specification evolved into the stateless 2026 standard, and compare traditional web app OAuth with MCP's dynamic OAuth 2.1 flow.\"},{\"id\":\"33333333-3333-4333-8333-333333333333\",\"title\":\"When the OS Uses Your App: AI Agents on Mobile apps\",\"speaker\":\"Srdjan Djuric\",\"timeSlot\":\"10:55 - 11:25\",\"description\":\"Siri and Gemini are learning to use apps on behalf of the user. There are two ways they do it: the app offers functions the AI can call, like an API (Android AppFunctions, iOS App Intents), or the AI uses the app's screen like a person would (Android Computer Control). We'll look at how both work under the hood, step by step, which AI concepts power them, where iOS and Android stand today, and what Apple's and Google's rules allow.\"},{\"id\":\"44444444-4444-4444-8444-444444444444\",\"title\":\"Kako smo integrisali AI u Dockyard design-development proces\",\"speaker\":\"Jovana Romcevic\",\"timeSlot\":\"11:25 - 11:55\",\"description\":\"Kroz development novog modula u sklopu Dockyard-a, Feedback cemo vidjeti na kojim mjestima je AI integracija (Claude) imala smisla i kako smo to uradili. Fokus ove prezentacije je na dijelu procesa od stakeholder requirement liste, preko dizajna i specifikacija za developere. Prezentacija se najvise bavi saradnjom i komunikacijom izmedju dizajnera i developera.\"},{\"id\":\"55555555-5555-4555-8555-555555555555\",\"title\":\"Beyond Coding Assistants: Enter the Agent Swarm\",\"speaker\":\"Nemanja Maric\",\"timeSlot\":\"13:00 - 13:30\",\"description\":\"AI is evolving beyond individual coding assistants. Discover how autonomous AI agents collaborate, delegate tasks, work in parallel, and collectively analyze, design, develop, review, and test software, transforming the way we build software.\"},{\"id\":\"66666666-6666-4666-8666-666666666666\",\"title\":\"Što me nije ubilo na projektu, zakon je koji ima ime :)\",\"speaker\":\"Marija Sobot Babic\",\"timeSlot\":\"13:30 - 14:00\",\"description\":\"Skoro svaki problem koji sretnemo na poslu ima ime, a neki je čak i poznat ili manje poznat zakon u softverskom inženjeringu. Kratka tura kroz zakone softverskog inženjerstva, po osvrtu na knjigu dr Milana Milanovića.\"}]"
      }
    ],
    "isError": false,
    "resultType": "complete",
    "_meta": {
      "io.modelcontextprotocol/serverInfo": {
        "name": "conference-mcp-server",
        "version": "1.0.0"
      }
    }
  }
}
```

There was no `initialize` call and there is no session ID. Every request carries its own token and protocol version.
This is the stateless protocol.

If the command prints nothing, the token is missing or expired: the server answered `401` with an empty body. Repeat
steps 4 and 5.

## 5. Audience binding

A valid token for one server must not work on another server. This section uses the same terminal as section 4. It gets
a token from the same authorization server, for the same user and scope, but for a different MCP server.

**1. Get a token for another server**

```bash
RESOURCE="http://localhost:8181/mcp"
```

Nothing has to run on port 8181. Now repeat these parts of section 4:

- Step 4, from `VERIFIER=...`: open the new URL and paste the link.
- Step 5: exchange the code for a token.

**2. Check the audience**

```bash
echo "$TOKEN" | jq -R 'split(".")[1] | gsub("-"; "+") | gsub("_"; "/") | @base64d | fromjson | .aud'
```

```text
"http://localhost:8181/mcp"
```

**3. Send the token to the conference app**

```bash
curl -si -X POST http://localhost:8080/mcp -H "Authorization: Bearer $TOKEN" | grep -iE '^(HTTP|WWW-Authenticate)'
```

```text
HTTP/1.1 401
WWW-Authenticate: Bearer error="invalid_token", error_description="An error occurred while attempting to decode the Jwt: The aud claim is not valid", error_uri="https://tools.ietf.org/html/rfc6750#section-3.1", resource_metadata=http://localhost:8080/.well-known/oauth-protected-resource/mcp
```

The signature, the issuer and the expiry time are all correct. The server rejects the token only because `aud` is not
its own address. If another MCP server receives your token, it cannot use it here.

To get a token that works again, set the resource back and repeat steps 4 and 5 of section 4:

```bash
RESOURCE="http://localhost:8080/mcp"
```
