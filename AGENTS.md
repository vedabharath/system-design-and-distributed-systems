# System Design & Distributed Systems - Command Center

## Quick Reference

| Command | Purpose | Instructions |
|---------|---------|--------------|
| `/document` | Document interview Q&A | [→ document.md](.agents/document.md) |
| `/design` | Create system design (HLD + LLD + code) | [→ design.md](.agents/design.md) |
| `/explain` | Explain code or concepts | [→ explain.md](.agents/explain.md) |
| `/review` | Architecture review | [→ review.md](.agents/review.md) |
| `/connect` | Link concepts to implementations | [→ connect.md](.agents/connect.md) |
| `/list` | Browse project contents | [→ list.md](.agents/list.md) |

---

## Command Routing

When a command is invoked, read the corresponding instruction file from `.agents/` folder and follow those instructions.

## Project Structure

```
system-design-and-distributed-systems/
├── AGENTS.md                    # This file - command router
├── .agents/                     # Command instruction files
│   ├── document.md              # /document command
│   ├── design.md                # /design command
│   ├── explain.md               # /explain command
│   ├── review.md                # /review command
│   ├── connect.md               # /connect command
│   └── list.md                  # /list command
├── interview-prep/              # Q&A documentation
├── system-design/               # Design documents
├── implementations/             # Working code
├── reusable-components/         # Shared libraries
└── diagrams/                    # Architecture diagrams
```

## Tags

`#distributed` `#concurrency` `#database` `#caching` `#messaging` `#api-design` `#scalability` `#reliability` `#security`
