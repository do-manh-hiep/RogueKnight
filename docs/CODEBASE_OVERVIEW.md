# RogueKnight — Codebase Overview

> Phạm vi: inventory và trace source trên branch refactor/architecture-cleanup-7119.
> Đây là tài liệu onboarding ngắn; báo cáo audit đầy đủ nằm tại [COGNITIVE_COMPLEXITY_AUDIT.md](COGNITIVE_COMPLEXITY_AUDIT.md).

## 1. Baseline và cấu trúc module

- Java Temurin 21, libGDX 1.13.1, LWJGL3, Gradle Wrapper 9.8.0, JUnit Jupiter 5.10.0, Gson 2.13.2.
- Gradle modules: logic, core, lwjgl3.
- Dependency direction: lwjgl3 → core → logic.

```mermaid
flowchart TB
    Lwjgl3["lwjgl3: Desktop launcher / window"]
    Core["core: Main, input, view, rendering"]
    Logic["logic: Battle rules, state, turns, AI, data"]
    Assets["assets: Images, fonts, audio"]
    Lwjgl3 --> Core
    Core --> Logic
    Core -. loads .-> Assets
```

| Module | Trách nhiệm | Boundary cần giữ |
|---|---|---|
| logic | Domain state, Board, rules/validation, Action resolution, turn lifecycle, Enemy AI/policies, data | Pure Java; không import libGDX; không biết pixel/input/render |
| core | Desktop game flow, input adapter, snapshots/events, presentation playback, renderer | Gửi request và hiển thị kết quả từ logic; không tự định nghĩa luật |
| lwjgl3 | Desktop launcher và backend/window configuration | Chỉ khởi chạy core |
| assets | Tài nguyên hình ảnh/font/âm thanh | Không chứa gameplay rules |

## 2. Ownership

- BattleState là authoritative gameplay aggregate.
- Board là nguồn vị trí/occupancy duy nhất; PieceState không giữ position mutable.
- BattleController điều phối lifecycle; ActionResolver chỉ áp dụng action đã validate.
- EnemyPolicy đọc StateView và trả EnemyDecision; không mutate state.
- BattlePresentationModel là projection hiển thị được bootstrap từ snapshot rồi replay events. Không dùng nó để validate hoặc quyết định luật.
- DEC-15 chọn Composition + Type Object + Strategy; xem docs/decisions/DEC-15-composition-strategy-type-object.md.

## 3. Flow summary

Player action: InputHandler → Adapter → BattleController → KnightRules → ActionResolver → terminal check → Turn+1 → EnemyTurnRunner → Adapter result → event playback.

Enemy phase: snapshot due IDs một lần → đọc lại state theo ID → ActorActivated → EnemyPolicy → EnemyRules validation → ActionResolver → terminal check → schedule update → next activation.

Invalid player request phải bị từ chối trước Resolver, không mutation và không events.

## 4. Audit và decision records

- Audit chi tiết, file-level decision cho 59 production + 37 test Java files: [COGNITIVE_COMPLEXITY_AUDIT.md](COGNITIVE_COMPLEXITY_AUDIT.md).
- State ownership/request-result contract: [DEC-04](decisions/DEC-04-state-ownership-and-contracts.md).
- Composition/Type Object/Strategy: [DEC-15](decisions/DEC-15-composition-strategy-type-object.md).
- Các DEC khác được giữ trong docs/decisions.
