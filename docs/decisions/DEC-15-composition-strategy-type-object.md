# DEC-15 — Composition, Type Object và Strategy cho Piece/Enemy

- **Trạng thái:** Chốt thiết kế cho RogueKnight theo ủy quyền của người yêu cầu trong phiên audit ngày 29/11/2026.
- **Phạm vi:** Mô hình loại quân, hành vi Enemy và các extension point liên quan trong BR-01–BR-04.
- **Căn cứ:** GDD RogueKnight; TD v0.1 §§3.1–3.4, 6.5–6.6, DEC-15; source tại branch refactor/architecture-cleanup-7119.
- **Nguyên tắc ưu tiên:** Thiết kế phải phù hợp với code hiện hữu, giảm cognitive complexity và giữ gameplay contract. Không thêm abstraction chỉ để tăng số class hoặc thể hiện một pattern trên sơ đồ.

## 1. Quyết định

Chọn **Composition + Type Object + Strategy**.

1. Piece runtime dùng một state object có stable ID; PieceType là Type Object/enum mô tả loại quân. Promotion thay đổi PieceType và stats trong cùng identity, không thay object sang subclass.
2. Hành vi Enemy thay đổi theo policy composition. EnemyPolicy là strategy contract; EnemyAI dispatch PawnPolicy cho Pawn và GenericEnemyPolicy cho các Enemy còn lại.
3. BattleState là aggregate mutable có thẩm quyền. Policy chỉ đọc StateView và trả EnemyDecision; policy không mutate state.
4. Geometry và luật hợp lệ dùng chung trong Rules. AI lựa chọn từ legal actions/rules, không tự định nghĩa lại geometry.
5. Không yêu cầu hierarchy Piece → Enemy → Pawn/Rook/Bishop/King/Queen.

## 2. Phương án không chọn

### Inheritance hierarchy cho từng loại quân

Không chọn Piece → Enemy → Pawn/Rook/Bishop/King/Queen vì:

- Promotion hiện tại giữ stable ID, spawnOrder và Board occupancy; chỉ đổi PieceType/HP/cycle/schedule. Hierarchy sẽ tạo lifecycle/identity chuyển subclass không cần thiết.
- Các quân chia sẻ state và nhiều mutation semantics; khác biệt chủ yếu nằm ở rules/policy.
- Tạo subclass sẽ tăng số type và nhánh dispatch, nhưng không loại bỏ nhu cầu lưu type/schedule/HP trong battle state.
- Không có bằng chứng trong yêu cầu gameplay hiện tại buộc mỗi loại quân phải có object behavior riêng.

## 3. Quyết định về abstraction

| Abstraction | Quyết định | Lý do |
| --- | --- | --- |
| PieceState + PieceType | KEEP | Runtime state tập trung, stable identity, promotion đổi type |
| EnemyPolicy | KEEP | Strategy boundary thực sự được EnemyAI/Runner sử dụng |
| PawnPolicy | KEEP | Pawn có activation/BFS/fallback khác generic Enemy |
| GenericEnemyPolicy | KEEP | Ranking Move→Attack/safe/threat/distance khác Pawn |
| EnemyAI | KEEP | Dispatch policy theo PieceType; không sở hữu state |
| HypotheticalView | KEEP | Đánh giá candidate mà không mutate BattleState |
| MovementRule | Không tạo ở thời điểm này | Chưa có consumer/biến thể đủ độc lập để bù thêm indirection |
| AttackPattern | Không tạo ở thời điểm này | Geometry hiện có thể đọc được trong EnemyRules/KnightRules; tránh switch/strategy framework không cần thiết |
| PieceCatalog/PieceSpec | Không khôi phục như wrapper DTO | BalanceData/PieceStatsData đã là nguồn cấu hình. Không tạo thêm lớp chỉ sao chép DTO |
| Piece stats cho promotion | Phải có một nguồn thống nhất | ActionResolver hiện hard-code Queen HP/cycle trùng balance.json; cần giải quyết duplication này trong refactor sau audit |

## 4. Hệ quả và ràng buộc

- Không đổi gameplay priority, attack geometry, queue order, timing, event order hoặc promotion schedule chỉ vì quyết định pattern.
- Không chuyển mọi behavior vào PieceState hoặc subclass.
- Không để EnemyPolicy truy cập BattleState mutable.
- Không để core/UI biết PieceState hoặc luật nội bộ.
- Nếu bổ sung loại quân mới, phải chứng minh abstraction hiện có không đủ trước khi thêm class/rule strategy.
- Stats promotion phải lấy từ cùng nguồn cấu hình với BattleFactory; giải pháp phải giữ nguyên Queen HP=2, cycle=4, stable ID/spawnOrder và next activation T+5 theo dữ liệu baseline hiện tại.
- Các lớp MovementRule/AttackPattern/PieceCatalog được TD liệt kê như phương án phụ thuộc DEC-15; sau quyết định này, không bắt buộc tạo chúng. TD cần được cập nhật khi nhóm mở tài liệu thiết kế.

## 5. Tiêu chí nghiệm thu

- [ ] Không có hierarchy subclass cho từng PieceType chỉ để biểu diễn loại quân.
- [ ] PieceState giữ stable ID/spawnOrder khi Pawn promote thành Queen.
- [ ] EnemyAI dispatch qua EnemyPolicy; PawnPolicy và GenericEnemyPolicy không mutate state.
- [ ] GenericEnemyPolicy dùng chung rules/geometry và HypotheticalView, không tạo bản sao gameplay state mutable.
- [ ] Không có duplicate source cho Queen HP/cycle giữa balance data và promotion resolver.
- [ ] Không phát sinh MovementRule/AttackPattern/PieceCatalog nếu không có consumer và trách nhiệm độc lập được chứng minh.
- [ ] Tests bảo vệ promotion, schedule T+5, queue không reinsert Queen, Pawn không post-Move Attack và generic Move→Attack.

## 6. Giới hạn

TD ACT-08 yêu cầu đối chiếu rubric môn học để xác nhận yêu cầu OOP/UML. Rubric không có trong nguồn được cung cấp. Quyết định này chốt kiến trúc kỹ thuật của repository theo code hiện tại và GDD; nếu rubric chính thức có yêu cầu inheritance bắt buộc, cần mở lại DEC-15 với bằng chứng cụ thể, không tự suy diễn rubric.
