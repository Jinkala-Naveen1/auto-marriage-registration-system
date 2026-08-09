# ai-sdlc/templates/init/

Greenfield scaffolds for `/sdlc.init`. Replace placeholders:

| Placeholder | Meaning |
|-------------|---------|
| `{{SERVICE}}` | Service slug / artifactId (e.g. `discount-management`) |
| `{{SERVICE_PASCAL}}` | PascalCase app class prefix (e.g. `DiscountManagement`) |
| `{{GROUP_ID}}` | Maven groupId |
| `{{PACKAGE}}` | Java package root |
| `{{PACKAGE_PATH}}` | Package as path (`go/next/orbit/...`) |
| `{{JAVA_VERSION}}` | e.g. `21` |
| `{{SPRING_BOOT_VERSION}}` | e.g. `3.5.12` |
| `{{PORT}}` | Server port |
| `{{CONTEXT_PATH}}` | Gateway prefix (documented in context) |
| `{{TICKET}}` | Tracking ticket |
| `{{CODEOWNERS}}` | CODEOWNERS body lines |

## Layout

```
init/
├── README.md                 ← this file
├── pom.xml.tmpl
├── Dockerfile.tmpl
├── ci.Jenkinsfile.tmpl       ← org `MavenDockerPublish` (same as discount-management)
├── CODEOWNERS.tmpl
├── application.properties.tmpl
├── Application.java.tmpl
├── HealthController.java.tmpl
├── HealthControllerTest.java.tmpl
├── context.md.tmpl
├── README.md.tmpl            ← root README Local setup seed
└── helm-chart/
    ├── Chart.yaml.tmpl
    ├── values.yaml.tmpl
    └── templates/.gitkeep
```

`ci.yaml` is **not** part of init (Rose version file is env-specific; create later if needed).

Copy Flyway as `src/main/resources/db/migration/.gitkeep`. Docs folders: create with `.gitkeep` per `ai-sdlc/commands/init.md`.
