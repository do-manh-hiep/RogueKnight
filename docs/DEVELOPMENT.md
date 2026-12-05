# Development Guide

Tài liệu này dành cho thành viên phát triển RogueKnight. Phần giới thiệu và hướng dẫn chạy game dành cho người dùng được đặt trong [README.md](README.md).

## 1. Cấu trúc và kiến trúc

Dự án tách gameplay, giao diện và launcher Desktop thành ba module:

| Module | Trách nhiệm | Phụ thuộc |
| --- | --- | --- |
| `logic` | State, bàn cờ, luật chơi, lượt, trang bị, hành vi Enemy và dữ liệu gameplay | Java, Gson; JUnit ở test scope |
| `core` | Màn hình, input, render, asset, giao diện và hoạt ảnh | `logic`, libGDX |
| `lwjgl3` | Khởi chạy, cấu hình cửa sổ và đóng gói Desktop | `core`, LWJGL3 |

Chiều phụ thuộc:

```text
lwjgl3 → core → logic
```

### Ranh giới module

- `logic` không import libGDX, không xử lý pixel, tọa độ màn hình hoặc sự kiện chuột/bàn phím.
- Subsystem là package trong module, không phải Gradle module riêng.
- `core` gửi request và hiển thị snapshot/event từ `logic`; không định nghĩa lại luật chơi.
- Giao diện và Enemy dùng chung nguồn luật. Query, validation và bước chọn hành động không sửa state.
- Resolver áp dụng thay đổi state; controller điều phối lượt. Hoạt ảnh chỉ hiển thị kết quả, không quyết định lượt.
- `logic` đọc JSON qua Java classpath với UTF-8 và không phụ thuộc ngược vào `core` hoặc `lwjgl3`.

### Vị trí đặt mã nguồn và tài nguyên

```text
Code:                 <module>/src/main/java/rogueknight/<subsystem>/
Test:                 <module>/src/test/java/rogueknight/<subsystem>/
Gameplay data:        logic/src/main/resources/
Test data:            logic/src/test/resources/
Images, audio, fonts: assets/
Temporary local files: temp/
```

Chọn module theo trách nhiệm của phần cần triển khai. `temp/` dành cho log, báo cáo và script thử nghiệm; không commit thư mục này.

## 2. Thiết lập môi trường phát triển

Cài JDK 21 và Git. Không cần cài Gradle riêng vì repository đã có Gradle Wrapper.

Kiểm tra môi trường:

```powershell
java -version
javac -version
.\gradlew.bat --version
```

### IDE

| IDE | Thiết lập |
| --- | --- |
| VS Code | Mở thư mục gốc repository và chọn JDK 21 |
| IntelliJ IDEA | Mở project Gradle, chọn JDK 21 cho Project SDK và Gradle JVM |
| Eclipse | Tạo metadata rồi import dưới dạng Existing Gradle Project |

Tạo metadata cho Eclipse:

```powershell
.\gradlew.bat eclipseProject
```

`.editorconfig` quản lý định dạng; IDE cần hỗ trợ EditorConfig. VS Code ẩn file sinh tự động qua `.vscode/settings.json`. Gradle cấu hình bộ lọc cho Eclipse và excluded directories cho IntelliJ; cách hiển thị còn phụ thuộc chế độ xem của IDE.

## 3. Các lệnh Gradle thường dùng

Chạy lệnh tại thư mục gốc repository.

**Windows PowerShell:**

```powershell
.\gradlew.bat :lwjgl3:run       # Chạy game Desktop
.\gradlew.bat :logic:test       # Chạy test logic
.\gradlew.bat :core:test        # Chạy test core
.\gradlew.bat test              # Chạy toàn bộ test
.\gradlew.bat build             # Build và chạy test
.\gradlew.bat :lwjgl3:jar       # Tạo JAR Desktop
```

**macOS / Linux:** thay `.\gradlew.bat` bằng `./gradlew`.

### Báo cáo test

Test trong `logic/src/test/java/` có thể chạy không cần mở cửa sổ game.

