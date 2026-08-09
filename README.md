# Project Sid Society

**Current version:** 0.2.1

A playable MVP inspired by Project Sid, built for **Minecraft 1.20.1 + Forge 47.4.22 + Java 17**.

This mod turns vanilla villagers into persistent agents in a small society. It does not attempt to reproduce the original project's scale of 500 or 1,000 agents. Version 0.2.1 focuses on a small, observable, testable laboratory inside Minecraft, with autonomous tax proposals and hardened persistence and server execution.

## What already works

- Persistent agents registered by UUID in the world's `SavedData`.
- Names, personalities, goals, and social roles.
- Farmer, miner, builder, trader, guard, explorer, priest, and organizer roles.
- Personality-based role selection with a deterministic fallback.
- Periodic decisions in `ServerTickEvent`.
- World navigation.
- Harvesting mature crops.
- Simple nearby coal and iron mining.
- Torch construction.
- Positive relationships between nearby agents.
- Virtual taxation and a shared community treasury.
- Autonomous tax-change proposals.
- Deterministic majority voting among agents.
- A persistent constitution that operators can modify.
- Persistent cultural memes.
- Fictional Spaghetti faith and agent conversions.
- Important event broadcasts in chat.
- Optional asynchronous OpenAI-compatible LLM planner.
- A local fallback that works without an API, token, or internet connection.
- 13 JUnit tests for the social core and 3 Forge GameTests.

## Building

```bash
cd /home/mello/project-sid-mod
./gradlew test
./gradlew build
```

The artifact is written to:

```text
build/libs/projectsid-0.2.1.jar
```

To test with the development client:

```bash
./gradlew runClient
```

To run the Forge GameTests:

```bash
./gradlew runGameTestServer
```

## In-game usage

Install Forge 1.20.1 on the client or server and copy the jar to the `mods` folder.

Then, with operator permission:

```text
/sid seed
/sid start
/sid status
/sid list
/sid constitution
/sid governance
```

Additional administrative commands:

```text
/sid spawn Ada MINER
/sid tax set 10
/sid propose tax 25
/sid meme harvest festival
/sid convert Ada
/sid stop
/sid clear
```

`/sid seed` creates an initial village with eight agents, one for each main role, and starts the society. Social state is global and authoritative in the Overworld. The command does not duplicate an already seeded society, so `/sid clear` is required before seeding again. Villagers use the following name format:

```text
Name | Role
```

The simulation makes a decision every 100 ticks, approximately every five seconds. Every 600 ticks, approximately every 30 seconds, organizers can propose a tax change based on the shared treasury. Other agents vote deterministically according to their roles, and a strict majority approves or rejects the proposal. Taxation is still virtual in this version, calculated from a conceptual base of 100 units per agent, without persistent balances or an inventory-based market. The treasury, active proposals, and votes are saved to the world; legacy saves and future schemas receive safe handling.

## Optional LLM planner

By default, the mod uses the deterministic fallback and makes no external requests. To enable the remote planner, edit the generated file:

```text
config/projectsid-common.toml
```

Change it to:

```toml
[llm]
enabled = true
endpoint = "http://127.0.0.1:11434/v1/chat/completions"
model = "llama3.1:8b"
timeoutMs = 5000
```

The endpoint must accept the `/v1/chat/completions` format. If a token is required, it is read only from the `SID_API_KEY` environment variable. It is not saved in the repository, configuration file, or world.

The planner requests only a structured decision:

```text
ROLE=...
GOAL=...
SAY=...
MEME=...
PREACH=true|false
```

Responses arrive outside the server thread and are applied on the next tick. The planner limits pending requests to 32 so that a larger society cannot block or overload the server.

## Architecture

```text
Forge ServerTickEvent
        |
        v
SidAgentManager
        |
        +-- limited world perception
        +-- role-based decisions and actions
        +-- relationships and culture
        +-- taxation and treasury
        +-- assemblies, proposals, and voting
        +-- local or remote planner
        |
        v
SidSavedData -> SocietyState -> AgentProfile
```

The core in `dev.gnustella.projectsid.sim` does not depend on Minecraft classes. This makes it possible to test taxation, roles, memes, and conversion rules with JUnit. The `world` layer connects those rules to villagers, blocks, navigation, and NBT persistence.

## Known limitations

This is an MVP, not a complete reproduction of Project Sid.

- Vanilla villagers are used as agent bodies; there is no custom entity yet.
- Perception is limited to nearby blocks and entities, with no multimodal vision.
- Trade is represented by virtual events, not an economy with inventories, balances, and prices.
- Tax proposals and votes are autonomous, but the textual constitution is still derived from the approved tax rate.
- The LLM planner does not maintain a long conversation window yet.
- There is no graphical interface for inspecting memory and relationships.
- This version is intended for a few agents or a small village.
- Emergent behavior is not guaranteed and should be measured through logs and saved state.

Natural next steps include real inventories, prices and a market, summarized episodic memory, structured environmental observation, multiple villages, conflicts, and a custom entity with its own animations.
