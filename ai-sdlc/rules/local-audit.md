# Rule: Local session audit

Tool-agnostic audit trail for agent sessions. **Enabled by default.** Files live only under `local/` (gitignored) — never commit or push them unless the user explicitly asks.

Legacy single file `local/ai-sdlc-audit.md` may remain for history; **new** sessions use `local/audit/<YYYYMMDD-HHMMSS>-<session-label>.md`.

## Dual trigger (when to append)

Append **after** the turn finishes (success, partial, blocked, or failed) when either:

1. **Harness command / prompt:** user invoked `/sdlc.*` or `/workflows.*`, or asked to follow `ai-sdlc/commands/*.md` / `ai-sdlc/workflows/*.md` — always append (including blocked / no tools).
2. **Any other turn (C1):** the turn used **tools** or **edited files** — append. Pure Q&A with no tools and no file edits → skip.

If audit is **disabled** for this chat (in-memory only), do not append.

## Session bootstrap (once per chat)

On the **first** turn that would write an audit entry:

1. Inform (do **not** wait): *Local audit is on for this chat. Say `disable audit` or `no audit` to turn it off for this session.*
2. Ask once for a **session label**. If missing/skip → use `untitled`.
3. Create **one** file for the chat: `local/audit/<YYYYMMDD-HHMMSS>-<session-label>.md`  
   - Timestamp = host **local** timezone, frozen at file creation.  
   - Sanitize label: lowercase; spaces → `-`; keep only `[a-z0-9._-]`; truncate to **20** characters; if empty after sanitize → `untitled`.  
   - Seed from [`ai-sdlc/templates/local-audit.md`](../templates/local-audit.md).
4. Remember the file path **in-memory** for this chat only. Later entries **append** to the same file (do not create a new file per command).

Also honor mid-session phrases `disable audit` / `no audit` (disable for remainder of chat; in-memory only — lost on new chat). Re-enable only if the user explicitly asks to enable audit again.

## Entry fields (compact)

| Field | Content |
|-------|---------|
| **When** | ISO-8601 local timestamp |
| **User asked** | Compact paraphrase or short quote of the user request |
| **Command** | `/sdlc.*` / `/workflows.*` + args, or `n/a` for non-harness turns |
| **Status** | `completed` · `blocked` · `partial` · `failed` · `skipped` |
| **Files** | Paths created/updated/deleted (accurate; do not invent). `N/A` if none |
| **Notes** | One line: review-gate score, hard stop, or key outcome |

Use sequential **Entry N** numbers within the file. Do not rewrite earlier entries except to fix a clear factual error in the latest entry from the same turn.

## Adapters

Cursor / Copilot wrappers stay thin: point here. Do not duplicate this policy in adapters.
