# Template: Low-level design (LLD)

## 1. Purpose

### Objective

## 2. References

| Artefact | Path |
|----------|------|
| HLD | |
| Database design | |
| OpenAPI (public and/or internal) | `docs/contracts/apis/public/API_Spec.yaml` · `docs/contracts/apis/internal/API_Spec.yaml` (only if needed) |
| Event spec | |
| Error catalog | |

## 3. Service Design

### Internal components

(mermaid)

## 4. Synchronous Processing

### Create / Update

### Retrieve

## 5. Asynchronous Processing

### Downstream provisioning

### External identifier processing (if any)

## 6. State Management

### Business lifecycle

### Provisioning lifecycle

### Runtime-derived statuses

(document any status computed on read, not persisted)

## 7. Failure Handling

### Retry Strategy

## 8. Audit & observability

(document whether audit is local tables vs external framework via events)

## 9. Design Decisions

## 10. Future Extensibility
