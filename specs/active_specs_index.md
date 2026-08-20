# Active Specifications Index

This index lists all functional and technical specifications for the Lovyn project. AI agents and developers must consult this index to trace current plans and progress.

---

## 🚦 Status Guide

- `Proposed`: Specification draft written and awaiting review. No implementation should be started.
- `Under Development`: Design approved, code changes are actively being made.
- `Completed`: Code completed, successfully tested, and merged.

---

## 📑 Specifications Registry

| Spec Name | Target Feature/Fix | Status | Created Date | Last Updated |
| :--- | :--- | :--- | :--- | :--- |
| [chatscreen_performance.md](file:///home/joseti/StudioProjects/lovyn/specs/chatscreen_performance.md) | Optimize ChatScreen performance | `Completed` | 2026-06-09 | 2026-06-09 |
| [agent_core_rules.md](file:///home/joseti/StudioProjects/lovyn/specs/agent_core_rules.md) | Core immutables rules for AI agents | `Under Development` | 2026-06-10 | 2026-06-10 |
| [coding_standards.md](file:///home/joseti/StudioProjects/lovyn/specs/coding_standards.md) | Kotlin/Compose coding conventions | `Under Development` | 2026-06-10 | 2026-06-10 |
| [testing_policy.md](file:///home/joseti/StudioProjects/lovyn/specs/testing_policy.md) | Testing requirements and conventions | `Under Development` | 2026-06-10 | 2026-06-10 |
| [database_policy.md](file:///home/joseti/StudioProjects/lovyn/specs/database_policy.md) | Database integrity and migration rules | `Under Development` | 2026-06-10 | 2026-06-10 |
| [chat_screen_tests.md](file:///home/joseti/StudioProjects/lovyn/specs/chat_screen_tests.md) | Unit tests for ChatViewModel message operations | `Completed` | 2026-06-10 | 2026-06-10 |
| [map_tests.md](file:///home/joseti/StudioProjects/lovyn/specs/map_tests.md) | Unit tests for map feature (LocationUtils, MapViewModel) | `Completed` | 2026-06-10 | 2026-06-10 |
| [003-whatsapp-like-chat](file:///home/joseti/StudioProjects/lovyn/specs/003-whatsapp-like-chat/spec.md) | WhatsApp-like Chat Foundation | `Completed` | 2026-06-11 | 2026-06-12 |

---

## 🆕 How to Register a New Spec

1. Create a new markdown file in the `specs/` directory using the name format: `specs/[short_feature_name].md`.
2. Follow the formatting defined in [template.md](file:///home/joseti/StudioProjects/lovyn/specs/template.md).
3. Add a new row to the table above with status `Proposed` or `Under Development` and update links.
