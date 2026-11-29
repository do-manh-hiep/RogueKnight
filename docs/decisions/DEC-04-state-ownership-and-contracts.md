# DEC-04 — State ownership, request/result contracts và package boundary

- **Trạng thái:** Approved — xác nhận của người yêu cầu ngày 27/11/2026; implementation direction được chốt trong audit ngày 29/11/2026.
- **Người xác nhận:** Người yêu cầu trong phiên làm việc.
- **Căn cứ:** RogueKnight TD v0.1 §§3.1–3.4, 4.1–4.3, 4.7–4.8, 6.1, 6.3–6.4; CODEBASE_OVERVIEW.md.
- **Task ảnh hưởng:** CODE-02/03/04/09 và integration tasks dùng battle state/controller.
- **Phạm vi:** Quyền sở hữu mutable gameplay state và ranh giới request/result/options giữa logic, AI và UI. Không thay đổi luật gameplay.

## 1. Câu hỏi cần quyết định

Ai được phép đọc và thay đổi battle state? Caller có được tự định nghĩa API hoặc giữ mutable state để xử lý hành động hay không? Cơ chế Java nào enforce ownership mà không làm phình kiến trúc?

## 2. Phương án được chọn

1. **BattleState là aggregate có thẩm quyền duy nhất** của một trận, sở hữu Board, PieceState, Inventory, globalTurn, phase và result. Không tạo bản mutable gameplay state thứ hai ở UI hoặc AI.
2. **BattleController là public entry point điều phối Player Action và lifecycle.** Caller gửi ActionRequest; Controller kiểm tra phase/result, gọi validation, điều phối Resolver, Turn và Enemy phase.
3. **Rules chỉ query/validate.** KnightRules và EnemyRules đọc state/view, trả validation hoặc legal options; không tự mutate state.
4. **ActionResolver là nơi áp dụng gameplay mutation** cho plan đã validate. ActionPlan/ValidationOutcome là chi tiết nội bộ; caller bên ngoài không tự tạo plan hợp lệ hoặc gọi Resolver để bỏ qua Controller.
5. **AI chỉ đọc read-only state** qua StateView hoặc contract tương đương, trả EnemyDecision/request. AI không giữ BattleState mutable và không trực tiếp apply action.
6. **UI/core chỉ gửi request và tiêu thụ kết quả** qua snapshot bất biến, event có thứ tự và legal options do logic cung cấp. UI không sửa gameplay state, không tự xác nhận legal action và không suy diễn state tương lai.
7. Dùng chung request/result/options/error contract. Request invalid trả lỗi xác định, không gọi Resolver, không thay đổi state và không phát mutation events.
8. Board sở hữu occupancy và map pieceId → Position; PieceState không giữ position mutable. Board bảo vệ bounds/occupancy khi place/move/remove.
9. BattleFactory là nơi khởi tạo state. Snapshot phải detached/immutable; BattlePresentationModel chỉ là projection hiển thị, không phải gameplay authority.

## 3. Cơ chế enforce boundary được chọn

Dùng **Java package boundary + public facade**, không thêm JPMS chỉ cho refactor này.

- Mutable aggregate implementation và mutation collaborators cần truy cập trực tiếp đặt trong package rogueknight.battle.
- BattleState và Board không public; constructor/mutation methods package-private.
- BattleController là public facade. Public construction path nhận immutable setup/snapshot và read-only EnemyPolicy; không nhận/trả BattleState.
- BattleFactory là bootstrap entry point, load/validate data, dựng setup và trả BattleController; không expose mutable state builder.
- EnemyPolicy nhận StateView và trả EnemyDecision. Không expose public EnemyPhase.run(BattleState) hoặc mutation callback.
- BattleSnapshot, StateView, ActionRequest, ActionResult, BattleEvent, legal options và ActionError là public read-only contracts.
- ActionPlan và ValidationOutcome giữ internal trong validate → resolve flow.
- Logic integration tests cần trực tiếp kiểm tra aggregate invariants được đặt trong package rogueknight.battle. Core tests chỉ dùng public Factory/Controller API và immutable contracts.

## 4. Phương án không chọn

