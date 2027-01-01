# Agent control (MCP)

Telik has an MCP server. An AI agent on a computer in the same network uses it. Examples of agents: Claude Code
and other MCP clients. The agent reads the TV screen, opens apps and presses keys. The server is in Telik. You install nothing on the TV, and the agent does
not need adb.

## Turn it on

1. Turn on accessibility access for Telik, as for the iPhone remote.
2. For the `media` tool, allow notification access for Telik (Settings > Apps > Special app access).
3. In Telik, open **Settings > Remote** and turn on **Control by AI agents**. The server is off by default.
4. Telik shows the token and the command for the computer, for example:

   ```sh
   claude mcp add --transport http telik http://192.168.0.13:8766/mcp --header "Authorization: Bearer <token>"
   ```

5. **New token** makes a new token. The old token then stops working.

Other MCP clients use the same address with the transport "Streamable HTTP" and the header
`Authorization: Bearer <token>`.

### Keep the token out of files

With a secret store, write a reference in `.mcp.json`. Claude Code reads `${VAR}` from the environment:

```json
{"mcpServers": {"telik": {"type": "http", "url": "http://192.168.0.13:8766/mcp",
  "headers": {"Authorization": "Bearer ${TELIK_MCP_TOKEN}"}}}}
```

A developer with adb can set the token from the computer, so that nobody types it:

```sh
adb shell am broadcast -n dev.telik.tv/io.github.henry753951.airplayremote.SettingsReceiver \
  -a io.github.henry753951.airplayremote.SET_MCP_TOKEN --es token "$TELIK_MCP_TOKEN"
adb shell am broadcast -n dev.telik.tv/io.github.henry753951.airplayremote.SettingsReceiver \
  -a io.github.henry753951.airplayremote.SET_SETTING --es key mcp_enabled --es value true
```

The token has 20 to 128 characters: letters, digits, `_` and `-`. Only adb can send these broadcasts.

## Claude on the phone and on the web (claude.ai)

claude.ai connects to a connector from the Anthropic cloud, not from your phone. So the TV needs a public HTTPS
address. Telik runs a Cloudflare Tunnel for it. Telik includes `cloudflared`, so you install nothing on the TV.

You need a Cloudflare account and a domain on Cloudflare.

1. In the Cloudflare dashboard, open **Networking > Tunnels** and create a tunnel, for example `telik-tv`.
2. On the **Routes** tab of the tunnel, add a published application: a hostname such as `tv.example.com`, service
   `http://localhost:8766`.
3. Copy the token of the tunnel. It is in the install command, after `--token`.
4. In Telik, turn on **Control by AI agents**, then **Access from claude.ai**.
5. Select **Tunnel token**. Scan the QR code with a phone in the same network, paste the token and select **Save**.
   The code of the QR page works once, for 10 minutes.
6. **Tunnel** shows "Connected" and the address `https://tv.example.com/mcp`.
7. In claude.ai, open **Settings > Connectors > Add custom connector** and enter that address. Select **Connect**.
8. The page shows a code, and the TV asks "Claude wants to control this TV" with the same code. Press OK.
9. The connector also works in the Claude app on the phone.

**Disconnect all agents** removes the access of all OAuth clients. They must connect and get your OK again.

A developer with adb can set the tunnel token from the computer:

```sh
adb shell am broadcast -n dev.telik.tv/io.github.henry753951.airplayremote.SettingsReceiver \
  -a io.github.henry753951.airplayremote.SET_CLOUD_TOKEN --es token "$TELIK_CF_TUNNEL_TOKEN"
```

How it works:

- Requests through the tunnel need an OAuth access token (OAuth 2.1, PKCE S256, dynamic client registration) or the
  agent token. Without a token, `/mcp` answers 401 with the address of the OAuth metadata.
- The redirect addresses must be the Claude callback or a loopback address. Each new client needs an OK on the TV.
- Access tokens live 1 hour, refresh tokens 90 days. Telik keeps only their SHA-256 hashes.
- The setup page is open only on the local network, not through the tunnel.
- Cloudflare bot protection can block some clients by their User-Agent. If claude.ai cannot connect, check the
  security events of the domain in Cloudflare.

## Security

- Off by default. The port 8766 is open only while the setting is on.
- Each request needs the token. Telik compares it in constant time.
- Telik accepts only clients from the local network: private, link-local and loopback addresses.
- Telik refuses requests with an `Origin` header, so a web page cannot control the TV.
- The log has only the method and the tool name. The token, the typed text and the screen text stay out of it.

## Tools

The tools give structured data only. Telik gives no screenshots. Some apps draw their own UI and give no
accessibility tree, for example YouTube and Apple TV. For them, the agent uses deep links, the media session, TV
Provider rows and keys. The `recipe` tool gives the tested steps.

