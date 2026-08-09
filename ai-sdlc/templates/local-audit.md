# AI-SDLC session audit

> **Local only** — under `local/audit/` (gitignored). Do not commit unless the user explicitly asks.  
> **Policy:** `ai-sdlc/rules/local-audit.md`  
> **Maintained by:** Agent (append-only).

---

## Session

| Property | Value |
|----------|-------|
| Label | `<session-label>` |
| Started | `<YYYY-MM-DDTHH:MM:SS±offset>` |
| Audit file | `local/audit/<YYYYMMDD-HHMMSS>-<session-label>.md` |
| Audit | enabled |

---

## Entries

### Entry 1 — `<YYYY-MM-DD HH:MM>`

| Field | Value |
|-------|-------|
| **When** | `<ISO-8601>` |
| **User asked** | `<compact>` |
| **Command** | `< /sdlc.* \| /workflows.* \| n/a >` |
| **Status** | `completed` \| `blocked` \| `partial` \| `failed` \| `skipped` |
| **Files** | `<paths or N/A>` |
| **Notes** | `<one line>` |