```powershell
.\gradlew.bat :logic:test --rerun-tasks
```

Báo cáo test logic:

```text
logic/build/reports/tests/test/index.html
```

Lưu ý:

- `UP-TO-DATE` có thể có nghĩa Gradle đang dùng kết quả cũ.
- `NO-SOURCE` nghĩa là không có source để chạy task, không đồng nghĩa test đã đạt.
- Test logic không thay thế việc kiểm tra giao diện và thao tác thực tế.

## 4. Quy trình kiểm thử và debugging

### Kiểm thử tự động

- Bổ sung hoặc cập nhật test khi thay đổi luật chơi.
- Ưu tiên chạy test của module bị ảnh hưởng.
- Chạy `build` trước khi mở Pull Request.

### Kiểm thử thủ công

Khi thay đổi giao diện hoặc input, chạy Desktop và kiểm tra các phần liên quan:

- Bàn cờ, tọa độ, click, hover và highlight.
- Font tiếng Việt, hoạt ảnh, resize và click liên tiếp.
- Chuyển màn hình, cảnh báo mắc kẹt, kết quả và restart.
- Âm thanh, hiệu ứng và việc nạp tài nguyên nếu thay đổi các phần này.

### Quy trình xử lý lỗi

1. Ghi lại lệnh chạy, log và các bước tái hiện lỗi.
2. Thu nhỏ lỗi thành trường hợp đơn giản.
3. Đối chiếu code với luật và contract trong tài liệu thiết kế.
4. Sửa nguyên nhân, chạy lại trường hợp lỗi và các test liên quan.

Khi build lỗi, dùng stack trace:

```powershell
.\gradlew.bat build --stacktrace
```

| Loại lỗi | Điểm cần kiểm tra |
| --- | --- |
| Compile | Package, import, chữ ký API |
| Gradle hoặc JVM | JDK, Wrapper, dependency |
| Không tìm thấy test | Vị trí test, import Jupiter, `useJUnitPlatform()` |
| Gameplay | Dữ liệu test, request, state trước/sau và lượt |
| Input hoặc hiển thị | Tọa độ, request, snapshot và event |
| Asset hoặc JSON | Đường dẫn, classpath, UTF-8 và dữ liệu |

## 5. Quản lý task và Git workflow

### Theo dõi task