| Tool | Use |
|------|-----|
| `screen` | The current app and activity, and the compact UI tree: `#id role "text" id=viewId [l,t,r,b] flags` |
| `find` | Nodes by text, description or view id |
| `act` | A node action by id: click, focus, scroll, set text, clear |
| `key` | Remote keys: D-pad, OK, Back, Home, media, volume |
| `tap` | Tap or swipe at coordinates |
| `type` | Text into the open text field, with submit |
| `wait` | Wait for a screen change, a new window, or a text |
| `apps`, `app_info` | Apps, versions, deep links, search support, permissions |
| `launch`, `open`, `search` | Open an app, a deep link, an `intent:` URI, or a search |
| `media` | Now playing, and play, pause, seek, skip, next |
| `tv_rows` | Watch Next, preview programs and channels of the TV Provider |
| `recipe` | Tested steps for YouTube, KinoPub and Apple TV |
| `power` | Status, standby (off), on, and the sleep timer (`timer`, `cancel_timer`) |
| `youtube_subscriptions` | The channels whose new videos the YouTube tile shows (`list`, `set`, `add`, `remove`) |
| `debug` | `dumpsys` and `logcat` over the adb port of the TV. Needs network debugging |

The action tools wait until the screen is quiet (300 ms, at most 2 s). Their answer has the screen version `v`
and the current app. The node ids are valid until the next `screen` or `find`.

### Sleep timer

The `power` tool uses the same sleep timer as the Home screen. Example: "turn the TV off in an hour".

| Call | Answer |
|------|--------|
| `{"action": "timer", "minutes": 60}` | `sleep timer: 60 min left` |
| `{"action": "status"}` | `power: on; sleep timer: 47 min left` |
| `{"action": "cancel_timer"}` | `sleep timer: off` |

- `minutes` is from 1 to 480. A new timer replaces the old one.
- The timer starts only while the TV is on. Standby and a restart of the TV end it.
- `off` turns the TV off at once. With `minutes` it gives an error and does nothing.
- One minute before the end, the TV shows a warning. OK on the remote adds 30 minutes.
- The timer needs the same token as all other tools.

### The library: what the user watched

`library` joins all sources in one answer. It does not touch the screen.

| Call | Answer |
|------|--------|
| `{}` | The watched titles, newest first: time, app, title, episode, position, link |
| `{"list": "continue"}` | The unfinished titles |
| `{"list": "new"}` | The next episodes, and the KinoPub series with unwatched episodes |
| `{"list": "suggested"}` | The rows that the apps offer |
| `{"list": "apps", "days": 7}` | The time in each app. Needs usage access |

- `package`, `query`, `days` and `max` limit the answer.
- `library_sync` reads the KinoPub history and series list from the KinoPub app on the TV. It uses the login of the
  app and adds no device to the account. The TV shows KinoPub for some seconds, then Home.
- `library_sync` does not start while something plays. Later calls read only the new part.
- Netflix, Prime Video and YouTube Music give no history. For them, turn on **Watch journal** in the agent settings of
  Telik. It is off by default and starts with the moment you turn it on.
- The library stays on the TV. `{"what": "forget"}` deletes it.

### YouTube subscriptions

The YouTube tile shows the new videos of the channels in this list. Telik reads the public feed of each channel. It
needs no Google account and no API key. With an empty list, the tile shows Continue watching of YouTube.

| Call | Result |
|------|--------|
| `{"action": "set", "channels": "@mkbhd\n@Veritasium"}` | Replaces the list |
| `{"action": "add", "channels": "https://www.youtube.com/channel/UC…"}` | Adds channels |
| `{"action": "remove", "channels": "@mkbhd"}` | Removes channels |
| `{}` | The list, the channels with a known id, and the cached videos |

- A line of `channels` can be a channel link, an `@handle`, a `UC…` id, or a row of `subscriptions.csv` from Google
  Takeout. Telik skips other lines. The list holds at most 200 channels.
- The feeds refresh at once after a change, then at most once every 3 hours when Home opens.
- The same list is on the page `http://<TV address>:8766/youtube`. The page works only from the local network, not
  through the tunnel. It needs no token, so each device on the local network can change the list. A save must come
  from the page itself.

## What each tool needs

| Tool | Needs |
|------|-------|
| `screen`, `find`, `act`, `key`, `tap`, `type`, `wait` | Telik accessibility access |
| `media` | Telik notification access |
| `tv_rows` | The TV listings permission. Apps show only rows that a launcher can read |
| `debug` | Network debugging on the TV and one approval of the Telik adb key |
| `library` | The TV listings permission. `apps` needs usage access |
| `library_sync` | Telik accessibility access and notification access |
| `power` | Telik accessibility access for standby and the sleep timer |
| `apps`, `app_info`, `launch`, `open`, `search`, `recipe`, `youtube_subscriptions` | Nothing more |