- Cho UI hoặc AI giữ/thay đổi BattleState mutable.
- Cho Rules vừa validate vừa tự áp dụng mutation.
- Cho nhiều caller tự định nghĩa request/result/options hoặc tự tạo ActionPlan.
- Cho UI/AI gọi trực tiếp mutation methods của BattleState/Board/PieceState.
- Thêm JPMS/module descriptors trong cùng đợt nếu không có yêu cầu module security độc lập.

## 5. Ranh giới ownership chi tiết

| State | Owner | Quyền sửa |
| --- | --- | --- |
| globalTurn | BattleState | BattleController sau Player Action hợp lệ, non-terminal |
| phase | BattleState | BattleController trong lifecycle |
| result | BattleState | Controller từ ResultEvaluator/terminal flow |
| rocks | Board | Factory khi setup; bất biến trong trận |
| positions | Board | Factory và Resolver khi move/capture/remove |
| pieces | BattleState | Factory và Resolver theo validated plan |
| id, spawnOrder | PieceState | Factory tạo; bất biến khi promotion |
| type, HP, direction | PieceState | Factory/Resolver |
| cycle, nextActivationTurn | PieceState | Factory, Scheduler theo Controller flow; promotion được đặt nguyên tử trong Resolver theo DEC-05 |
| inventory/charges | BattleState/EquipmentState | Factory setup; Resolver khi Equipment Action valid |
| enemy queue | BattleController flow | Tạo mỗi lần Turn+1; snapshot ID một lần, không giữ qua lượt |
| presentation state | BattlePresentationModel | UI playback từ snapshot/events; không ghi ngược domain |

Quyền sửa không đồng nghĩa public setter cho mọi caller. Scheduler có thể tính due IDs và activation order; việc commit thay đổi schedule phải đi qua ownership/lifecycle của Controller theo TD §§4.1–4.2 và 4.8.

## 6. Migration/implementation constraints

1. Giữ BattleState, Board, BattleController và mutation collaborators trong package boundary hiện có; thu hẹp visibility theo call sites thực tế, không thay visibility cơ học.
2. BattleController public API không nhận/trả BattleState hoặc mutable Board.
3. BattleFactory tạo controller từ immutable setup input.
4. Core chỉ dùng BattleController facade, snapshot/request/result/event.
5. Direct-mutation tests ở logic nằm trong package-local fixture; core tests không dựng BattleState.
6. Không thay gameplay rules, AI ranking, event order, scheduler semantics hoặc playback để phục vụ boundary refactor.
7. Không sửa TD v0.1 trong cùng implementation task nếu chưa được yêu cầu; decision record này là nguồn giải thích implementation, sau đó đồng bộ TD khi mở tài liệu.

## 7. Tiêu chí nghiệm thu

- [ ] logic pure Java; core không import/nhận/giữ BattleState hoặc mutable Board.
- [ ] AI/policy chỉ đọc StateView và trả decision/request.
- [ ] Controller là cổng điều phối action/lifecycle được game flow sử dụng.
- [ ] Rules query/validate không mutate state.
- [ ] Resolver chỉ apply plan nội bộ đã validate; caller bên ngoài không bypass Controller.
- [ ] Invalid request giữ nguyên Board, HP, charge, Turn, direction và schedule; không phát mutation events.
- [ ] Snapshot/view detached và immutable; snapshot cũ không đổi khi battle tiếp tục.
- [ ] Legal options, error codes, request/result dùng nhất quán giữa UI và AI.
- [ ] Không public API nào expose BattleState, mutable Board, ActionPlan hoặc mutation callback.
- [ ] Logic tests và full build pass; desktop integration được smoke-test.

## 8. Không nằm trong quyết định này

- Thay đổi gameplay rules, AI ranking/policy, balance hoặc data schema.
- Thiết kế lại presentation playback/animation.
- Chọn thêm Java module system khi chưa có yêu cầu độc lập.
- Thay đổi UI flow ngoài việc giữ đúng public boundary.

## 9. Theo dõi

- TD v0.1 được giữ nguyên theo yêu cầu; decision record này ghi lựa chọn implementation.
- Khi TD được mở lại, cập nhật DEC-04 và các contract/diagram liên quan để tránh drift.
- Commit triển khai và reviewer được ghi trong PR/task triển khai tương ứng.