Theo dõi công việc trong tài liệu hướng dẫn/triển khai hoặc [GitHub Project](https://github.com/users/do-manh-hiep/projects/5), tùy nguồn đang được nhóm sử dụng.

Trạng thái công việc:

```text
Backlog → To Do → In Progress → Done
```

Mỗi task nên có mục tiêu, người thực hiện, dependency và Definition of Done (DoD). Khi sử dụng GitHub, mỗi task được theo dõi bằng một Issue.

| Trạng thái | Ý nghĩa |
| --- | --- |
| `Backlog` | Chưa sẵn sàng triển khai |
| `To Do` | Đã rõ phạm vi triển khai |
| `In Progress` | Đang thực hiện hoặc chờ review |
| `Done` | Đạt DoD; PR đã merge nếu có thay đổi repository |

Khi phát sinh công việc hoặc lỗi:

- Tạo sub-issue nếu công việc thuộc task hiện tại nhưng cần theo dõi riêng.
- Nâng sub-issue thành Issue độc lập nếu vượt phạm vi ban đầu; đưa lên Kanban và tạo branch riêng.
- Tạo Issue mới nếu công việc độc lập ngay từ đầu.

### Quy tắc branch

| Branch | Mục đích |
| --- | --- |
| `main` | Code ổn định để demo hoặc nộp bài |
| `feature/<ten-task>` | Phát triển tính năng |
| `fix/<ten-loi>` | Sửa lỗi |
| `chore/<ten-task>` | Bảo trì, cấu hình, dependency hoặc công cụ |

### Pull Request flow

1. Tạo branch từ `main` đã cập nhật.
2. Triển khai và kiểm tra trên máy cá nhân.
3. Commit và push; có thể tham khảo [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/).
4. Mở Pull Request vào `main`:
   - Ghi rõ thay đổi gì và đã kiểm tra như thế nào.
   - Tham chiếu task; dùng `Closes #<issue>` khi PR hoàn tất Issue, `Refs #<issue>` khi chỉ liên quan.
   - Resolve review comments.
   - Nhận approval từ ít nhất một thành viên khác.
   - Chọn Squash and Merge.
5. Xóa branch và chuyển task sang `Done`.

## 6. Development workflow

| Tình huống | Việc cần làm |
| --- | --- |
| Bắt đầu task | Đọc task, tạo branch, chọn module theo trách nhiệm |
| Sửa logic | Thêm/cập nhật test và chạy `:logic:test` |
| Sửa giao diện/input | Chạy `:lwjgl3:run`, kiểm tra thao tác và hiển thị |
| Sửa build/dependency | Chạy `build`; chạy Desktop nếu ảnh hưởng runtime |
| Gặp lỗi | Ghi log và bước tái hiện, xác định nguyên nhân, sửa rồi kiểm tra lại |
| Chuẩn bị mở PR | Chạy `build`, đối chiếu DoD và nội dung thay đổi |
| Sửa đóng gói/nạp tài nguyên | Kiểm tra JAR và tài nguyên liên quan |
| Mở PR | Thực hiện theo Pull Request flow |

Lệnh kiểm tra thường dùng:

```powershell
.\gradlew.bat :logic:test
.\gradlew.bat :lwjgl3:run
.\gradlew.bat build
```

Không thay đổi luật, API dùng chung hoặc quyền sửa state chỉ để làm test pass. Nếu cần thay đổi, thống nhất với người phụ trách và cập nhật thiết kế/test liên quan.

## 7. Hướng dẫn làm việc với AI

AI có thể hỗ trợ đọc project, triển khai task và debug. Coding agent chỉ có thể đọc/sửa file hoặc chạy lệnh khi được cấp công cụ và quyền truy cập tương ứng.

### Context cần đọc

| Nguồn | Nội dung |
| --- | --- |
| `README.md` | Giới thiệu project và cách chạy |
| `DEVELOPMENT.md` | Cấu trúc, lệnh, conventions và workflow |
| GDD | Yêu cầu và luật chơi |
| Technical Design (TD) | Thiết kế, API, state ownership và flow |
| Task/Issue | Mục tiêu, phạm vi, tiến độ, dependency và DoD |
| Code, test và Git | Hiện trạng triển khai và thay đổi đang có |

Đọc phần liên quan đến task. Nếu chưa rõ task lấy từ tài liệu hay GitHub Issues, hoặc thiếu thông tin cần thiết, yêu cầu bổ sung context.

Ưu tiên CLI. Nếu có công cụ và quyền phù hợp thì thực hiện trực tiếp; nếu không, cung cấp lệnh và đọc kết quả người dùng gửi trước khi tiếp tục. Có thể dùng GitHub CLI (`gh`) cho GitHub và ripgrep (`rg`) để tìm code/file. Với `gh`, cần đăng nhập và có quyền phù hợp.

Đặt log, báo cáo và script tạm trong `temp/`; không commit. Chuyển nội dung cần giữ sang vị trí phù hợp trước khi dọn file tạm.

Sau khi cập nhật Issue/Project, đọc lại dữ liệu để xác minh. Với GitHub GraphQL trên PowerShell, gửi query và variables qua file JSON trong `temp/` bằng `gh api graphql --input <file>`.

### Agent workflow

| Bước | Hành động |
| --- | --- |
| Đọc task | Xác định phạm vi, dependency, DoD và tài liệu liên quan |
| Kiểm tra hiện trạng | Kiểm tra môi trường, branch, thay đổi chưa commit, code và test |
| Chuẩn bị branch | Dùng branch task hoặc tạo từ `main` đã cập nhật; giữ nguyên thay đổi đang có |
| Develop & Debug | Làm từng phần nhỏ; ghi log, tái hiện và sửa lỗi |
| Validate | Kiểm tra theo mục Development workflow |
| Commit & Push | Review diff, stage đúng file, commit và push |
| Mở PR | Theo Pull Request flow |
| Resolve review comments | Đối chiếu từng nhận xét với code; sửa hoặc giải thích, kiểm tra lại và cập nhật PR |
| Merge & Update Progress | Chỉ merge khi được giao và đủ điều kiện; xác minh rồi cập nhật tiến độ |

Thực hiện đến bước được giao. Cập nhật nguồn tiến độ đang áp dụng khi bắt đầu, bị chặn, chờ review và hoàn thành. Nếu đầu vào thiếu hoặc mâu thuẫn, tiếp tục phần đã rõ và nêu phần cần xác nhận.

Không đoán nội dung hoặc báo hoàn thành thao tác chưa thực hiện. Khi bị chặn, ghi rõ nguyên nhân và quyền truy cập/đầu vào cần bổ sung.

### Mẫu prompt giao task

```text
Task:
[Task ID/tên task và nguồn tài liệu, hoặc liên kết Issue.]

Mục tiêu:
[Kết quả cần đạt.]

Thực hiện đến:
[Code + kiểm tra / commit + push / mở PR /
resolve review comments / merge.]

Thông tin thêm:
[Phạm vi, việc đã làm, log/lỗi nếu có.]

Đọc README.md và DEVELOPMENT.md, sau đó thực hiện theo
mục Hướng dẫn làm việc với AI.

Báo kết quả:
- Thay đổi.
- Kiểm tra và kết quả.
- Phần còn lại/bị chặn.
- Trạng thái commit, push và PR.
- Nơi đã cập nhật tiến độ.
```

## 8. Code conventions

### Naming

| Thành phần | Quy ước | Ví dụ |
| --- | --- | --- |
| Class, interface, enum | PascalCase | `BattleController` |
| Method, biến, tham số | camelCase | `currentTurn` |
| Hằng số | UPPER_SNAKE_CASE | `BOARD_SIZE` |
| Package | Chữ thường | `equipment` |
| File Java | Trùng tên type | `BattleController.java` |
| Test class | Hậu tố `Test` | `BattleControllerTest` |
| File tài nguyên | snake_case | `knight_idle.png` |

### Formatting và organization

- Định dạng theo `.editorconfig`.
- Dùng formatter của IDE; import từng class, không dùng wildcard `*`.
- Comment giải thích lý do hoặc luật khó hiểu, tránh lặp lại code.
- Tuân thủ module boundary, bảo vệ state và chỉ công khai API cần thiết.
- Query và validation không sửa state; giao diện không định nghĩa lại luật chơi.
- Test độc lập, có kết quả mong đợi rõ ràng.
- Thay đổi behavior hoặc API cần cập nhật thiết kế và test.
- Asset cần có nguồn, ghi công và giấy phép theo yêu cầu.

## 9. Tài liệu và tham khảo

### Tài liệu project

| Tài liệu | Nội dung |
| --- | --- |
| `RogueKnight_TD_v0.1_Full.pdf` | Yêu cầu, kiến trúc, state, contract, gameplay và kiểm thử |
| `RogueKnight_GDD_A_union_B_audited.pdf` | Thiết kế trò chơi và luật gameplay |

### Tài liệu liên quan

- [GitHub Project](https://github.com/users/do-manh-hiep/projects/5)
- `CREDITS.md`
- `licenses/`

### Tài nguyên chính thức

- [Eclipse Temurin](https://adoptium.net/)
- [libGDX](https://libgdx.com/)
- [LWJGL](https://www.lwjgl.org/)
- [gdx-liftoff](https://github.com/libgdx/gdx-liftoff)
- [Gradle](https://docs.gradle.org/)
- [JUnit 5](https://docs.junit.org/5.10.0/user-guide/)
- [Gson](https://github.com/google/gson)
- [EditorConfig](https://editorconfig.org/)
- [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/)
